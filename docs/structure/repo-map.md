# 레포 구조 맵

## 최상위 디렉터리
- backend/: Spring Boot API 및 핵심 도메인 로직
- frontend/: Next.js UI
- orchestrator/: 파이썬 오케스트레이터 및 엔진
- tools/: 부가 도구 (TTS 등)
- docs/: 문서 모음
- tests/: 스모크/통합 테스트
- misc/: 생성물/기타 파일 보관

## 설계 원칙
- 기능 책임 기준으로 모듈과 문서를 1:1 매칭
- 실행/운영 문서는 docs/run에 집중
- 구조/모듈 맵은 docs/structure 및 docs/modules에서 관리
