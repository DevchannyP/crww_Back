#!/usr/bin/env python3
"""
MeloTTS 음성 합성 스크립트
Usage: python melotts_synth.py --text "합성할 텍스트" --yaml config.yaml --out output.wav

MIT 라이선스 MeloTTS 사용 (상업적 용도 허용)
실제 환경에서는 MeloTTS README의 예제 코드로 교체 필요
"""

import argparse
import yaml
import os
import hashlib
import subprocess
import sys
from pathlib import Path

def load_yaml_config(yaml_path):
    """YAML 설정 파일 로드"""
    try:
        with open(yaml_path, 'r', encoding='utf-8') as f:
            return yaml.safe_load(f)
    except Exception as e:
        print(f'YAML 로드 실패: {e}', file=sys.stderr)
        return {}

def generate_cache_key(text, config):
    """캐시 키 생성"""
    voice_preset = config.get('voice_preset', 'default')
    content = f"{text}::{voice_preset}"
    return hashlib.sha1(content.encode('utf-8')).hexdigest()

def synth_text(text, config):
    """
    실제 MeloTTS 호출 - 현재는 테스트용 사인파 생성
    실제 환경에서는 MeloTTS 공식 API 호출로 교체
    """
    try:
        # MeloTTS 실제 호출 예시 (주석 처리됨)
        # from melo.api import TTS
        # device = 'auto'  # 'cuda', 'cpu' 등
        # model = TTS(language=config.get('language', 'ko'), device=device)
        # speaker_ids = model.hps.data.spk2id
        # output = model.tts_to_file(text, speaker_ids[config.get('speaker', 'KO')], output_path=None)
        # return output  # bytes
        
        # 테스트용 사인파 생성 (실제로는 위 코드로 교체)
        duration = min(len(text) * 0.1, 30.0)  # 텍스트 길이에 비례, 최대 30초
        sample_rate = config.get('sample_rate', 22050)
        
        # ffmpeg로 사인파 생성
        cmd = [
            'ffmpeg', '-f', 'lavfi', '-i', 
            f'sine=frequency=440:duration={duration}:sample_rate={sample_rate}',
            '-f', 'wav', '-'
        ]
        
        result = subprocess.run(cmd, capture_output=True, check=True)
        return result.stdout
        
    except subprocess.CalledProcessError as e:
        print(f'FFmpeg 실행 실패: {e}', file=sys.stderr)
        return None
    except Exception as e:
        print(f'음성 합성 실패: {e}', file=sys.stderr)
        return None

def normalize_lufs(wav_path, lufs_target):
    """EBU R128 라우드니스 정규화"""
    try:
        temp_path = wav_path + '.temp.wav'
        cmd = [
            'ffmpeg', '-i', wav_path,
            '-af', f'loudnorm=I={lufs_target}:TP=-1.5:LRA=11:print_format=summary',
            '-y', temp_path
        ]
        
        result = subprocess.run(cmd, capture_output=True, text=True)
        
        if result.returncode == 0:
            os.replace(temp_path, wav_path)
            print(f'라우드니스 정규화 완료: {lufs_target} LUFS')
        else:
            print(f'정규화 실패: {result.stderr}', file=sys.stderr)
            if os.path.exists(temp_path):
                os.remove(temp_path)
    except Exception as e:
        print(f'정규화 오류: {e}', file=sys.stderr)

def main():
    parser = argparse.ArgumentParser(description='MeloTTS 음성 합성')
    parser.add_argument('--text', required=True, help='합성할 텍스트')
    parser.add_argument('--yaml', required=True, help='설정 YAML 파일')
    parser.add_argument('--out', required=True, help='출력 WAV 파일')
    parser.add_argument('--cache-dir', default='cache/tts', help='캐시 디렉토리')
    
    args = parser.parse_args()
    
    # 설정 로드
    config = load_yaml_config(args.yaml)
    if not config:
        sys.exit(1)
    
    print(f'음성 합성 시작: {len(args.text)}자')
    print(f'보이스 프리셋: {config.get("voice_preset", "default")}')
    
    # 캐시 확인
    cache_dir = Path(args.cache_dir)
    cache_dir.mkdir(parents=True, exist_ok=True)
    
    cache_key = generate_cache_key(args.text, config)
    cache_file = cache_dir / f"{cache_key}.wav"
    
    if cache_file.exists():
        print(f'캐시에서 복사: {cache_file}')
        import shutil
        shutil.copy2(cache_file, args.out)
        print(f'SYNTH CACHED: {args.out}')
        return
    
    # 음성 합성 실행
    wav_bytes = synth_text(args.text, config)
    if wav_bytes is None:
        print('합성 실패', file=sys.stderr)
        sys.exit(1)
    
    # 출력 경로 생성
    out_path = Path(args.out)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    
    # WAV 파일 저장
    with open(out_path, 'wb') as f:
        f.write(wav_bytes)
    
    # 라우드니스 정규화
    lufs = config.get('normalize_lufs', -23)
    if lufs:
        try:
            normalize_lufs(str(out_path), lufs)
        except Exception as e:
            print(f'정규화 건너뜀: {e}')
    
    # 캐시 저장
    try:
        import shutil
        shutil.copy2(args.out, cache_file)
        print(f'캐시 저장: {cache_file}')
    except Exception as e:
        print(f'캐시 저장 실패: {e}')
    
    print(f'SYNTH DONE: {args.out}')

if __name__ == '__main__':
    main()