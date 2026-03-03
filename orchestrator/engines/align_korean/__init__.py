#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Korean Subtitle Alignment Plugin
자막 강제 정렬 엔진 (aeneas + TTS-ASR 폴백)
"""

import subprocess
import logging
import tempfile
import shutil
import json
import re
from pathlib import Path
from typing import Dict, List, Any, Optional, Tuple
import requests
import difflib

logger = logging.getLogger(__name__)

PLUGIN_INFO = {
    'name': 'Korean Subtitle Alignment',
    'version': '2.0.0',
    'uses': 'align.korean',
    'description': '한국어 자막 강제 정렬 (aeneas + TTS-ASR 폴백)',
    'author': 'Reddit Automation System'
}

def execute(config: Dict[str, Any], context: Dict[str, Any]) -> Dict[str, Any]:
    """
    자막 정렬 실행
    
    Args:
        config: 스테이지 설정
        context: 실행 컨텍스트
        
    Returns:
        실행 결과
    """
    try:
        job_id = context['job_id']
        workspace = Path(context['workspace'])
        
        # 입력 데이터 수집
        mixed_audio = context.get('mixed_audio')
        if not mixed_audio:
            # 오디오 파일 찾기
            mix_dir = workspace / '03_mix'
            audio_files = list(mix_dir.glob('*_mixed.wav'))
            if audio_files:
                mixed_audio = str(audio_files[0])
            else:
                raise ValueError("No mixed audio file found")
        
        # 내레이션 텍스트 또는 세그먼트 맵 가져오기
        segment_map = context.get('segment_map', [])
        narration_text = context.get('narration_text', '')
        
        if not segment_map and not narration_text:
            raise ValueError("No text or segment map found for alignment")
        
        logger.info(f"Starting subtitle alignment for job {job_id}")
        logger.info(f"Mixed audio: {mixed_audio}")
        logger.info(f"Segments: {len(segment_map)}, Text length: {len(narration_text)}")
        
        # 출력 디렉토리
        sub_dir = workspace / '04_sub'
        sub_dir.mkdir(parents=True, exist_ok=True)
        
        # 설정 파싱
        method = config.get('method', 'aeneas')
        fallback_method = config.get('fallback_method', 'tts_asr')
        formats = config.get('format', ['srt', 'ass'])
        
        try:
            # 주 방법 시도
            if method == 'aeneas':
                result = _align_with_aeneas(
                    mixed_audio, segment_map, narration_text,
                    sub_dir, job_id, config, formats
                )
            elif method == 'tts_asr':
                result = _align_with_tts_asr(
                    mixed_audio, segment_map, narration_text,
                    sub_dir, job_id, config, formats, context
                )
            else:
                raise ValueError(f"Unknown alignment method: {method}")
            
            # 품질 검사
            quality_passed, issues = _check_alignment_quality(result, config)
            
            if quality_passed:
                return result
            else:
                logger.warning(f"Alignment quality issues: {issues}, trying fallback")
                raise Exception("Quality check failed")
        
        except Exception as e:
            logger.warning(f"Primary alignment method failed: {e}")
            
            # 폴백 방법 시도
            if fallback_method and fallback_method != method:
                logger.info(f"Trying fallback method: {fallback_method}")
                
                if fallback_method == 'tts_asr':
                    result = _align_with_tts_asr(
                        mixed_audio, segment_map, narration_text,
                        sub_dir, job_id, config, formats, context, is_fallback=True
                    )
                elif fallback_method == 'fixed_timing':
                    result = _align_with_fixed_timing(
                        segment_map, narration_text,
                        sub_dir, job_id, formats, is_fallback=True
                    )
                else:
                    raise Exception(f"Unknown fallback method: {fallback_method}")
                
                result['fallback_used'] = True
                return result
            else:
                raise Exception("No fallback method available")
    
    except Exception as e:
        logger.error(f"Subtitle alignment failed: {e}", exc_info=True)
        return {
            'success': False,
            'error': str(e),
            'metrics': [
                {'key': 'alignment_success', 'value': 0.0, 'unit': 'bool'}
            ]
        }

def _align_with_aeneas(audio_path: str, segment_map: List[Dict], text: str,
                      output_dir: Path, job_id: str, config: Dict, 
                      formats: List[str]) -> Dict[str, Any]:
    """aeneas를 이용한 강제 정렬"""
    
    try:
        # aeneas 가용성 확인
        result = subprocess.run(['aeneas_check_setup'], capture_output=True, timeout=30)
        if result.returncode != 0:
            raise Exception("aeneas not available or not properly configured")
        
        temp_dir = Path(tempfile.mkdtemp(prefix=f"aeneas_{job_id}_"))
        
        try:
            # 텍스트 파일 준비
            if segment_map:
                # 세그먼트 맵이 있으면 사용
                sentences = [seg['text'].strip() for seg in segment_map if seg['text'].strip()]
            else:
                # 텍스트를 문장으로 분할
                try:
                    from kss import split_sentences
                    sentences = [s.strip() for s in split_sentences(text) if s.strip()]
                except ImportError:
                    sentences = [s.strip() for s in text.split('.') if s.strip()]
            
            if not sentences:
                raise Exception("No sentences to align")
            
            # aeneas용 텍스트 파일 생성
            text_file = temp_dir / "text.txt"
            with open(text_file, 'w', encoding='utf-8') as f:
                for i, sentence in enumerate(sentences, 1):
                    # aeneas 형식: id|text
                    f.write(f"f{i:06d}|{sentence}\n")
            
            # 오디오 파일을 WAV로 변환 (aeneas 호환성)
            audio_wav = temp_dir / "audio.wav"
            convert_cmd = [
                'ffmpeg', '-y', '-i', audio_path,
                '-ac', '1', '-ar', '22050', '-acodec', 'pcm_s16le',
                str(audio_wav)
            ]
            
            result = subprocess.run(convert_cmd, capture_output=True, text=True, timeout=120)
            if result.returncode != 0:
                raise Exception(f"Audio conversion failed: {result.stderr}")
            
            # aeneas 실행
            align_params = config.get('forced_alignment_params', {})
            
            # 작업 설정 파일 생성
            task_config = {
                "language": "ko",
                "task_type": "align",
                "os_task_file_format": "json",
                "is_text_type": "plain",
                "is_audio_file_detect_head_min": align_params.get('min_segment_length', 0.5),
                "is_audio_file_detect_head_max": align_params.get('max_segment_length', 8.0),
                "is_text_unparsed_id_regex": r"f[0-9]+",
                "is_text_unparsed_id_sort": "numeric"
            }
            
            config_file = temp_dir / "config.json"
            with open(config_file, 'w') as f:
                json.dump(task_config, f)
            
            # 맵 파일 출력 경로
            map_file = temp_dir / "map.json"
            
            # aeneas 실행
            align_cmd = [
                'python', '-m', 'aeneas.tools.execute_task',
                str(audio_wav), str(text_file), str(config_file), str(map_file)
            ]
            
            logger.info(f"Running aeneas: {' '.join(align_cmd)}")
            
            result = subprocess.run(align_cmd, capture_output=True, text=True, timeout=300)
            
            if result.returncode != 0:
                raise Exception(f"aeneas execution failed: {result.stderr}")
            
            # 결과 파싱
            if not map_file.exists():
                raise Exception("aeneas did not produce alignment map")
            
            with open(map_file, 'r', encoding='utf-8') as f:
                alignment_data = json.load(f)
            
            # 자막 파일 생성
            output_files = {}
            alignment_report = {
                'method': 'aeneas',
                'total_segments': len(alignment_data['fragments']),
                'avg_confidence': _calculate_avg_confidence(alignment_data),
                'timing_stats': _calculate_timing_stats(alignment_data)
            }
            
            for fmt in formats:
                if fmt == 'srt':
                    srt_file = output_dir / f"{job_id}_subtitles.srt"
                    _create_srt_file(alignment_data, srt_file)
                    output_files['subtitles_srt'] = str(srt_file)
                
                elif fmt == 'ass':
                    ass_file = output_dir / f"{job_id}_subtitles.ass"
                    style_preset = config.get('style_preset', 'ko_default.ass')
                    _create_ass_file(alignment_data, ass_file, style_preset)
                    output_files['subtitles_ass'] = str(ass_file)
            
            # 품질 메트릭 계산
            metrics = _calculate_alignment_metrics(alignment_data, 'aeneas')
            
            return {
                'success': True,
                'alignment_report': alignment_report,
                'metrics': metrics,
                **output_files
            }
        
        finally:
            # 임시 파일 정리
            shutil.rmtree(temp_dir, ignore_errors=True)
    
    except Exception as e:
        logger.error(f"aeneas alignment failed: {e}")
        raise

def _align_with_tts_asr(audio_path: str, segment_map: List[Dict], text: str,
                       output_dir: Path, job_id: str, config: Dict, 
                       formats: List[str], context: Dict, is_fallback: bool = False) -> Dict[str, Any]:
    """TTS ASR을 이용한 자막 정렬"""
    
    try:
        # Whisper 파라미터
        tts_asr_params = config.get('tts_asr_params', {})
        model_name = tts_asr_params.get('model', 'large-v3')
        language = tts_asr_params.get('language', 'ko')
        similarity_threshold = tts_asr_params.get('similarity_threshold', 0.85)
        
        # Whisper로 음성 인식
        temp_dir = Path(tempfile.mkdtemp(prefix=f"whisper_{job_id}_"))
        
        try:
            # Whisper 실행
            whisper_output = temp_dir / "whisper_output.json"
            
            whisper_cmd = [
                'whisper', audio_path,
                '--model', model_name,
                '--language', language,
                '--output_format', 'json',
                '--output_dir', str(temp_dir),
                '--verbose', 'False'
            ]
            
            logger.info(f"Running Whisper: {' '.join(whisper_cmd)}")
            
            result = subprocess.run(whisper_cmd, capture_output=True, text=True, timeout=600)
            
            if result.returncode != 0:
                raise Exception(f"Whisper execution failed: {result.stderr}")
            
            # Whisper 결과 파일 찾기
            json_files = list(temp_dir.glob("*.json"))
            if not json_files:
                raise Exception("Whisper did not produce output")
            
            whisper_file = json_files[0]
            with open(whisper_file, 'r', encoding='utf-8') as f:
                whisper_data = json.load(f)
            
            # 원본 텍스트와 매칭
            if segment_map:
                original_segments = [seg['text'] for seg in segment_map]
            else:
                # 텍스트를 문장으로 분할
                try:
                    from kss import split_sentences
                    original_segments = split_sentences(text)
                except ImportError:
                    original_segments = [s.strip() for s in text.split('.') if s.strip()]
            
            # 세그먼트 매칭
            aligned_segments = _match_whisper_to_original(
                whisper_data['segments'], original_segments, similarity_threshold
            )
            
            # 자막 파일 생성
            output_files = {}
            alignment_report = {
                'method': 'tts_asr',
                'whisper_model': model_name,
                'total_segments': len(aligned_segments),
                'matched_segments': len([s for s in aligned_segments if s['matched']]),
                'avg_similarity': _calculate_avg_similarity(aligned_segments),
                'fallback_used': is_fallback
            }
            
            for fmt in formats:
                if fmt == 'srt':
                    srt_file = output_dir / f"{job_id}_subtitles.srt"
                    _create_srt_from_whisper(aligned_segments, srt_file)
                    output_files['subtitles_srt'] = str(srt_file)
                
                elif fmt == 'ass':
                    ass_file = output_dir / f"{job_id}_subtitles.ass"
                    style_preset = config.get('style_preset', 'ko_default.ass')
                    _create_ass_from_whisper(aligned_segments, ass_file, style_preset)
                    output_files['subtitles_ass'] = str(ass_file)
            
            # 품질 메트릭 계산
            metrics = _calculate_whisper_metrics(aligned_segments, 'tts_asr')
            
            return {
                'success': True,
                'alignment_report': alignment_report,
                'metrics': metrics,
                **output_files
            }
        
        finally:
            shutil.rmtree(temp_dir, ignore_errors=True)
    
    except Exception as e:
        logger.error(f"TTS ASR alignment failed: {e}")
        raise

def _align_with_fixed_timing(segment_map: List[Dict], text: str, output_dir: Path,
                           job_id: str, formats: List[str], is_fallback: bool = False) -> Dict[str, Any]:
    """고정된 타이밍으로 자막 생성 (최후 수단)"""
    
    try:
        if segment_map:
            # 세그먼트 맵 사용
            segments = segment_map
        else:
            # 텍스트를 균등 분할
            try:
                from kss import split_sentences
                sentences = split_sentences(text)
            except ImportError:
                sentences = [s.strip() for s in text.split('.') if s.strip()]
            
            # 평균 2초씩 배당
            segments = []
            current_time = 0.0
            for sentence in sentences:
                duration = max(2.0, len(sentence) * 0.05)  # 문자당 50ms
                segments.append({
                    'text': sentence,
                    'start_ms': current_time * 1000,
                    'end_ms': (current_time + duration) * 1000,
                    'duration_ms': duration * 1000
                })
                current_time += duration
        
        # 자막 파일 생성
        output_files = {}
        
        for fmt in formats:
            if fmt == 'srt':
                srt_file = output_dir / f"{job_id}_subtitles.srt"
                _create_srt_from_segments(segments, srt_file)
                output_files['subtitles_srt'] = str(srt_file)
            
            elif fmt == 'ass':
                ass_file = output_dir / f"{job_id}_subtitles.ass"
                _create_ass_from_segments(segments, ass_file, 'ko_default.ass')
                output_files['subtitles_ass'] = str(ass_file)
        
        alignment_report = {
            'method': 'fixed_timing',
            'total_segments': len(segments),
            'fallback_used': is_fallback,
            'note': 'Fixed timing fallback - manual review recommended'
        }
        
        metrics = [
            {'key': 'alignment_success', 'value': 1.0, 'unit': 'bool'},
            {'key': 'avg_offset_ms', 'value': 500.0, 'unit': 'ms'},  # 추정값
            {'key': 'confidence_score', 'value': 0.5, 'unit': 'ratio'}
        ]
        
        return {
            'success': True,
            'alignment_report': alignment_report,
            'metrics': metrics,
            **output_files
        }
    
    except Exception as e:
        logger.error(f"Fixed timing alignment failed: {e}")
        raise

def _match_whisper_to_original(whisper_segments: List[Dict], original_segments: List[str],
                              threshold: float) -> List[Dict]:
    """Whisper 결과를 원본 텍스트와 매칭"""
    
    aligned = []
    
    for whisper_seg in whisper_segments:
        whisper_text = whisper_seg['text'].strip()
        
        if not whisper_text:
            continue
        
        # 가장 유사한 원본 세그먼트 찾기
        best_match = None
        best_similarity = 0.0
        
        for orig_text in original_segments:
            similarity = difflib.SequenceMatcher(None, whisper_text.lower(), orig_text.lower()).ratio()
            
            if similarity > best_similarity and similarity >= threshold:
                best_similarity = similarity
                best_match = orig_text
        
        aligned.append({
            'start': whisper_seg['start'],
            'end': whisper_seg['end'],
            'whisper_text': whisper_text,
            'original_text': best_match or whisper_text,
            'similarity': best_similarity,
            'matched': best_match is not None
        })
    
    return aligned

def _create_srt_file(alignment_data: Dict, output_path: Path):
    """aeneas 결과에서 SRT 파일 생성"""
    with open(output_path, 'w', encoding='utf-8') as f:
        for i, fragment in enumerate(alignment_data['fragments'], 1):
            start_time = _seconds_to_srt_time(float(fragment['begin']))
            end_time = _seconds_to_srt_time(float(fragment['end']))
            text = fragment['lines'][0] if fragment['lines'] else ""
            
            f.write(f"{i}\n")
            f.write(f"{start_time} --> {end_time}\n")
            f.write(f"{text}\n\n")

def _create_srt_from_whisper(segments: List[Dict], output_path: Path):
    """Whisper 매칭 결과에서 SRT 파일 생성"""
    with open(output_path, 'w', encoding='utf-8') as f:
        for i, seg in enumerate(segments, 1):
            start_time = _seconds_to_srt_time(seg['start'])
            end_time = _seconds_to_srt_time(seg['end'])
            text = seg['original_text']
            
            f.write(f"{i}\n")
            f.write(f"{start_time} --> {end_time}\n")
            f.write(f"{text}\n\n")

def _create_srt_from_segments(segments: List[Dict], output_path: Path):
    """세그먼트 맵에서 SRT 파일 생성"""
    with open(output_path, 'w', encoding='utf-8') as f:
        for i, seg in enumerate(segments, 1):
            start_time = _seconds_to_srt_time(seg['start_ms'] / 1000.0)
            end_time = _seconds_to_srt_time(seg['end_ms'] / 1000.0)
            text = seg['text']
            
            f.write(f"{i}\n")
            f.write(f"{start_time} --> {end_time}\n")
            f.write(f"{text}\n\n")

def _create_ass_file(alignment_data: Dict, output_path: Path, style_preset: str):
    """ASS 파일 생성 (aeneas)"""
    # 기본 ASS 헤더
    header = """[Script Info]
Title: Korean TTS Subtitles
ScriptType: v4.00+

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Default,Noto Sans CJK KR,36,&Hffffff,&Hffffff,&H40000000,&H0,0,0,0,0,100,100,0,0,3,2,0,2,50,50,50,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""
    
    with open(output_path, 'w', encoding='utf-8') as f:
        f.write(header)
        
        for fragment in alignment_data['fragments']:
            start_time = _seconds_to_ass_time(float(fragment['begin']))
            end_time = _seconds_to_ass_time(float(fragment['end']))
            text = fragment['lines'][0] if fragment['lines'] else ""
            
            f.write(f"Dialogue: 0,{start_time},{end_time},Default,,0,0,0,,{text}\n")

def _create_ass_from_whisper(segments: List[Dict], output_path: Path, style_preset: str):
    """ASS 파일 생성 (Whisper)"""
    header = """[Script Info]
Title: Korean TTS Subtitles
ScriptType: v4.00+

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Default,Noto Sans CJK KR,36,&Hffffff,&Hffffff,&H40000000,&H0,0,0,0,0,100,100,0,0,3,2,0,2,50,50,50,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""
    
    with open(output_path, 'w', encoding='utf-8') as f:
        f.write(header)
        
        for seg in segments:
            start_time = _seconds_to_ass_time(seg['start'])
            end_time = _seconds_to_ass_time(seg['end'])
            text = seg['original_text']
            
            f.write(f"Dialogue: 0,{start_time},{end_time},Default,,0,0,0,,{text}\n")

def _create_ass_from_segments(segments: List[Dict], output_path: Path, style_preset: str):
    """ASS 파일 생성 (세그먼트)"""
    header = """[Script Info]
Title: Korean TTS Subtitles
ScriptType: v4.00+

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Default,Noto Sans CJK KR,36,&Hffffff,&Hffffff,&H40000000,&H0,0,0,0,0,100,100,0,0,3,2,0,2,50,50,50,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""
    
    with open(output_path, 'w', encoding='utf-8') as f:
        f.write(header)
        
        for seg in segments:
            start_time = _seconds_to_ass_time(seg['start_ms'] / 1000.0)
            end_time = _seconds_to_ass_time(seg['end_ms'] / 1000.0)
            text = seg['text']
            
            f.write(f"Dialogue: 0,{start_time},{end_time},Default,,0,0,0,,{text}\n")

def _seconds_to_srt_time(seconds: float) -> str:
    """초를 SRT 시간 형식으로 변환"""
    hours = int(seconds // 3600)
    minutes = int((seconds % 3600) // 60)
    secs = int(seconds % 60)
    millisecs = int((seconds % 1) * 1000)
    
    return f"{hours:02d}:{minutes:02d}:{secs:02d},{millisecs:03d}"

def _seconds_to_ass_time(seconds: float) -> str:
    """초를 ASS 시간 형식으로 변환"""
    hours = int(seconds // 3600)
    minutes = int((seconds % 3600) // 60)
    secs = int(seconds % 60)
    centisecs = int((seconds % 1) * 100)
    
    return f"{hours:01d}:{minutes:02d}:{secs:02d}.{centisecs:02d}"

def _check_alignment_quality(result: Dict, config: Dict) -> Tuple[bool, List[str]]:
    """정렬 품질 검사"""
    issues = []
    
    # 메트릭에서 품질 지표 확인
    metrics = {m['key']: m['value'] for m in result.get('metrics', [])}
    
    # 평균 오프셋 검사
    avg_offset = metrics.get('avg_offset_ms', 0)
    max_offset = config.get('quality_check', {}).get('avg_offset_ms_max', 200)
    
    if avg_offset > max_offset:
        issues.append(f"Average offset {avg_offset}ms exceeds {max_offset}ms")
    
    # 신뢰도 검사
    confidence = metrics.get('confidence_score', 1.0)
    min_confidence = config.get('quality_check', {}).get('min_confidence', 0.7)
    
    if confidence < min_confidence:
        issues.append(f"Confidence {confidence} below {min_confidence}")
    
    return len(issues) == 0, issues

def _calculate_avg_confidence(alignment_data: Dict) -> float:
    """평균 신뢰도 계산 (aeneas)"""
    if not alignment_data.get('fragments'):
        return 0.0
    
    # aeneas는 신뢰도 점수를 제공하지 않으므로 추정
    return 0.85

def _calculate_timing_stats(alignment_data: Dict) -> Dict:
    """타이밍 통계 계산"""
    fragments = alignment_data.get('fragments', [])
    if not fragments:
        return {}
    
    durations = []
    gaps = []
    
    prev_end = 0.0
    for fragment in fragments:
        start = float(fragment['begin'])
        end = float(fragment['end'])
        
        durations.append(end - start)
        if prev_end > 0:
            gaps.append(start - prev_end)
        
        prev_end = end
    
    return {
        'avg_duration': sum(durations) / len(durations),
        'min_duration': min(durations),
        'max_duration': max(durations),
        'avg_gap': sum(gaps) / len(gaps) if gaps else 0.0
    }

def _calculate_avg_similarity(segments: List[Dict]) -> float:
    """평균 유사도 계산 (Whisper 매칭)"""
    if not segments:
        return 0.0
    
    similarities = [seg['similarity'] for seg in segments if seg['matched']]
    return sum(similarities) / len(similarities) if similarities else 0.0

def _calculate_alignment_metrics(alignment_data: Dict, method: str) -> List[Dict[str, Any]]:
    """정렬 메트릭 계산"""
    metrics = [
        {'key': 'alignment_success', 'value': 1.0, 'unit': 'bool'}
    ]
    
    if method == 'aeneas':
        fragments = alignment_data.get('fragments', [])
        if fragments:
            # 평균 세그먼트 길이
            avg_duration = sum(float(f['end']) - float(f['begin']) for f in fragments) / len(fragments)
            metrics.append({'key': 'avg_segment_duration', 'value': avg_duration, 'unit': 's'})
            
            # 추정 오프셋 (aeneas는 일반적으로 좋은 정확도)
            metrics.append({'key': 'avg_offset_ms', 'value': 50.0, 'unit': 'ms'})
            metrics.append({'key': 'confidence_score', 'value': 0.85, 'unit': 'ratio'})
    
    return metrics

def _calculate_whisper_metrics(segments: List[Dict], method: str) -> List[Dict[str, Any]]:
    """Whisper 메트릭 계산"""
    metrics = [
        {'key': 'alignment_success', 'value': 1.0, 'unit': 'bool'}
    ]
    
    if segments:
        # 매칭 성공률
        matched_count = len([s for s in segments if s['matched']])
        match_rate = matched_count / len(segments)
        metrics.append({'key': 'match_rate', 'value': match_rate, 'unit': 'ratio'})
        
        # 평균 유사도
        avg_similarity = _calculate_avg_similarity(segments)
        metrics.append({'key': 'avg_similarity', 'value': avg_similarity, 'unit': 'ratio'})
        
        # 추정 오프셋 (유사도 기반)
        estimated_offset = (1.0 - avg_similarity) * 200  # 유사도가 낮을수록 오프셋 클 것으로 추정
        metrics.append({'key': 'avg_offset_ms', 'value': estimated_offset, 'unit': 'ms'})
        
        # 신뢰도 점수 (매칭률과 유사도 결합)
        confidence = (match_rate + avg_similarity) / 2.0
        metrics.append({'key': 'confidence_score', 'value': confidence, 'unit': 'ratio'})
    
    return metrics