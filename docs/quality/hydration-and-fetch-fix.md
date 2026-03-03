# Hydration & Fetch Fix Summary

- 원인
  - WorkflowManager가 SSR 시점과 CSR 시점에 동일하지 않은 UI를 그리며 경고 발생 가능: 브라우저 의존 데이터 로드 직후 바로 렌더, 포트/로케이션 로그 부재.
  - API 클라이언트가 절대 127.0.0.1 베이스로만 URL을 구성해 클라이언트에서 CORS/실패(`Failed to fetch`) 발생.
- 변경
  - `frontend/app/automation/components/WorkflowManager.tsx`: mounted 게이트 추가로 SSR 출력 안정화, 개발 모드에서 hydration 디버그 로그 추가.
  - `frontend/lib/api/client.ts`: URL 정규화(buildUrl), Same-origin /api 우선, 브라우저 origin 사용, no-store fetch, 안전한 디버그 로그 및 에러 메시지 개선.
  - `frontend/test/apiClient.smoke.ts` + `npm run test:smoke`: URL 정규화와 fetch 호출 스모크.
  - 문서/로그: `_logs/fetch_debug.log`, `_logs/fix_frontend_build.log`, `_logs/fix_smoke.log`.
- 검증
  - `npm run test:smoke` (ts-node) → fetch-debug 로그 확인.
  - `npm run build` → _logs/fix_frontend_build.log.
  - TTS/Orchestrator/Backend 기존 회귀 로그 유지.
- 권고
  - 운영시 `/api/*` Next 라우트 핸들러 또는 프록시 사용, 외부 호출은 서버 측에서만.
  - 개발용 디버그 로그는 NODE_ENV=production에서 자동 비활성화.
