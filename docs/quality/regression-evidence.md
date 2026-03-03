# Regression Evidence (Step F)

Runs (logs under `_logs/`):
- Backend: `.\gradlew.bat test` → _logs/stepf_backend_test.log (PASS)
- Frontend: `npm run build` → _logs/stepf_frontend_build.log (PASS)
- Python pytest smoke: `python -m pytest tests/stepd_route_smoke.py -q` → _logs/stepf_pytest.log (PASS)
- TTS CLI help: `python tools/tts/app_tts.py --help` → _logs/stepf_tts_help.log (PASS)
- Orchestrator CLI: `python orchestrator/orchestrator.py --help` → _logs/stepf_orchestrator_help.log (PASS)
- Orchestrator status: `python orchestrator/orchestrator.py status` → _logs/stepf_orchestrator_status.log (PASS)

Scope covered:
- Frontend key routes existence
- TTS CLI help exit without binding ports
- Orchestrator CLI availability/status
- Backend unit tests (module-level)
- Production build of frontend
