# TO-BE Modular Monolith (Strangler-first)

Goals: keep current repo, enforce domain boundaries, allow later extraction to services.

Backend (Spring Boot)
```
backend/src/main/java/com/project/modules/
  automation/        # sessions, checkpoints, workflow orchestration
  crawl/             # reddit crawling
  scripts/           # script/TTS job lifecycle
  templates/         # TTS/video templates
  videos/            # video assets, finals
  publish/           # upload/export
  schedules/         # scheduling, triggers
  integrations/      # ext. service calls/webhooks
  shared/            # cross-cutting (config, auth, errors, utils)
```
Rules: domain -> application -> infrastructure (one-way). Shared must be stable and dependency-inverted (interfaces in domain, impl in infra).

Frontend (Next.js app router)
```
frontend/features/
  automation/
  crawl/
  scripts/
  templates/
  videos/
  publish/
  schedules/
  integrations/
  finals/
  home/
frontend/shared/    # ui primitives, hooks, api client
frontend/api/       # route handlers per domain
```
Rules: features import shared only; avoid feature-to-feature coupling except via shared contracts/types.

Orchestrator (Python)
```
orchestrator/services/
  automation/      # job lifecycle, state
  tts/             # tts_fastapi engine integration
  alignment/       # align_korean
  ffmpeg_audio/    # audio pipeline
  ffmpeg_video/    # video edit/render
  quality/         # QC checks
  shared/          # config, logging, db
```
Rules: engines expose thin interfaces; orchestration pipeline uses interfaces, not concrete scripts.

Data/ownership (stepwise):
- Automation DB (session/checkpoint) owned by automation module.
- Crawl data owned by crawl module.
- Templates owned by templates module; TTS cache/files owned by tts service (Python).
- Video artifacts owned by videos/publish module; orchestrator only transiently handles paths.

Strangler plan:
1) Enforce package-by-feature in backend (move shared utilities last). Add ArchUnit checks later.
2) Frontend align components into features/ folders; keep app routes thin, delegating to feature containers.
3) Orchestrator engines already modular; relocate under services/ when touching code.
4) Introduce API/client type definitions per domain (shared dto) to decouple UI/BE.
5) Extract tts/orchestrator as separate deployables only after contracts hardened.
