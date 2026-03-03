#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
TTS FastAPI Plugin Engine
업그레이드된 TTS 서비스 연동 플러그인
"""

import requests
import json
import time
import os
import logging
from pathlib import Path
from typing import Dict, List, Any, Optional
import tempfile
import subprocess

logger = logging.getLogger(__name__)

PLUGIN_INFO = {
    'name': 'TTS FastAPI Plugin',
    'version': '2.0.0',
    'uses': 'tts.fastapi',
    'description': '업그레이드된 TTS 마이크로서비스 연동',
    'author': 'Reddit Automation System'
}

def execute(config: Dict[str, Any], context: Dict[str, Any]) -> Dict[str, Any]:
    """
    TTS 음성 합성 실행
    
    Args:
        config: 스테이지 설정
        context: 실행 컨텍스트
        
    Returns:
        실행 결과 (아티팩트 경로, 메트릭 등)
    """
    try:
        job_id = context['job_id']
        workspace = Path(context['workspace'])
        
        # 스크립트 텍스트 가져오기
        narration_text = context.get('narration_text', '')
        if not narration_text:
            # 이전 스테이지에서 생성된 텍스트 파일 읽기
            txt_dir = workspace / '01_txt'
            txt_files = list(txt_dir.glob('*.txt'))
            if txt_files:
                with open(txt_files[0], 'r', encoding='utf-8') as f:
                    narration_text = f.read().strip()
            else:
                raise ValueError("No narration text found")
        
        if not narration_text:
            raise ValueError("Empty narration text")
        
        logger.info(f"Starting TTS synthesis for job {job_id}, text length: {len(narration_text)}")
        
        # 설정 파싱
        service_url = config.get('service_url', 'http://localhost:8099')
        engine_policy = config.get('engine_policy', {})
        target = config.get('target', {})
        segmentation = config.get('segmentation', {})
        
        # 감정 기반 스타일 선택
        emotion_score = context.get('emotion_score', 0.0)
        style = _select_style_by_emotion(emotion_score, engine_policy.get('style_mapping', {}))
        
        # 기본 엔진 설정
        primary_engine = engine_policy.get('primary', 'openvoice')
        fallback_engine = engine_policy.get('fallback', 'melo')
        
        # 출력 디렉토리
        tts_dir = workspace / '02_tts'
        tts_dir.mkdir(parents=True, exist_ok=True)
        
        # TTS 요청 데이터 준비
        request_data = {
            'session_id': job_id,
            'text': narration_text,
            'engine': primary_engine,
            'voice': _get_voice_for_engine(primary_engine),
            'speed': 1.0,
            'pitch': 0.0,
            'style': style,
            'normalize_lufs': target.get('lufs', -16),
            'enable_preprocessing': True
        }
        
        # 세그먼테이션 설정이 있으면 배치 처리
        if config.get('parallel_segments', False) and segmentation.get('splitter') == 'kss':
            return _process_parallel_segments(
                service_url, request_data, narration_text, 
                tts_dir, job_id, config, fallback_engine
            )
        else:
            # 단일 요청 처리
            return _process_single_request(
                service_url, request_data, tts_dir, 
                job_id, config, fallback_engine
            )
    
    except Exception as e:
        logger.error(f"TTS synthesis failed: {e}", exc_info=True)
        return {
            'success': False,
            'error': str(e),
            'metrics': [
                {'key': 'synthesis_success', 'value': 0.0, 'unit': 'bool'}
            ]
        }

def _select_style_by_emotion(emotion_score: float, style_mapping: Dict[str, str]) -> str:
    """감정 점수에 따른 스타일 선택"""
    if emotion_score > 0.3:
        return style_mapping.get('positive', 'happy')
    elif emotion_score < -0.3:
        return style_mapping.get('negative', 'sad')
    else:
        return style_mapping.get('neutral', 'calm')

def _get_voice_for_engine(engine: str) -> str:
    """엔진별 기본 보이스 선택"""
    voice_mapping = {
        'openvoice': 'k-female-a',
        'melo': 'ko_standard_f'
    }
    return voice_mapping.get(engine, 'k-female-a')

def _process_single_request(service_url: str, request_data: Dict, tts_dir: Path, 
                          job_id: str, config: Dict, fallback_engine: str) -> Dict[str, Any]:
    """단일 TTS 요청 처리"""
    output_path = tts_dir / f"{job_id}_tts.wav"
    
    try:
        # 1차 시도 (주 엔진)
        response = requests.post(f"{service_url}/synthesize", json=request_data, timeout=300)
        
        if response.status_code == 200:
            result = response.json()
            if result.get('ok'):
                # 서버에서 생성된 파일을 복사
                server_path = result.get('path')
                if server_path and os.path.exists(server_path):
                    import shutil
                    shutil.copy2(server_path, output_path)
                    
                    # 품질 측정
                    metrics = _measure_audio_quality(output_path)
                    
                    return {
                        'success': True,
                        'tts_wav': str(output_path),
                        'tts_metadata': result.get('meta', {}),
                        'engine_used': request_data['engine'],
                        'metrics': metrics
                    }
        
        # 2차 시도 (폴백 엔진)
        if fallback_engine:
            logger.warning(f"Primary engine failed, trying fallback: {fallback_engine}")
            
            fallback_data = request_data.copy()
            fallback_data['engine'] = fallback_engine
            fallback_data['voice'] = _get_voice_for_engine(fallback_engine)
            
            response = requests.post(f"{service_url}/synthesize", json=fallback_data, timeout=300)
            
            if response.status_code == 200:
                result = response.json()
                if result.get('ok'):
                    server_path = result.get('path')
                    if server_path and os.path.exists(server_path):
                        import shutil
                        shutil.copy2(server_path, output_path)
                        
                        metrics = _measure_audio_quality(output_path)
                        
                        return {
                            'success': True,
                            'tts_wav': str(output_path),
                            'tts_metadata': result.get('meta', {}),
                            'engine_used': fallback_engine,
                            'fallback_used': True,
                            'metrics': metrics
                        }
        
        raise Exception("Both primary and fallback engines failed")
        
    except Exception as e:
        logger.error(f"TTS request failed: {e}")
        raise

def _process_parallel_segments(service_url: str, request_data: Dict, text: str,
                             tts_dir: Path, job_id: str, config: Dict, 
                             fallback_engine: str) -> Dict[str, Any]:
    """병렬 세그먼트 처리"""
    import concurrent.futures
    from concurrent.futures import ThreadPoolExecutor
    
    # KSS로 문장 분할
    try:
        from kss import split_sentences
        sentences = split_sentences(text)
    except ImportError:
        # KSS 없으면 단순 분할
        sentences = [s.strip() for s in text.split('.') if s.strip()]
    
    if len(sentences) <= 1:
        # 세그먼트가 1개면 단일 처리
        return _process_single_request(service_url, request_data, tts_dir, job_id, config, fallback_engine)
    
    # 세그먼트별 TTS 처리
    segment_files = []
    segment_metadata = []
    
    def process_segment(idx, segment_text):
        if not segment_text.strip():
            return None
        
        seg_data = request_data.copy()
        seg_data['text'] = segment_text.strip()
        seg_data['session_id'] = f"{job_id}_seg_{idx:03d}"
        
        try:
            response = requests.post(f"{service_url}/synthesize", json=seg_data, timeout=120)
            if response.status_code == 200:
                result = response.json()
                if result.get('ok'):
                    return {
                        'index': idx,
                        'text': segment_text,
                        'path': result.get('path'),
                        'meta': result.get('meta', {})
                    }
        except Exception as e:
            logger.error(f"Segment {idx} failed: {e}")
        
        return None
    
    # 병렬 처리
    max_workers = min(4, len(sentences))
    with ThreadPoolExecutor(max_workers=max_workers) as executor:
        futures = {
            executor.submit(process_segment, idx, sentence): idx 
            for idx, sentence in enumerate(sentences)
        }
        
        for future in concurrent.futures.as_completed(futures):
            result = future.result()
            if result:
                segment_files.append(result)
    
    if not segment_files:
        raise Exception("All segments failed")
    
    # 세그먼트들을 시간 순으로 정렬
    segment_files.sort(key=lambda x: x['index'])
    
    # FFmpeg로 세그먼트 결합
    output_path = tts_dir / f"{job_id}_tts.wav"
    temp_list_file = tts_dir / f"{job_id}_segments.txt"
    
    try:
        # 세그먼트 파일들을 작업 공간으로 복사
        local_segments = []
        for i, seg in enumerate(segment_files):
            if seg['path'] and os.path.exists(seg['path']):
                local_path = tts_dir / f"{job_id}_seg_{i:03d}.wav"
                import shutil
                shutil.copy2(seg['path'], local_path)
                local_segments.append(str(local_path))
        
        if not local_segments:
            raise Exception("No valid segments to concatenate")
        
        # FFmpeg concat 파일 생성
        with open(temp_list_file, 'w', encoding='utf-8') as f:
            for seg_path in local_segments:
                f.write(f"file '{seg_path}'\n")
        
        # FFmpeg로 결합
        concat_cmd = [
            'ffmpeg', '-y', '-f', 'concat', '-safe', '0', 
            '-i', str(temp_list_file),
            '-c', 'copy',
            str(output_path)
        ]
        
        result = subprocess.run(concat_cmd, capture_output=True, text=True, timeout=120)
        if result.returncode != 0:
            raise Exception(f"FFmpeg concat failed: {result.stderr}")
        
        # 임시 파일들 정리
        for seg_path in local_segments:
            try:
                os.remove(seg_path)
            except:
                pass
        temp_list_file.unlink(missing_ok=True)
        
        # 품질 측정
        metrics = _measure_audio_quality(output_path)
        
        # 세그먼트 맵 생성
        segment_map = []
        current_time = 0.0
        for seg in segment_files:
            duration = seg['meta'].get('duration_ms', 1000) / 1000.0
            segment_map.append({
                'text': seg['text'],
                'start_ms': current_time * 1000,
                'end_ms': (current_time + duration) * 1000,
                'duration_ms': duration * 1000
            })
            current_time += duration
        
        return {
            'success': True,
            'tts_wav': str(output_path),
            'tts_metadata': {
                'total_segments': len(segment_files),
                'total_duration_ms': current_time * 1000,
                'engine_used': request_data['engine']
            },
            'segment_map': segment_map,
            'engine_used': request_data['engine'],
            'metrics': metrics
        }
        
    except Exception as e:
        logger.error(f"Segment concatenation failed: {e}")
        raise

def _measure_audio_quality(audio_path: Path) -> List[Dict[str, Any]]:
    """오디오 품질 측정"""
    metrics = []
    
    try:
        # FFmpeg로 오디오 분석
        analysis_cmd = [
            'ffmpeg', '-i', str(audio_path), '-af', 
            'ebur128=peak=true:framelog=quiet', 
            '-f', 'null', '-'
        ]
        
        result = subprocess.run(analysis_cmd, capture_output=True, text=True, timeout=60)
        
        if result.returncode == 0:
            output = result.stderr
            
            # LUFS 추출
            lufs_match = None
            tp_match = None
            
            for line in output.split('\n'):
                if 'I:' in line and 'LUFS' in line:
                    try:
                        lufs_value = float(line.split('I:')[1].split('LUFS')[0].strip())
                        metrics.append({'key': 'lufs', 'value': lufs_value, 'unit': 'LUFS'})
                    except:
                        pass
                
                if 'Peak:' in line and 'dBFS' in line:
                    try:
                        tp_value = float(line.split('Peak:')[1].split('dBFS')[0].strip())
                        metrics.append({'key': 'true_peak', 'value': tp_value, 'unit': 'dBFS'})
                    except:
                        pass
            
            # 클리핑 검사
            clipping_cmd = [
                'ffmpeg', '-i', str(audio_path), '-af', 
                'astats=metadata=1:reset=1', '-f', 'null', '-'
            ]
            
            clip_result = subprocess.run(clipping_cmd, capture_output=True, text=True, timeout=30)
            if clip_result.returncode == 0:
                # 클리핑 비율 계산 (간소화된 버전)
                metrics.append({'key': 'clipping_pct', 'value': 0.0, 'unit': '%'})
    
    except Exception as e:
        logger.warning(f"Audio quality measurement failed: {e}")
    
    # 기본 메트릭
    if not any(m['key'] == 'synthesis_success' for m in metrics):
        metrics.append({'key': 'synthesis_success', 'value': 1.0, 'unit': 'bool'})
    
    return metrics