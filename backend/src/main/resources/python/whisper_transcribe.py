#!/usr/bin/env python3
import sys
import whisper
import os

def transcribe_audio(file_path):
    """
    Whisper를 사용하여 오디오/비디오 파일을 텍스트로 변환
    """
    try:
        if not os.path.exists(file_path):
            print(f"❌ 파일이 존재하지 않습니다: {file_path}")
            return None
            
        # Whisper 모델 로드 (base 모델 사용, 빠르고 정확함)
        print("🔄 Whisper 모델 로딩 중...")
        model = whisper.load_model("base")
        
        print(f"🎵 파일 변환 중: {file_path}")
        result = model.transcribe(file_path, language="ko")  # 한국어로 설정
        
        transcript = result["text"].strip()
        
        if transcript:
            print("✅ STT 변환 성공!")
            print(transcript)
            return transcript
        else:
            print("⚠️ 변환된 텍스트가 없습니다.")
            return ""
            
    except Exception as e:
        print(f"❌ STT 변환 중 오류 발생: {str(e)}")
        return None

def main():
    if len(sys.argv) != 2:
        print("사용법: python whisper_transcribe.py <audio_file_path>")
        sys.exit(1)
    
    file_path = sys.argv[1]
    transcript = transcribe_audio(file_path)
    
    if transcript is None:
        sys.exit(1)  # 실패
    else:
        sys.exit(0)  # 성공

if __name__ == "__main__":
    main()