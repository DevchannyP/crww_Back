# 🎬 Reddit TTS Video Orchestrator

완전히 새로 설계된 Reddit 자동화 TTS 동영상 편집 시스템의 핵심 오케스트레이터입니다.

## 🏗️ 시스템 아키텍처

### 핵심 구조
```
🎯 Orchestrator (Python) - 중앙 조정자
├── 🔄 DSL Pipeline System - 선언적 워크플로우
├── 🔌 Plugin Engines - 모듈화된 처리 엔진
├── 📊 Quality Gates - 품질 검증 시스템
├── 🛠️ Bootstrap System - 자가진단 및 설정
└── 🌐 Java Backend Integration - 기존 시스템 연동

🎤 TTS Service (Python FastAPI) - 한국어 특화
├── MeloTTS + OpenVoice V2 엔진
├── KSS 문장 분할 + g2pK 발음 처리
└── EBU R128 loudness 정규화

🖥️ Java Backend - 기존 Reddit 크롤링 시스템
├── Spring Boot REST API
├── Reddit 데이터 관리
└── 워크플로우 세션 관리
```

## 🚀 주요 기능

### 1. 🎯 중앙 오케스트레이션
- **상태기계 기반 작업 관리**: 각 작업의 생명주기를 안전하게 관리
- **SQLite 기반 상태 추적**: 모든 작업 상태와 진행률을 영구 저장
- **비동기 플러그인 실행**: 각 처리 단계를 독립적으로 실행
- **자동 실패 복구**: 오류 발생 시 폴백 메커니즘 자동 적용

### 2. 📝 DSL Pipeline System
```yaml
# 파이프라인 예시: orchestrator/dsl/presets/reddit_video_ko.yaml
name: "Korean Reddit Video Pipeline"
stages:
  - name: "content_curation"
    uses: "curate.reddit"
    config:
      language: "ko"
      content_filter: "family_friendly"
  
  - name: "tts_generation"
    uses: "tts.fastapi"
    config:
      engine: "melo"
      voice: "ko_standard_f"
      normalize_lufs: -16
```

### 3. 🔌 플러그인 엔진
- **TTS FastAPI** (`orchestrator/engines/tts_fastapi/`): 한국어 TTS 통합
- **FFmpeg Audio Pipeline** (`orchestrator/engines/ffmpeg_audio_pipeline/`): 사이드체인 덕킹 및 EBU R128 정규화
- **Korean Subtitle Alignment** (`orchestrator/engines/align_korean/`): aeneas + TTS-ASR 폴백
- **FFmpeg Video Edit** (`orchestrator/engines/ffmpeg_video_edit/`): GPU 가속 비디오 편집
- **Quality Check** (`orchestrator/engines/quality_check/`): 종합 품질 검증

### 4. 📊 품질 게이트 시스템
- **오디오 품질**: LUFS, True Peak, LRA, SNR 자동 검증
- **비디오 품질**: 해상도, 비트레이트, 키프레임 간격 검증
- **자막 품질**: 타이밍 정확도, 겹침 검출, 길이 검증
- **콘텐츠 품질**: NSFW 필터링, 독성 점수 측정

### 5. 🛠️ 자가진단 및 부트스트랩
- **시스템 진단** (`orchestrator/bootstrap/system_check.py`): FFmpeg, GPU, 폰트, 종속성 확인
- **자동 설정** (`orchestrator/bootstrap/auto_setup.py`): 누락된 구성 요소 자동 설치
- **상태 모니터링** (`orchestrator/bootstrap/health_monitor.py`): 실시간 시스템 상태 모니터링

## 📋 사용법

### 1. 시스템 설정 및 진단

```bash
# 전체 시스템 진단
python orchestrator/cli.py diagnose

# 자동 설정 실행
python orchestrator/cli.py setup --auto

# 헬스 모니터링 시작
python orchestrator/cli.py monitor --daemon
```

### 2. 오케스트레이터 서버 시작

```bash
# 개발 모드
python orchestrator/cli.py serve --reload

# 프로덕션 모드
python orchestrator/cli.py serve --host 0.0.0.0 --port 8100 --workers 4
```

### 3. TTS 서비스 시작

```bash
# TTS 서비스 시작
cd tools/tts
python app_tts.py
```

### 4. Java 백엔드 연동

```bash
# 백엔드 빌드 및 실행
cd backend
./gradlew bootRun
```

### 5. 작업 제출 및 모니터링

```bash
# 텍스트 기반 비디오 생성
python orchestrator/cli.py submit --text "안녕하세요, 테스트입니다." --wait

# 작업 상태 확인
python orchestrator/cli.py status --job-id <job-id>

# 활성 작업 목록
python orchestrator/cli.py status --list
```

## 🔧 설정

### 환경 변수
```bash
# TTS 서비스
export TTS_PORT=8099
export TTS_DATA_PATH=data/tts

# 오케스트레이터
export ORCHESTRATOR_DB_PATH=data/jobs/orchestrator.db
export ORCHESTRATOR_LOG_LEVEL=INFO

# Java 백엔드 연동
export APP_BASE_URL=http://localhost:8080
export ORCHESTRATOR_URL=http://localhost:8100
```

### 설정 파일
- `orchestrator/config.yaml`: 오케스트레이터 메인 설정
- `tools/tts/config.yaml`: TTS 서비스 설정
- `orchestrator/dsl/presets/`: 파이프라인 프리셋들

## 🎯 워크플로우 예시

### Reddit 게시물 → 한국어 TTS 비디오

1. **콘텐츠 큐레이션**: Reddit API에서 게시물 수집 및 필터링
2. **TTS 생성**: MeloTTS로 한국어 음성 합성 (KSS + g2pK 전처리)
3. **오디오 믹싱**: 배경음악과 사이드체인 덕킹으로 믹싱
4. **자막 정렬**: aeneas 강제 정렬 (실패 시 TTS-ASR 폴백)
5. **비디오 편집**: GPU 가속 인코딩으로 최종 영상 생성
6. **품질 검증**: 모든 출력물의 품질 기준 확인

### Java 백엔드 연동 플로우

1. **작업 제출**: Java → `POST /api/automation/orchestrator/submit`
2. **비동기 처리**: Python 오케스트레이터에서 파이프라인 실행
3. **진행률 업데이트**: 실시간 체크포인트 업데이트
4. **웹훅 알림**: 완료 시 Java 백엔드로 결과 전송
5. **파일 관리**: 완성된 비디오를 적절한 위치로 이동

## 📊 모니터링 및 로깅

### 로그 레벨
- **DEBUG**: 상세한 디버깅 정보
- **INFO**: 일반 진행 상황
- **WARNING**: 주의사항 및 폴백 사용
- **ERROR**: 오류 발생 및 복구 시도
- **CRITICAL**: 시스템 레벨 심각한 문제

### 메트릭 수집
- 작업 처리 시간 및 성공률
- 각 플러그인별 성능 지표
- 품질 게이트 통과율
- 시스템 리소스 사용량

## 🧪 테스트

### 통합 테스트 실행
```bash
python test_integration.py
```

### 개별 컴포넌트 테스트
```bash
# 시스템 진단 테스트
python -c "from orchestrator.bootstrap import SystemChecker; print(SystemChecker().run_full_diagnostic())"

# TTS 서비스 테스트
curl -X POST http://localhost:8099/synthesize -H "Content-Type: application/json" -d '{"session_id": "test", "text": "테스트"}'
```

## 📈 성능 특성

### 처리 성능
- **TTS 생성**: ~2초/분 (한국어, MeloTTS)
- **오디오 처리**: ~1초/분 (사이드체인 덕킹 포함)
- **자막 정렬**: ~5초/분 (aeneas 기준)
- **비디오 편집**: GPU 가속 시 ~30초/분

### 시스템 요구사항
- **최소 메모리**: 4GB RAM
- **권장 메모리**: 8GB+ RAM
- **스토리지**: 10GB+ 여유공간
- **GPU**: NVIDIA/AMD/Intel 하드웨어 인코더 (선택사항)

### 확장성
- **동시 작업**: 최대 10개 (메모리에 따라 조정 가능)
- **큐 용량**: 무제한 (SQLite 기반)
- **플러그인**: 동적 로딩 지원

## 🔒 보안 고려사항

- **파일 시스템 접근**: 작업공간 내로 제한
- **입력 검증**: 모든 텍스트 및 URL 입력 검증
- **리소스 제한**: 메모리 및 CPU 사용량 모니터링
- **로그 보안**: 민감한 정보 마스킹 처리

## 🐛 문제 해결

### 일반적인 문제들

1. **FFmpeg 오류**: `python orchestrator/cli.py diagnose` 실행
2. **TTS 서비스 연결 실패**: 포트 8099 확인
3. **GPU 인코딩 실패**: 소프트웨어 인코딩으로 자동 폴백
4. **메모리 부족**: 동시 작업 수 줄이기
5. **디스크 공간 부족**: 캐시 정리 실행

### 디버깅 도구
```bash
# 상세 로그 출력
python orchestrator/cli.py --verbose <command>

# 시스템 상태 확인
python orchestrator/cli.py monitor --report

# 리소스 정리
python orchestrator/cli.py clean --all
```

## 📚 추가 자료

- **API 문서**: 오케스트레이터 서버 실행 후 `http://localhost:8100/docs`
- **플러그인 개발 가이드**: `orchestrator/engines/README.md`
- **DSL 스키마**: `orchestrator/dsl/pipeline.schema.json`
- **설정 예시**: `orchestrator/config.yaml.example`

---

**🎉 완전히 새로운 아키텍처로 구축된 Reddit TTS 동영상 자동화 시스템을 경험해보세요!**

*이 시스템은 기존의 모든 한계를 극복하고, 확장 가능하며 유지보수가 용이한 마이크로서비스 아키텍처를 채택했습니다.*