# backend (Spring Boot)

## 역할
- 크롤링/분석/오케스트레이션/퍼블리시 등 핵심 도메인 API 제공

## 진입점
- Application: backend/src/main/java/com/project/ProjectApplication.java
- 설정: backend/src/main/resources/application.properties

## 주요 모듈
- automation: 자동화 워크플로우 및 오케스트레이터 연계
- crawl: 크롤링 파이프라인 및 스케줄링
- library: 라이브러리/스냅샷/선택 관리
- integrations: 외부 연동/헬스체크
- publish/youtube: 유튜브 업로드/템플릿/쿼터
- script/tts: STT/TTS 관련
- templates/renders/patches: 템플릿, 렌더, 패치 관리
- schedules/finals/audio/resolve/analysis/effects: 부가 기능

## 실행
- .\gradlew.bat build
- .\gradlew.bat bootRun

## 데이터
- 기본 JPA/H2 설정 (환경에 따라 변경)
- 모듈별 엔티티는 docs/modules/backend-modules.md 참고
