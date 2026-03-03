# Step D 핵심 플로우 시나리오 (≥10)

1) `/` 홈: When 랜딩 요청 → Then 기본 홈 렌더.
2) `/automation`: When 자동화 대시보드 열기 → Then 세션/체크포인트 목록 표시.
3) `/automation/detail/[id]`: Given 세션 ID → When 상세 페이지 조회 → Then 상태/로그 표시.
4) `/automation/workflow`: When 워크플로우 페이지 열기 → Then 실행/상태 카드 노출.
5) `/crawl`: When 크롤 페이지 열기 → Then 크롤 작업 트리거 UI 표시.
6) `/finals`: When 완성본 페이지 열기 → Then 최종 영상 목록/다운로드 표시.
7) `/integrations`: When 연동 페이지 열기 → Then 연동 상태/테스트 버튼 표시.
8) `/publish`: When 퍼블리시 페이지 열기 → Then 업로드/메타데이터 옵션 표시.
9) `/schedules`: When 스케줄 페이지 열기 → Then 예약 목록/CRUD 표시.
10) `/scripts`: When 스크립트/TTS 페이지 열기 → Then 스크립트/TTS 실행 버튼 표시.
11) `/templates`: When 템플릿 페이지 열기 → Then TTS/비디오 템플릿 선택/CRUD 표시.
12) `/videos`: When 비디오 목록 페이지 열기 → Then 영상 상태/링크 표시.
13) TTS CLI: When `python tools/tts/app_tts.py --help` → Then 0 종료, Usage 출력, 포트 미바인딩.
14) Orchestrator CLI: When `python orchestrator/orchestrator.py --help` → Then 0 종료, usage 출력.
