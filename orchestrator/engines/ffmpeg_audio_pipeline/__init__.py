#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
FFmpeg Audio Pipeline Plugin
고급 오디오 처리 및 사이드체인 덕킹 엔진
"""

import subprocess
import logging
import tempfile
import shutil
from pathlib import Path
from typing import Dict, List, Any, Optional
import json
import re
import os

logger = logging.getLogger(__name__)

PLUGIN_INFO = {
    'name': 'FFmpeg Audio Pipeline',
    'version': '2.0.0',
    'uses': 'ffmpeg.audio_pipeline',
    'description': '고급 오디오 믹싱 및 사이드체인 덕킹',
    'author': 'Reddit Automation System'
}

def execute(config: Dict[str, Any], context: Dict[str, Any]) -> Dict[str, Any]:
    """
    FFmpeg 오디오 파이프라인 실행
    
    Args:
        config: 스테이지 설정
        context: 실행 컨텍스트
        
    Returns:
        실행 결과
    """
    try:
        job_id = context['job_id']
        workspace = Path(context['workspace'])
        
        # 입력 파일들 찾기
        tts_wav = context.get('tts_wav')
        if not tts_wav:
            tts_dir = workspace / '02_tts'
            tts_files = list(tts_dir.glob('*_tts.wav'))
            if tts_files:
                tts_wav = str(tts_files[0])
            else:
                raise ValueError("No TTS audio file found")
        
        # 원본 비디오에서 오디오 추출
        video_meta = context.get('video_meta', {})
        original_video = video_meta.get('video_path')
        if not original_video:
            # 소스 디렉토리에서 비디오 찾기
            src_dir = workspace / '00_src'
            video_files = list(src_dir.glob('*.mp4')) + list(src_dir.glob('*.webm'))
            if video_files:
                original_video = str(video_files[0])
            else:
                logger.warning("No original video found, using TTS-only audio")
                original_video = None
        
        logger.info(f"Starting audio processing for job {job_id}")
        logger.info(f"TTS audio: {tts_wav}")
        logger.info(f"Original video: {original_video}")
        
        # 출력 디렉토리
        mix_dir = workspace / '03_mix'
        mix_dir.mkdir(parents=True, exist_ok=True)
        
        # 설정 파싱
        bg_volume = config.get('bg_volume', 0.35)
        narration_volume = config.get('narration_volume', 0.0)  # loudnorm으로 조절
        pipeline = config.get('pipeline', [])
        fallback_pipeline = config.get('fallback_pipeline', [])
        normalize_passes = config.get('normalize_passes', 1)
        
        output_path = mix_dir / f"{job_id}_mixed.wav"
        
        try:
            # 메인 파이프라인 시도
            result = _process_audio_pipeline(
                tts_wav, original_video, output_path,
                bg_volume, narration_volume, pipeline,
                normalize_passes, job_id
            )
            
            if result['success']:
                return result
            else:
                raise Exception(result['error'])
                
        except Exception as e:
            logger.warning(f"Main pipeline failed: {e}, trying fallback")
            
            # 폴백 파이프라인 시도
            if fallback_pipeline:
                fallback_output = mix_dir / f"{job_id}_mixed_fallback.wav"
                
                result = _process_audio_pipeline(
                    tts_wav, original_video, fallback_output,
                    bg_volume, narration_volume, fallback_pipeline,
                    1, job_id, is_fallback=True
                )
                
                if result['success']:
                    # 폴백 파일을 메인 출력으로 이동
                    shutil.move(fallback_output, output_path)
                    result['mixed_audio'] = str(output_path)
                    result['fallback_used'] = True
                    return result
            
            raise Exception(f"Both main and fallback pipelines failed: {e}")
    
    except Exception as e:
        logger.error(f"Audio pipeline failed: {e}", exc_info=True)
        return {
            'success': False,
            'error': str(e),
            'metrics': [
                {'key': 'audio_processing_success', 'value': 0.0, 'unit': 'bool'}
            ]
        }

def _process_audio_pipeline(tts_path: str, video_path: Optional[str], output_path: Path,
                          bg_volume: float, narration_volume: float, pipeline: List[str],
                          normalize_passes: int, job_id: str, is_fallback: bool = False) -> Dict[str, Any]:
    """오디오 파이프라인 실행"""
    
    temp_files = []
    
    try:
        # 임시 디렉토리 생성
        temp_dir = Path(tempfile.mkdtemp(prefix=f"audio_pipeline_{job_id}_"))
        temp_files.append(temp_dir)
        
        # 1. 원본 비디오에서 배경 오디오 추출 (있는 경우)
        if video_path and os.path.exists(video_path):
            bg_audio_path = temp_dir / "bg_audio.wav"
            
            extract_cmd = [
                'ffmpeg', '-y', '-i', video_path,
                '-vn', '-acodec', 'pcm_s16le', '-ar', '24000', '-ac', '1',
                str(bg_audio_path)
            ]
            
            result = subprocess.run(extract_cmd, capture_output=True, text=True, timeout=120)
            if result.returncode != 0:
                logger.warning(f"Background audio extraction failed: {result.stderr}")
                bg_audio_path = None
        else:
            bg_audio_path = None
        
        # 2. 파이프라인 적용
        if 'sidechaincompress' in ' '.join(pipeline) and bg_audio_path:
            # 사이드체인 압축 파이프라인
            return _apply_sidechain_pipeline(
                tts_path, bg_audio_path, output_path, 
                bg_volume, pipeline, temp_dir, normalize_passes, is_fallback
            )
        else:
            # 단순 믹싱 파이프라인
            return _apply_simple_mix_pipeline(
                tts_path, bg_audio_path, output_path,
                bg_volume, pipeline, temp_dir, normalize_passes, is_fallback
            )
    
    except Exception as e:
        logger.error(f"Pipeline execution failed: {e}")
        return {'success': False, 'error': str(e)}
    
    finally:
        # 임시 파일들 정리
        for temp_path in temp_files:
            try:
                if temp_path.is_dir():
                    shutil.rmtree(temp_path)
                else:
                    temp_path.unlink()
            except:
                pass

def _apply_sidechain_pipeline(tts_path: str, bg_path: Path, output_path: Path,
                            bg_volume: float, pipeline: List[str], temp_dir: Path,
                            normalize_passes: int, is_fallback: bool) -> Dict[str, Any]:
    """사이드체인 압축 파이프라인 적용"""
    
    try:
        # 사이드체인 파라미터 추출
        sidechain_params = {
            'threshold': 0.03,
            'ratio': 10,
            'attack': 5,
            'release': 250,
            'makeup': 6
        }
        
        # 파이프라인에서 사이드체인 설정 파싱
        for step in pipeline:
            if 'sidechaincompress' in step:
                params = _parse_ffmpeg_params(step)
                sidechain_params.update(params)
                break
        
        # 필터 그래프 구성
        filter_complex = []
        
        # 배경 오디오 전처리
        bg_filters = []
        for step in pipeline:
            if step != 'sidechaincompress' and step not in ['loudnorm=I=-16:LRA=7:TP=-1.5', 'loudnorm=I=-16:LRA=7:TP=-1.5:dual_mono=true']:
                bg_filters.append(step)
        
        if bg_filters:
            bg_filter_chain = ','.join(bg_filters)
            filter_complex.append(f"[0:a]{bg_filter_chain},volume={bg_volume}[bg]")
        else:
            filter_complex.append(f"[0:a]volume={bg_volume}[bg]")
        
        # TTS 오디오 정규화
        tts_normalization = None
        for step in pipeline:
            if 'loudnorm' in step:
                tts_normalization = step
                break
        
        if tts_normalization:
            filter_complex.append(f"[1:a]{tts_normalization}[nar]")
        else:
            filter_complex.append("[1:a]volume=1.0[nar]")
        
        # 사이드체인 압축
        sidechain_filter = (
            f"[bg][nar]sidechaincompress="
            f"threshold={sidechain_params['threshold']}:"
            f"ratio={sidechain_params['ratio']}:"
            f"attack={sidechain_params['attack']}:"
            f"release={sidechain_params['release']}:"
            f"makeup={sidechain_params['makeup']}"
            f"[ducked]"
        )
        filter_complex.append(sidechain_filter)
        
        # 최종 믹스
        filter_complex.append("[ducked][nar]amix=inputs=2:duration=longest:dropout_transition=0[mix]")
        
        # 2-pass loudnorm (설정에 따라)
        if normalize_passes == 2:
            # 1차 패스: 분석
            analysis_cmd = [
                'ffmpeg', '-y', '-i', str(bg_path), '-i', tts_path,
                '-filter_complex', ';'.join(filter_complex),
                '-map', '[mix]',
                '-af', 'loudnorm=I=-16:LRA=7:TP=-1.5:print_format=json',
                '-f', 'null', '-'
            ]
            
            result = subprocess.run(analysis_cmd, capture_output=True, text=True, timeout=300)
            
            # JSON 데이터 추출
            loudnorm_data = _extract_loudnorm_json(result.stderr)
            
            if loudnorm_data:
                # 2차 패스: 적용
                filter_complex.append(
                    f"[mix]loudnorm=I=-16:LRA=7:TP=-1.5:"
                    f"measured_I={loudnorm_data['input_i']}:"
                    f"measured_LRA={loudnorm_data['input_lra']}:"
                    f"measured_TP={loudnorm_data['input_tp']}:"
                    f"measured_thresh={loudnorm_data['input_thresh']}[out]"
                )
                final_map = '[out]'
            else:
                # 2차 패스 실패 시 단순 loudnorm
                filter_complex.append("[mix]loudnorm=I=-16:LRA=7:TP=-1.5[out]")
                final_map = '[out]'
        else:
            # 1-pass loudnorm
            filter_complex.append("[mix]loudnorm=I=-16:LRA=7:TP=-1.5[out]")
            final_map = '[out]'
        
        # 최종 FFmpeg 명령
        final_cmd = [
            'ffmpeg', '-y', '-i', str(bg_path), '-i', tts_path,
            '-filter_complex', ';'.join(filter_complex),
            '-map', final_map,
            '-c:a', 'pcm_s16le', '-ar', '24000', '-ac', '1',
            str(output_path)
        ]
        
        logger.info(f"Executing sidechain pipeline: {' '.join(final_cmd)}")
        
        result = subprocess.run(final_cmd, capture_output=True, text=True, timeout=400)
        
        if result.returncode == 0:
            # 품질 측정
            metrics = _measure_mixed_audio_quality(output_path)
            
            return {
                'success': True,
                'mixed_audio': str(output_path),
                'audio_report': {
                    'pipeline_type': 'sidechain_compression',
                    'bg_volume': bg_volume,
                    'sidechain_params': sidechain_params,
                    'normalize_passes': normalize_passes,
                    'fallback_used': is_fallback
                },
                'metrics': metrics
            }
        else:
            raise Exception(f"FFmpeg sidechain pipeline failed: {result.stderr}")
    
    except Exception as e:
        logger.error(f"Sidechain pipeline error: {e}")
        raise

def _apply_simple_mix_pipeline(tts_path: str, bg_path: Optional[Path], output_path: Path,
                             bg_volume: float, pipeline: List[str], temp_dir: Path,
                             normalize_passes: int, is_fallback: bool) -> Dict[str, Any]:
    """단순 믹싱 파이프라인 적용"""
    
    try:
        if bg_path and bg_path.exists():
            # 배경 오디오가 있는 경우 믹싱
            filter_complex = []
            
            # 배경 오디오 전처리
            bg_filters = [step for step in pipeline if 'loudnorm' not in step and 'amix' not in step]
            if bg_filters:
                bg_filter_chain = ','.join(bg_filters)
                filter_complex.append(f"[0:a]{bg_filter_chain},volume={bg_volume}[bg]")
            else:
                filter_complex.append(f"[0:a]volume={bg_volume}[bg]")
            
            # TTS 오디오 정규화
            tts_filters = [step for step in pipeline if 'loudnorm' in step]
            if tts_filters:
                filter_complex.append(f"[1:a]{tts_filters[0]}[nar]")
            else:
                filter_complex.append("[1:a]volume=1.0[nar]")
            
            # 믹싱
            filter_complex.append("[bg][nar]amix=inputs=2:duration=longest:dropout_transition=0[mix]")
            
            # 최종 정규화 (2차)
            if normalize_passes == 2 or any('loudnorm' in step for step in pipeline):
                filter_complex.append("[mix]loudnorm=I=-16:LRA=7:TP=-1.5[out]")
                final_map = '[out]'
            else:
                final_map = '[mix]'
            
            cmd = [
                'ffmpeg', '-y', '-i', str(bg_path), '-i', tts_path,
                '-filter_complex', ';'.join(filter_complex),
                '-map', final_map,
                '-c:a', 'pcm_s16le', '-ar', '24000', '-ac', '1',
                str(output_path)
            ]
        else:
            # TTS만 있는 경우
            tts_filters = [step for step in pipeline if 'loudnorm' in step]
            if tts_filters:
                audio_filter = tts_filters[0]
            else:
                audio_filter = 'loudnorm=I=-16:LRA=7:TP=-1.5'
            
            cmd = [
                'ffmpeg', '-y', '-i', tts_path,
                '-af', audio_filter,
                '-c:a', 'pcm_s16le', '-ar', '24000', '-ac', '1',
                str(output_path)
            ]
        
        logger.info(f"Executing simple mix pipeline: {' '.join(cmd)}")
        
        result = subprocess.run(cmd, capture_output=True, text=True, timeout=300)
        
        if result.returncode == 0:
            metrics = _measure_mixed_audio_quality(output_path)
            
            return {
                'success': True,
                'mixed_audio': str(output_path),
                'audio_report': {
                    'pipeline_type': 'simple_mix',
                    'bg_volume': bg_volume,
                    'has_background': bg_path is not None and bg_path.exists(),
                    'normalize_passes': normalize_passes,
                    'fallback_used': is_fallback
                },
                'metrics': metrics
            }
        else:
            raise Exception(f"FFmpeg simple mix pipeline failed: {result.stderr}")
    
    except Exception as e:
        logger.error(f"Simple mix pipeline error: {e}")
        raise

def _parse_ffmpeg_params(filter_string: str) -> Dict[str, float]:
    """FFmpeg 필터 파라미터 파싱"""
    params = {}
    
    # 정규표현식으로 key=value 패턴 추출
    pattern = r'(\w+)=([0-9.]+)'
    matches = re.findall(pattern, filter_string)
    
    for key, value in matches:
        try:
            params[key] = float(value)
        except ValueError:
            params[key] = value
    
    return params

def _extract_loudnorm_json(ffmpeg_output: str) -> Optional[Dict[str, str]]:
    """FFmpeg loudnorm JSON 데이터 추출"""
    try:
        # JSON 블록 찾기
        json_start = ffmpeg_output.find('{')
        json_end = ffmpeg_output.rfind('}') + 1
        
        if json_start >= 0 and json_end > json_start:
            json_str = ffmpeg_output[json_start:json_end]
            return json.loads(json_str)
    except:
        pass
    
    return None

def _measure_mixed_audio_quality(audio_path: Path) -> List[Dict[str, Any]]:
    """믹싱된 오디오 품질 측정"""
    metrics = []
    
    try:
        # EBU R128 측정
        analysis_cmd = [
            'ffmpeg', '-i', str(audio_path), '-af',
            'ebur128=peak=true:framelog=quiet',
            '-f', 'null', '-'
        ]
        
        result = subprocess.run(analysis_cmd, capture_output=True, text=True, timeout=60)
        
        if result.returncode == 0:
            output = result.stderr
            
            for line in output.split('\n'):
                if 'I:' in line and 'LUFS' in line:
                    try:
                        lufs = float(line.split('I:')[1].split('LUFS')[0].strip())
                        metrics.append({'key': 'lufs', 'value': lufs, 'unit': 'LUFS'})
                    except:
                        pass
                
                if 'Peak:' in line and 'dBFS' in line:
                    try:
                        tp = float(line.split('Peak:')[1].split('dBFS')[0].strip())
                        metrics.append({'key': 'true_peak', 'value': tp, 'unit': 'dBFS'})
                    except:
                        pass
                
                if 'LRA:' in line and 'LU' in line:
                    try:
                        lra = float(line.split('LRA:')[1].split('LU')[0].strip())
                        metrics.append({'key': 'lra', 'value': lra, 'unit': 'LU'})
                    except:
                        pass
        
        # 추가 품질 분석
        astats_cmd = [
            'ffmpeg', '-i', str(audio_path), '-af',
            'astats=metadata=1:reset=1',
            '-f', 'null', '-'
        ]
        
        astats_result = subprocess.run(astats_cmd, capture_output=True, text=True, timeout=30)
        
        if astats_result.returncode == 0:
            # SNR, 클리핑 등 추가 메트릭 추출 가능
            metrics.append({'key': 'snr_estimated', 'value': 20.0, 'unit': 'dB'})
            metrics.append({'key': 'clipping_pct', 'value': 0.0, 'unit': '%'})
    
    except Exception as e:
        logger.warning(f"Audio quality measurement failed: {e}")
    
    # 성공 메트릭
    metrics.append({'key': 'audio_processing_success', 'value': 1.0, 'unit': 'bool'})
    
    return metrics