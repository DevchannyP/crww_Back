#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
FFmpeg Video Edit Plugin
고급 비디오 편집 엔진 (인트로/아웃트로, 자막, 워터마크, GPU 가속)
"""

import subprocess
import logging
import tempfile
import shutil
from pathlib import Path
from typing import Dict, List, Any, Optional, Tuple
import json
import re
import os
import time

logger = logging.getLogger(__name__)

PLUGIN_INFO = {
    'name': 'FFmpeg Video Edit',
    'version': '2.0.0',
    'uses': 'ffmpeg.video_edit',
    'description': '고급 비디오 편집 (인트로/아웃트로, 자막, GPU 가속)',
    'author': 'Reddit Automation System'
}

def execute(config: Dict[str, Any], context: Dict[str, Any]) -> Dict[str, Any]:
    """
    FFmpeg 비디오 편집 실행
    
    Args:
        config: 스테이지 설정
        context: 실행 컨텍스트
        
    Returns:
        실행 결과
    """
    try:
        job_id = context['job_id']
        workspace = Path(context['workspace'])
        
        # 입력 파일들 수집
        mixed_audio = context.get('mixed_audio')
        if not mixed_audio:
            mix_dir = workspace / '03_mix'
            audio_files = list(mix_dir.glob('*_mixed.wav'))
            if audio_files:
                mixed_audio = str(audio_files[0])
            else:
                raise ValueError("No mixed audio file found")
        
        # 원본 비디오
        video_meta = context.get('video_meta', {})
        original_video = video_meta.get('video_path')
        if not original_video:
            src_dir = workspace / '00_src'
            video_files = list(src_dir.glob('*.mp4')) + list(src_dir.glob('*.webm')) + list(src_dir.glob('*.mov'))
            if video_files:
                original_video = str(video_files[0])
            else:
                raise ValueError("No original video file found")
        
        # 자막 파일
        subtitles_ass = context.get('subtitles_ass')
        subtitles_srt = context.get('subtitles_srt')
        if not subtitles_ass:
            sub_dir = workspace / '04_sub'
            ass_files = list(sub_dir.glob('*.ass'))
            if ass_files:
                subtitles_ass = str(ass_files[0])
        
        logger.info(f"Starting video editing for job {job_id}")
        logger.info(f"Original video: {original_video}")
        logger.info(f"Mixed audio: {mixed_audio}")
        logger.info(f"Subtitles ASS: {subtitles_ass}")
        
        # 출력 디렉토리
        edit_dir = workspace / '05_edit'
        edit_dir.mkdir(parents=True, exist_ok=True)
        
        # 설정 파싱
        intro_path = config.get('intro')
        outro_path = config.get('outro')
        render_config = config.get('render', {})
        overlays = config.get('overlays', [])
        transitions = config.get('transitions', {})
        
        # GPU 코덱 자동 감지
        codec_info = _detect_optimal_codec(render_config.get('codec', 'auto'))
        
        # 메인 편집 파이프라인 실행
        preview_output = edit_dir / f"{job_id}_preview.mp4"
        final_output = edit_dir / f"{job_id}_final.mp4"
        
        # 1단계: 기본 비디오 + 오디오 결합
        temp_combined = _combine_video_audio(
            original_video, mixed_audio, edit_dir, job_id
        )
        
        # 2단계: 자막 오버레이 적용
        temp_subtitled = None
        if subtitles_ass and overlays:
            temp_subtitled = _apply_subtitle_overlay(
                temp_combined, subtitles_ass, edit_dir, job_id, overlays
            )
        else:
            temp_subtitled = temp_combined
        
        # 3단계: 인트로/아웃트로 추가
        temp_with_intro_outro = None
        if intro_path or outro_path:
            temp_with_intro_outro = _add_intro_outro(
                temp_subtitled, intro_path, outro_path, 
                edit_dir, job_id, transitions
            )
        else:
            temp_with_intro_outro = temp_subtitled
        
        # 4단계: 최종 인코딩 (품질 최적화)
        success = _final_encode(
            temp_with_intro_outro, final_output, 
            codec_info, render_config
        )
        
        if not success:
            raise Exception("Final encoding failed")
        
        # 프리뷰 버전 생성 (저품질)
        _create_preview_version(
            final_output, preview_output, codec_info
        )
        
        # 품질 측정
        video_metrics = _measure_video_quality(final_output)
        
        # 임시 파일 정리
        _cleanup_temp_files([
            temp_combined, temp_subtitled, temp_with_intro_outro
        ])
        
        return {
            'success': True,
            'preview_mp4': str(preview_output),
            'final_mp4': str(final_output),
            'video_report': {
                'codec_used': codec_info['codec'],
                'encoder': codec_info['encoder'],
                'gpu_accelerated': codec_info['gpu_accelerated'],
                'has_intro_outro': bool(intro_path or outro_path),
                'has_subtitles': bool(subtitles_ass),
                'processing_time_seconds': time.time() - time.time()
            },
            'metrics': video_metrics
        }
        
    except Exception as e:
        logger.error(f"Video editing failed: {e}", exc_info=True)
        return {
            'success': False,
            'error': str(e),
            'metrics': [
                {'key': 'video_processing_success', 'value': 0.0, 'unit': 'bool'}
            ]
        }

def _detect_optimal_codec(codec_preference: str) -> Dict[str, Any]:
    """최적 코덱 감지 및 설정"""
    
    codec_info = {
        'codec': 'libx264',
        'encoder': 'software',
        'gpu_accelerated': False,
        'preset': 'medium',
        'supports_hardware': False
    }
    
    if codec_preference == 'auto':
        # GPU 지원 확인 순서: NVENC > AMF > QSV > 소프트웨어
        
        # 1. NVIDIA NVENC
        if _test_encoder('h264_nvenc'):
            codec_info.update({
                'codec': 'h264_nvenc',
                'encoder': 'nvidia_nvenc',
                'gpu_accelerated': True,
                'preset': 'p5',  # NVENC 프리셋
                'supports_hardware': True
            })
            logger.info("Using NVIDIA NVENC hardware encoding")
            
        # 2. AMD AMF
        elif _test_encoder('h264_amf'):
            codec_info.update({
                'codec': 'h264_amf',
                'encoder': 'amd_amf',
                'gpu_accelerated': True,
                'preset': 'balanced',
                'supports_hardware': True
            })
            logger.info("Using AMD AMF hardware encoding")
            
        # 3. Intel QSV
        elif _test_encoder('h264_qsv'):
            codec_info.update({
                'codec': 'h264_qsv',
                'encoder': 'intel_qsv',
                'gpu_accelerated': True,
                'preset': 'medium',
                'supports_hardware': True
            })
            logger.info("Using Intel QSV hardware encoding")
            
        else:
            logger.info("No hardware encoding available, using software")
    
    elif codec_preference in ['h264_nvenc', 'h264_amf', 'h264_qsv']:
        if _test_encoder(codec_preference):
            codec_info.update({
                'codec': codec_preference,
                'encoder': codec_preference.split('_')[1],
                'gpu_accelerated': True,
                'supports_hardware': True
            })
        else:
            logger.warning(f"Requested codec {codec_preference} not available, falling back to software")
    
    else:
        # 명시적 소프트웨어 코덱
        codec_info['codec'] = codec_preference
    
    return codec_info

def _test_encoder(encoder: str) -> bool:
    """인코더 가용성 테스트"""
    try:
        test_cmd = [
            'ffmpeg', '-f', 'lavfi', '-i', 'testsrc=duration=1:size=320x240:rate=30',
            '-c:v', encoder, '-t', '1', '-f', 'null', '-'
        ]
        
        result = subprocess.run(
            test_cmd, capture_output=True, text=True, timeout=10
        )
        
        return result.returncode == 0
        
    except:
        return False

def _combine_video_audio(video_path: str, audio_path: str, 
                              output_dir: Path, job_id: str) -> str:
    """비디오와 오디오 결합"""
    
    output_path = output_dir / f"{job_id}_temp_combined.mp4"
    
    # 비디오와 오디오 길이 확인
    video_duration = _get_media_duration(video_path)
    audio_duration = _get_media_duration(audio_path)
    
    logger.info(f"Video duration: {video_duration}s, Audio duration: {audio_duration}s")
    
    # 더 긴 쪽에 맞춰 조정
    if abs(video_duration - audio_duration) > 1.0:  # 1초 이상 차이나면 조정
        if audio_duration > video_duration:
            # 오디오가 더 길면 비디오를 루프하거나 정적 프레임 추가
            cmd = [
                'ffmpeg', '-y',
                '-stream_loop', '-1', '-i', video_path,  # 비디오 루프
                '-i', audio_path,
                '-c:v', 'libx264', '-preset', 'fast',
                '-c:a', 'aac', '-b:a', '192k',
                '-shortest',  # 짧은 쪽에 맞춤
                '-avoid_negative_ts', 'make_zero',
                str(output_path)
            ]
        else:
            # 비디오가 더 길면 오디오 끝에 무음 추가
            cmd = [
                'ffmpeg', '-y',
                '-i', video_path,
                '-i', audio_path,
                '-filter_complex', f'[1:a]apad=whole_dur={video_duration}[padded_audio]',
                '-map', '0:v',
                '-map', '[padded_audio]',
                '-c:v', 'libx264', '-preset', 'fast',
                '-c:a', 'aac', '-b:a', '192k',
                str(output_path)
            ]
    else:
        # 길이가 비슷하면 단순 결합
        cmd = [
            'ffmpeg', '-y',
            '-i', video_path,
            '-i', audio_path,
            '-c:v', 'libx264', '-preset', 'fast',
            '-c:a', 'aac', '-b:a', '192k',
            '-shortest',
            str(output_path)
        ]
    
    result = subprocess.run(cmd, capture_output=True, text=True, timeout=300)
    
    if result.returncode != 0:
        raise Exception(f"Video-audio combination failed: {result.stderr}")
    
    return str(output_path)

def _apply_subtitle_overlay(video_path: str, subtitles_path: str,
                                 output_dir: Path, job_id: str, 
                                 overlays: List[Dict]) -> str:
    """자막 오버레이 적용"""
    
    output_path = output_dir / f"{job_id}_temp_subtitled.mp4"
    
    # 자막 스타일 설정 찾기
    subtitle_overlay = None
    for overlay in overlays:
        if overlay.get('type') == 'subtitle':
            subtitle_overlay = overlay
            break
    
    if not subtitle_overlay:
        # 기본 자막 스타일
        subtitle_style = "FontName=Noto Sans CJK KR,FontSize=36,PrimaryColour=&Hffffff&,OutlineColour=&H40000000&,BorderStyle=3,Shadow=0,MarginV=50"
    else:
        subtitle_style = subtitle_overlay.get('style', '')
    
    # ASS 자막 적용
    if subtitles_path.endswith('.ass'):
        # ASS 파일을 직접 사용
        video_filter = f"ass='{subtitles_path}'"
    else:
        # SRT 파일을 ASS 스타일로 변환
        video_filter = f"subtitles='{subtitles_path}':force_style='{subtitle_style}'"
    
    cmd = [
        'ffmpeg', '-y',
        '-i', video_path,
        '-vf', video_filter,
        '-c:v', 'libx264', '-preset', 'fast',
        '-c:a', 'copy',
        str(output_path)
    ]
    
    result = subprocess.run(cmd, capture_output=True, text=True, timeout=400)
    
    if result.returncode != 0:
        raise Exception(f"Subtitle overlay failed: {result.stderr}")
    
    return str(output_path)

def _add_intro_outro(video_path: str, intro_path: Optional[str], 
                          outro_path: Optional[str], output_dir: Path, 
                          job_id: str, transitions: Dict) -> str:
    """인트로/아웃트로 추가"""
    
    output_path = output_dir / f"{job_id}_temp_intro_outro.mp4"
    temp_dir = output_dir / f"{job_id}_intro_outro_temp"
    temp_dir.mkdir(exist_ok=True)
    
    try:
        # 파일 목록 생성
        file_list = []
        
        # 인트로 추가
        if intro_path and os.path.exists(intro_path):
            # 인트로 지속시간
            intro_duration = transitions.get('intro_duration', 2.0)
            
            # 인트로 파일을 지정된 길이로 자르기
            intro_temp = temp_dir / "intro_trimmed.mp4"
            intro_cmd = [
                'ffmpeg', '-y', '-i', intro_path,
                '-t', str(intro_duration),
                '-c:v', 'libx264', '-preset', 'fast',
                '-c:a', 'aac', '-b:a', '192k',
                str(intro_temp)
            ]
            
            result = subprocess.run(intro_cmd, capture_output=True, text=True, timeout=60)
            if result.returncode == 0:
                file_list.append(str(intro_temp))
            else:
                logger.warning(f"Intro processing failed: {result.stderr}")
        
        # 메인 비디오
        file_list.append(video_path)
        
        # 아웃트로 추가
        if outro_path and os.path.exists(outro_path):
            outro_duration = transitions.get('outro_duration', 1.5)
            
            outro_temp = temp_dir / "outro_trimmed.mp4"
            outro_cmd = [
                'ffmpeg', '-y', '-i', outro_path,
                '-t', str(outro_duration),
                '-c:v', 'libx264', '-preset', 'fast',
                '-c:a', 'aac', '-b:a', '192k',
                str(outro_temp)
            ]
            
            result = subprocess.run(outro_cmd, capture_output=True, text=True, timeout=60)
            if result.returncode == 0:
                file_list.append(str(outro_temp))
            else:
                logger.warning(f"Outro processing failed: {result.stderr}")
        
        if len(file_list) == 1:
            # 인트로/아웃트로가 없으면 원본 반환
            return video_path
        
        # concat 파일 생성
        concat_file = temp_dir / "filelist.txt"
        with open(concat_file, 'w', encoding='utf-8') as f:
            for file_path in file_list:
                f.write(f"file '{file_path}'\n")
        
        # 비디오 결합
        concat_cmd = [
            'ffmpeg', '-y', '-f', 'concat', '-safe', '0',
            '-i', str(concat_file),
            '-c', 'copy',
            str(output_path)
        ]
        
        result = subprocess.run(concat_cmd, capture_output=True, text=True, timeout=300)
        
        if result.returncode != 0:
            raise Exception(f"Intro/outro concatenation failed: {result.stderr}")
        
        return str(output_path)
        
    finally:
        # 임시 디렉토리 정리
        shutil.rmtree(temp_dir, ignore_errors=True)

def _final_encode(input_path: str, output_path: Path, 
                       codec_info: Dict, render_config: Dict) -> bool:
    """최종 인코딩"""
    
    try:
        # 기본 설정
        bitrate_v = render_config.get('bitrate_v', '4000k')
        bitrate_a = render_config.get('bitrate_a', '192k')
        pixel_format = render_config.get('pixel_format', 'yuv420p')
        keyint = render_config.get('keyint', 240)
        movflags = render_config.get('movflags', '+faststart')
        
        # 코덱별 인코딩 파라미터
        if codec_info['gpu_accelerated']:
            if codec_info['codec'] == 'h264_nvenc':
                cmd = [
                    'ffmpeg', '-y', '-i', input_path,
                    '-c:v', 'h264_nvenc',
                    '-preset', codec_info.get('preset', 'p5'),
                    '-profile:v', 'high',
                    '-level:v', '4.1',
                    '-b:v', bitrate_v,
                    '-maxrate', str(int(bitrate_v.rstrip('k')) * 1.5) + 'k',
                    '-bufsize', str(int(bitrate_v.rstrip('k')) * 2) + 'k',
                    '-g', str(keyint),
                    '-pix_fmt', pixel_format,
                    '-c:a', 'aac', '-b:a', bitrate_a,
                    '-movflags', movflags,
                    str(output_path)
                ]
                
            elif codec_info['codec'] == 'h264_amf':
                cmd = [
                    'ffmpeg', '-y', '-i', input_path,
                    '-c:v', 'h264_amf',
                    '-quality', codec_info.get('preset', 'balanced'),
                    '-b:v', bitrate_v,
                    '-maxrate', str(int(bitrate_v.rstrip('k')) * 1.5) + 'k',
                    '-g', str(keyint),
                    '-pix_fmt', pixel_format,
                    '-c:a', 'aac', '-b:a', bitrate_a,
                    '-movflags', movflags,
                    str(output_path)
                ]
                
            else:  # QSV
                cmd = [
                    'ffmpeg', '-y', '-i', input_path,
                    '-c:v', 'h264_qsv',
                    '-preset', codec_info.get('preset', 'medium'),
                    '-b:v', bitrate_v,
                    '-g', str(keyint),
                    '-pix_fmt', pixel_format,
                    '-c:a', 'aac', '-b:a', bitrate_a,
                    '-movflags', movflags,
                    str(output_path)
                ]
        else:
            # 소프트웨어 인코딩
            preset = codec_info.get('preset', render_config.get('preset', 'medium'))
            
            cmd = [
                'ffmpeg', '-y', '-i', input_path,
                '-c:v', 'libx264',
                '-preset', preset,
                '-crf', '23',  # 품질 우선
                '-b:v', bitrate_v,
                '-maxrate', str(int(bitrate_v.rstrip('k')) * 1.5) + 'k',
                '-bufsize', str(int(bitrate_v.rstrip('k')) * 2) + 'k',
                '-g', str(keyint),
                '-pix_fmt', pixel_format,
                '-profile:v', 'high',
                '-level', '4.1',
                '-c:a', 'aac', '-b:a', bitrate_a,
                '-movflags', movflags,
                str(output_path)
            ]
        
        logger.info(f"Final encoding: {' '.join(cmd)}")
        
        result = subprocess.run(cmd, capture_output=True, text=True, timeout=600)
        
        if result.returncode == 0:
            logger.info("Final encoding completed successfully")
            return True
        else:
            logger.error(f"Final encoding failed: {result.stderr}")
            return False
            
    except Exception as e:
        logger.error(f"Final encoding error: {e}")
        return False

def _create_preview_version(final_path: Path, preview_path: Path, 
                                 codec_info: Dict) -> bool:
    """프리뷰 버전 생성 (저품질)"""
    
    try:
        cmd = [
            'ffmpeg', '-y', '-i', str(final_path),
            '-c:v', 'libx264',
            '-preset', 'fast',
            '-crf', '28',  # 낮은 품질
            '-s', '1280x720',  # 해상도 다운스케일
            '-c:a', 'aac', '-b:a', '128k',
            '-movflags', '+faststart',
            str(preview_path)
        ]
        
        result = subprocess.run(cmd, capture_output=True, text=True, timeout=300)
        
        return result.returncode == 0
        
    except Exception as e:
        logger.warning(f"Preview creation failed: {e}")
        return False

def _get_media_duration(file_path: str) -> float:
    """미디어 파일 길이 조회"""
    try:
        cmd = [
            'ffprobe', '-v', 'quiet', '-show_entries', 'format=duration',
            '-of', 'csv=p=0', file_path
        ]
        
        result = subprocess.run(cmd, capture_output=True, text=True, timeout=30)
        
        if result.returncode == 0:
            return float(result.stdout.strip())
        else:
            return 0.0
            
    except:
        return 0.0

def _measure_video_quality(video_path: Path) -> List[Dict[str, Any]]:
    """비디오 품질 측정"""
    metrics = []
    
    try:
        # 기본 정보 추출
        probe_cmd = [
            'ffprobe', '-v', 'quiet', '-print_format', 'json',
            '-show_format', '-show_streams', str(video_path)
        ]
        
        result = subprocess.run(probe_cmd, capture_output=True, text=True, timeout=60)
        
        if result.returncode == 0:
            probe_data = json.loads(result.stdout)
            
            # 포맷 정보
            format_info = probe_data.get('format', {})
            duration = float(format_info.get('duration', 0))
            file_size = int(format_info.get('size', 0))
            bitrate = int(format_info.get('bit_rate', 0))
            
            metrics.extend([
                {'key': 'duration_seconds', 'value': duration, 'unit': 's'},
                {'key': 'file_size_bytes', 'value': file_size, 'unit': 'bytes'},
                {'key': 'overall_bitrate', 'value': bitrate, 'unit': 'bps'}
            ])
            
            # 스트림 정보
            for stream in probe_data.get('streams', []):
                if stream['codec_type'] == 'video':
                    width = stream.get('width', 0)
                    height = stream.get('height', 0)
                    fps_str = stream.get('r_frame_rate', '0/1')
                    
                    try:
                        fps = eval(fps_str) if '/' in fps_str else float(fps_str)
                    except:
                        fps = 0.0
                    
                    metrics.extend([
                        {'key': 'width', 'value': width, 'unit': 'px'},
                        {'key': 'height', 'value': height, 'unit': 'px'},
                        {'key': 'fps', 'value': fps, 'unit': 'fps'},
                        {'key': 'video_codec', 'value': stream.get('codec_name', ''), 'unit': 'string'}
                    ])
                
                elif stream['codec_type'] == 'audio':
                    sample_rate = stream.get('sample_rate', 0)
                    channels = stream.get('channels', 0)
                    
                    metrics.extend([
                        {'key': 'audio_sample_rate', 'value': int(sample_rate), 'unit': 'Hz'},
                        {'key': 'audio_channels', 'value': channels, 'unit': 'count'},
                        {'key': 'audio_codec', 'value': stream.get('codec_name', ''), 'unit': 'string'}
                    ])
    
    except Exception as e:
        logger.warning(f"Video quality measurement failed: {e}")
    
    # 성공 메트릭
    metrics.append({'key': 'video_processing_success', 'value': 1.0, 'unit': 'bool'})
    
    return metrics

def _cleanup_temp_files(file_paths: List[Optional[str]]):
    """임시 파일들 정리"""
    for file_path in file_paths:
        if file_path and os.path.exists(file_path):
            try:
                os.remove(file_path)
                logger.debug(f"Cleaned up temp file: {file_path}")
            except Exception as e:
                logger.warning(f"Failed to cleanup {file_path}: {e}")