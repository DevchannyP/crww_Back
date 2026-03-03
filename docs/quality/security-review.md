# Security/Performance Review (Step F)

Checked patterns (manual grep/static scan):
1) Hardcoded secrets: none found. Placeholders only (`application.properties` empty password, driver.*.json labels). Token storage exists in `frontend/store/tokenStore.ts` and backend `Integration` domain — relies on caller-provided tokens (no encryption).
2) Sensitive logging: orchestrator logs plugin load only; no secrets logged. Email health monitor uses blank password by default; still ensure env-based credentials when enabling.
3) SQL injection: backend uses Spring Data JPA repositories; no dynamic string queries spotted in quick scan.
4) Auth/permission: no auth layer enforced on controllers (open REST). Risk if exposed publicly; requires gateway/authn in deployment.
5) Path handling: TTS uses env paths for data/logs; app_tts help path guarded, cache paths under TTS_DATA_PATH. Orchestrator uses sqlite in repo (`orchestrator/state.db`) — acceptable for dev, not for shared prod.
6) Dependencies: frontend `npm ci` reports 3 vulnerabilities (1 critical, 1 high, 1 moderate) — pending upgrade. Python deps unpinned in root `requirements.txt`; tools/tts has pinned example file but not enforced.

Immediate mitigations applied:
- TTS CLI help fast-exit to avoid port bind/log exposure.
- No new secrets introduced; logs remain local under repo paths.

Follow-ups:
- Add authn/authz layer or restrict network exposure of backend/orchestrator.
- Encrypt/store tokens in secure storage (Vault/KMS) instead of plain DB/state.
- Upgrade frontend vulnerable packages and re-run `npm audit`.
- Pin Python deps (root/tts) and add lock to avoid supply-chain drift.
- Move sqlite/state and logs to non-repo path with ACLs for prod.
