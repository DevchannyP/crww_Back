# CRAWLING-SAAS MSA 전환 계획

## 목표
- 현재 모놀리식 구조를 서비스/모듈 경계가 명확한 MSA 구조로 전환
- 기능별 소유권과 배포 단위를 분리하여 변경 범위 최소화 및 확장성 향상

## 전제 및 범위
- 백엔드: Spring Boot 3, 프론트: Next.js 14, 오케스트레이터: Python 유지
- 초기에는 모놀리식 → 모듈 분리 → 서비스 분리 순으로 단계 전환
- 기존 기능과 API 호환성 유지가 최우선

## 서비스/모듈 구성안
| 서비스 | 주요 책임 | 데이터 소유 | 비고 |
|---|---|---|---|
| api-gateway | 인증/인가, 라우팅, BFF | 없음 | 기존 API 경로 유지 |
| auth-service | 사용자/권한 | auth_db | JWT/OAuth 확장 |
| crawl-service | Reddit 크롤링/수집 | crawl_db | rate limit 포함 |
| analysis-service | 댓글 분석/스크립트 생성 | analysis_db | 모델 호출 분리 |
| orchestration-service | 작업 제출/상태/체크포인트 | orchestration_db | 현재 Java↔Python 연계 유지 |
| media-service | TTS/FFmpeg 파이프라인 제어 | media_db | Python 엔진 연계 |
| asset-service | 파일/아티팩트 관리 | asset_db | 저장소 추상화 |
| audit-service | 감사/이벤트 로깅 | audit_db | 구조화 로그 |

## 공통 모듈(공유 라이브러리)
- contract: OpenAPI/JSON Schema, 에러 규격, 이벤트 스키마
- shared-infra: 공통 로깅/트레이싱, 인증 토큰 검증
- domain-events: 비동기 이벤트 타입 정의(배포 독립)

## 통신 패턴
- 동기: REST (내부 호출은 타임아웃/재시도 기본)
- 비동기: 이벤트 버스(작업 완료/실패/아티팩트 생성)
- 계약 우선: OpenAPI/Schema 기반 코드 생성

## 데이터 전략
- 1단계: 기존 DB 유지 + 스키마 분리(서비스별 스키마)
- 2단계: 서비스별 DB로 분리, 읽기 복제/CDC 도입 고려
- 3단계: 이벤트 기반 상태 동기화(최소 결합)

## 리포지토리 구조(모노레포 유지)
```
/services
  /api-gateway
  /auth-service
  /crawl-service
  /analysis-service
  /orchestration-service
  /media-service
  /asset-service
  /audit-service
/frontend
/orchestrator
/libs
  /contract
  /shared-infra
  /domain-events
```

## 단계별 실행 계획
### 0단계: 현황 파악 및 경계 정의
- 모놀리식 내부 모듈 의존성 그래프 작성
- 데이터 소유권/접근 패턴 정리

### 1단계: 모듈화(단일 배포 유지)
- 백엔드 내부를 서비스 경계별 패키지/모듈로 재구성
- 공통 라이브러리 분리(계약/에러/로깅)

### 2단계: 서비스 분리(핵심 우선)
- crawl-service, orchestration-service 우선 분리
- api-gateway 도입으로 기존 API 유지

### 3단계: 확장 및 고도화
- analysis-service, media-service 분리
- 이벤트 버스 도입 및 비동기 처리 전환

## 인프라 및 운영
- 서비스 디스커버리/설정 관리/시크릿 관리 도입
- 분산 추적, 구조화 로그, 메트릭 표준화
- CI/CD 파이프라인을 서비스 단위로 분리

## 테스트 전략
- 계약 테스트(OpenAPI/Schema) 기본화
- 서비스 간 통합 테스트는 스테이징에서 자동화
- 회귀 테스트는 기존 API 호환성 기준으로 수행

## 리스크 및 대응
- 데이터 분리로 인한 정합성 문제 → 이벤트/재처리 전략
- 서비스 호출 지연 → 타임아웃/캐시/백오프 기본화
- 운영 복잡도 증가 → 표준 템플릿/옵저버빌리티 강화
