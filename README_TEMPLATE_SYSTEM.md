# 🎬 동영상 자동화 템플릿 시스템

## 시스템 개요

ChatGPT 웹 UI + MeloTTS + DaVinci Resolve를 활용한 완전 자동화 파이프라인입니다.

### 주요 특징

- **템플릿 조합형**: 스크립트 × TTS × 영상 템플릿을 자유롭게 조합
- **MIT 라이선스**: MeloTTS 사용으로 상업적 용도 허용
- **확장성**: 새 템플릿 추가 시 기존 시스템에 영향 없음
- **재현성**: 동일한 템플릿 조합으로 일관된 품질 보장

## 🚀 빠른 시작

### 1. 환경 설정

```bash
# Python 환경 설정
cd tools/tts
python -m venv .venv
.venv\Scripts\activate  # Windows
pip install -r requirements.txt

# 백엔드 실행
cd backend
./gradlew bootRun

# 프론트엔드 실행
cd frontend
npm install
npm run dev
```

### 2. 기본 사용 흐름

1. **스크립트 생성**: ChatGPT 웹 UI에서 스토리 대본 생성
2. **빠른 조립**: 생성된 스크립트를 웹 UI에 붙여넣기
3. **자동 처리**: TTS 합성 + DaVinci Resolve 프로젝트 생성
4. **최종 렌더링**: DaVinci Resolve에서 스크립트 실행

## 📝 템플릿 시스템 구조

### 스크립트 템플릿
- **목적**: ChatGPT 프로젝트용 지침과 입력 페이로드 관리
- **구성**: 스타일(코믹/드라마/뉴스), 길이(숏폼/롱폼), 타겟 시청자
- **출력**: JSON 페이로드 → ChatGPT 붙여넣기 → 대본 생성

### TTS 템플릿
- **엔진**: MeloTTS (MIT 라이선스)
- **설정**: 보이스 프리셋, 샘플레이트, 속도, 피치, 라우드니스
- **출력**: WAV 파일 + SRT 자막 파일

### 비디오 템플릿
- **도구**: DaVinci Resolve 스크립팅
- **설정**: 해상도, 플랫폼, 종횡비, 렌더 프리셋, 자막 스타일
- **출력**: Python 스크립트 + Resolve 프로젝트

## 🎯 사용 가이드

### 웹 UI 사용법

1. `http://localhost:3000/automation` 접속
2. **대본 템플릿** 탭에서 템플릿 관리
3. **TTS 템플릿** 탭에서 음성 설정
4. **비디오 작업** 탭에서 전체 파이프라인 실행

### ChatGPT 연동

```json
{
  "meta": { "videoId": "abc123", "style": "comic", "length": "short" },
  "sources": { 
    "title": "영상 제목", 
    "summary": "영상 요약", 
    "topComments": [{"text": "댓글", "sentiment": "positive"}]
  },
  "constraints": { "forbidden": ["금칙어"], "targetAudience": "20-34 코미디 팬" }
}
```

### 빠른 조립 사용법

1. ChatGPT에서 생성한 스크립트 복사
2. **비디오 작업** 탭의 "빠른 조립" 섹션에 붙여넣기
3. "🚀 TTS+비디오 즉시 실행" 버튼 클릭
4. 자동으로 TTS 합성 + Resolve 스크립트 생성

## 🔧 개발자 가이드

### 새 템플릿 추가

#### 스크립트 템플릿
```java
ScriptTemplateEntity template = new ScriptTemplateEntity();
template.setName("new-template");
template.setStyle("custom");
template.setGuidance("ChatGPT 지침 텍스트");
scriptTemplateRepo.save(template);
```

#### TTS 템플릿
```java
TtsTemplateEntity tts = new TtsTemplateEntity();
tts.setName("custom_voice");
tts.setYamlConfig("voice_preset: custom\n...");
ttsTemplateRepo.save(tts);
```

#### 비디오 템플릿
```java
VideoTemplateEntity video = new VideoTemplateEntity();
video.setName("custom_video");
video.setJsonConfig("{\"renderPreset\": \"Custom\"}");
videoTemplateRepo.save(video);
```

### API 엔드포인트

- `GET /api/templates/script` - 스크립트 템플릿 목록
- `POST /api/templates/tts` - TTS 템플릿 생성
- `POST /api/video-jobs` - 비디오 작업 생성
- `POST /api/video-jobs/{id}/process-complete` - 전체 파이프라인 실행

### 기존 AutomationOrchestrator 연동

기존 시스템의 GPT 스크립트 생성 후 자동으로 템플릿 기반 비디오 작업이 생성됩니다:

```java
// AutomationOrchestrator.java:161
generateTemplateBasedVideoJobs(category, today);
```

## 📁 파일 구조

```
backend/
├── src/main/java/.../automation/
│   ├── adapter/persistence/
│   │   ├── ScriptTemplateEntity.java
│   │   ├── TtsTemplateEntity.java
│   │   ├── VideoTemplateEntity.java
│   │   └── VideoJobEntity.java
│   └── app/services/
│       ├── TtsTemplateService.java
│       ├── VideoTemplateService.java
│       ├── TemplateOrchestrationService.java
│       └── TemplateInitializationService.java
├── src/main/resources/
│   └── application.yml
tools/
├── tts/
│   ├── melotts_synth.py
│   ├── requirements.txt
│   └── default-ko.yaml
└── resolve/
    └── resolve_project_template.py
frontend/
└── app/automation/components/
    ├── ScriptTemplateManager.tsx
    ├── TtsTemplateManager.tsx
    └── VideoJobManager.tsx
```

## 🔄 실제 MeloTTS 연동

현재 `melotts_synth.py`는 테스트용 사인파를 생성합니다. 실제 환경에서는:

```python
# 실제 MeloTTS 코드로 교체
from melo.api import TTS
device = 'auto'
model = TTS(language='ko', device=device)
speaker_ids = model.hps.data.spk2id
output = model.tts_to_file(text, speaker_ids['KO'], output_path=None)
```

## 🎨 DaVinci Resolve 설정

1. **Preferences → System → General → External Scripting**: Enable
2. **스크립트 위치**:
   - Windows: `%APPDATA%/Blackmagic Design/DaVinci Resolve/Support/Fusion/Scripts`
   - macOS: `~/Library/Application Support/Blackmagic Design/DaVinci Resolve/Fusion/Scripts`
3. **Python 콘솔**: Workspace → Console

## 🚨 문제 해결

### 일반적인 문제

1. **Python 환경**: `app.paths.python` 설정을 올바른 Python 경로로 수정
2. **경로 설정**: `application.yml`의 `app.paths.base` 확인
3. **MeloTTS**: 실제 모델 설치 후 `melotts_synth.py` 교체
4. **DaVinci Resolve**: 스크립팅 기능 활성화 확인

### 로그 확인

```bash
# 백엔드 로그
tail -f logs/spring.log

# TTS 처리 로그
# 콘솔에서 "TTS: " 접두사로 출력

# Resolve 처리 로그  
# 콘솔에서 "Resolve: " 접두사로 출력
```

## 📊 성능 최적화

- **TTS 캐시**: 동일 텍스트+보이스 조합 캐시로 재합성 방지
- **비동기 처리**: 대용량 작업을 위한 비동기 실행
- **배치 제한**: 카테고리당 최대 5개 작업으로 제한
- **타임아웃**: TTS 5분, Resolve 10분 타임아웃 설정

## 🎯 확장 계획

1. **멀티 보이스**: 대화형 스크립트를 위한 화자 분리
2. **A/B 테스팅**: 동일 스크립트의 다른 템플릿 비교
3. **자동 업로드**: YouTube/TikTok API 연동
4. **품질 평가**: 생성된 콘텐츠의 자동 품질 평가
5. **템플릿 마켓**: 커뮤니티 템플릿 공유 시스템

---

## 라이선스

이 시스템은 MIT 라이선스 MeloTTS를 사용하여 상업적 목적으로 자유롭게 사용 가능합니다.