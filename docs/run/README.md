# 실행 가이드 (로컬 개발)

## 공통 요구 사항
- Java 17+
- Node.js 18+
- Python 3.10+
- FFmpeg
- Git

## 환경 변수 (공통)
- REDDIT_CLIENT_ID, REDDIT_CLIENT_SECRET, REDDIT_USER_AGENT
- ORCHESTRATOR_URL (default: http://localhost:8100)
- DOWNLOAD_BASE_PATH (default: <repo>/backend/data/downloads)
- FFMPEG_PATH, YTDLP_PATH, PYTHON_BIN

## 백엔드 (Spring Boot)
- 위치: backend/
- 빌드: .\gradlew.bat build
- 실행: .\gradlew.bat bootRun
- 기본 API: http://localhost:8080

## 프론트엔드 (Next.js)
- 위치: frontend/
- 설치: npm ci
- 실행(개발): npm run dev
- 실행(프로덕션): npm run build && npm run start
- 기본 UI: http://localhost:3000

## 오케스트레이터 (Python)
- 위치: orchestrator/
- 상태 체크: python orchestrator/bootstrap/system_check.py
- 실행: python orchestrator/orchestrator.py

## TTS 서비스
- 위치: tools/tts/
- 실행: python tools/tts/app_tts.py

## 빠른 점검
- 백엔드: GET /actuator/health (설정 시)
- 오케스트레이터: POST /api/jobs/submit (테스트 요청)
