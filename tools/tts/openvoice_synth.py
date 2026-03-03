#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
OpenVoice V2 Synthesis Script
MIT Licensed voice cloning with Korean native support
"""

import argparse
import sys
import os
import subprocess
import json
from pathlib import Path

def synthesize_openvoice(text, voice_id, style, speed, pitch, output_path, seed=None):
    """
    OpenVoice V2 synthesis implementation
    Currently placeholder - replace with actual OpenVoice V2 API calls
    """
    try:
        # OpenVoice V2 실제 구현 예시 (주석 처리됨)
        # import openvoice
        # from openvoice import se_extractor
        # from openvoice.api import ToneColorConverter
        
        # base_speaker = f"resources/base_speakers/{voice_id}.pth"
        # target_se, audio_name = se_extractor.get_se(
        #     f"resources/style_speakers/{voice_id}_{style}.wav", 
        #     tone_color_converter, 
        #     target_dir="processed", 
        #     vad=True
        # )
        
        # src_path = f"{audio_name}_out.wav"
        # tone_color_converter.convert(
        #     audio_src_path=src_path,
        #     src_se=source_se, 
        #     tgt_se=target_se, 
        #     output_path=output_path,
        #     message=text
        # )
        
        # 현재는 테스트용 사인파 생성 (실제로는 위 OpenVoice 코드로 교체)
        duration = min(len(text) * 0.08, 25.0)  # 텍스트 길이 기반 시간
        
        # 스타일별 주파수 조정
        base_freq = 300
        if style == "happy":
            base_freq = 350
        elif style == "sad":
            base_freq = 250
        elif style == "angry":
            base_freq = 400
        elif style == "calm":
            base_freq = 280
        
        # 속도와 피치 반영
        adjusted_freq = base_freq + (pitch * 10)
        adjusted_duration = duration / speed
        
        cmd = [
            'ffmpeg', '-f', 'lavfi', '-i',
            f'sine=frequency={adjusted_freq}:duration={adjusted_duration}:sample_rate=24000',
            '-af', 'volume=0.5',  # 볼륨 조정
            '-f', 'wav', output_path
        ]
        
        if seed is not None:
            # 시드를 활용한 노이즈 추가 (재현 가능한 변화)
            noise_level = (seed % 100) / 10000  # 0.0001-0.0099 범위
            cmd = [
                'ffmpeg', '-f', 'lavfi', '-i',
                f'sine=frequency={adjusted_freq}:duration={adjusted_duration}:sample_rate=24000',
                '-f', 'lavfi', '-i', 
                f'anoisesrc=duration={adjusted_duration}:sample_rate=24000:amplitude={noise_level}',
                '-filter_complex', '[0:a][1:a]amix=inputs=2:duration=shortest',
                '-f', 'wav', output_path
            ]
        
        result = subprocess.run(cmd, capture_output=True, check=True)
        
        print(f"OpenVoice synthesis completed: {voice_id}/{style}")
        print(f"Output: {output_path}")
        print(f"Duration: {adjusted_duration:.2f}s, Frequency: {adjusted_freq}Hz")
        
        return True
        
    except subprocess.CalledProcessError as e:
        print(f'FFmpeg error: {e.stderr.decode()}', file=sys.stderr)
        return False
    except Exception as e:
        print(f'OpenVoice synthesis error: {e}', file=sys.stderr)
        return False

def main():
    parser = argparse.ArgumentParser(description='OpenVoice V2 Korean TTS')
    parser.add_argument('--voice', required=True, help='Voice ID (k-female-a, k-male-a, etc.)')
    parser.add_argument('--style', default='neutral', help='Style: calm|happy|sad|angry|neutral')
    parser.add_argument('--text', required=True, help='Text to synthesize')
    parser.add_argument('--speed', type=float, default=1.0, help='Speaking speed (0.5-2.0)')
    parser.add_argument('--pitch', type=float, default=0.0, help='Pitch adjustment (-20 to 20)')
    parser.add_argument('--out', required=True, help='Output WAV file')
    parser.add_argument('--seed', type=int, help='Random seed for reproducible variation')
    
    args = parser.parse_args()
    
    # 유효성 검사
    if not (0.5 <= args.speed <= 2.0):
        print(f'Speed must be between 0.5 and 2.0, got {args.speed}', file=sys.stderr)
        sys.exit(1)
    
    if not (-20 <= args.pitch <= 20):
        print(f'Pitch must be between -20 and 20, got {args.pitch}', file=sys.stderr)
        sys.exit(1)
    
    valid_voices = ['k-female-a', 'k-female-b', 'k-male-a', 'k-male-b']
    if args.voice not in valid_voices:
        print(f'Voice must be one of {valid_voices}, got {args.voice}', file=sys.stderr)
        sys.exit(1)
    
    valid_styles = ['calm', 'happy', 'sad', 'angry', 'neutral']
    if args.style not in valid_styles:
        print(f'Style must be one of {valid_styles}, got {args.style}', file=sys.stderr)
        sys.exit(1)
    
    print(f'OpenVoice V2 synthesis starting:')
    print(f'  Voice: {args.voice}')
    print(f'  Style: {args.style}')
    print(f'  Text: {args.text[:50]}{"..." if len(args.text) > 50 else ""}')
    print(f'  Speed: {args.speed}x')
    print(f'  Pitch: {args.pitch:+.1f}')
    if args.seed:
        print(f'  Seed: {args.seed}')
    
    # 출력 디렉토리 생성
    output_path = Path(args.out)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    
    # OpenVoice 합성 실행
    success = synthesize_openvoice(
        args.text, args.voice, args.style, 
        args.speed, args.pitch, str(output_path), args.seed
    )
    
    if success:
        # 메타데이터 저장
        meta = {
            "engine": "openvoice",
            "voice": args.voice,
            "style": args.style,
            "text": args.text,
            "speed": args.speed,
            "pitch": args.pitch,
            "seed": args.seed,
            "output_path": str(output_path),
            "sample_rate": 24000,
            "language": "ko"
        }
        
        meta_path = output_path.with_suffix('.json')
        with open(meta_path, 'w', encoding='utf-8') as f:
            json.dump(meta, f, ensure_ascii=False, indent=2)
        
        print(f'OPENVOICE_SYNTH_SUCCESS: {output_path}')
        sys.exit(0)
    else:
        print('OPENVOICE_SYNTH_FAILED', file=sys.stderr)
        sys.exit(1)

if __name__ == '__main__':
    main()