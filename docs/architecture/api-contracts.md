# API / Event Contracts (Draft)

Principles: REST first, JSON, UTF-8, ISO-8601 times, idempotent-safe where possible. Authentication/authorization not defined here (assume future token layer).

## Automation
- `POST /api/automation/run`  
  - body: `{ sessionName, pipeline?, options? }`  
  - resp: `{ sessionId, status }`
- `GET /api/automation/sessions/{id}` -> session detail, checkpoints, logs.
- `POST /api/automation/sessions/{id}/retry` -> restart failed stage.

## Workflow (Script+TTS+Render)
- `POST /api/automation/workflow`  
  - body: `{ scriptText, ttsTemplateId, videoTemplateId?, bgm?, options? }`  
  - resp: `{ jobId, sessionId, status }`
- `GET /api/automation/workflow/{jobId}/status` -> `{ status, checkpoints[], artifacts[] }`

## Crawl
- `POST /api/crawl/jobs` -> enqueue crawl; `{ subreddit, windowHours, limit }`
- `GET /api/crawl/jobs/{id}` -> job status/logs
- `GET /api/crawl/posts` -> list crawled posts (filter by status/time)

## Scripts/TTS
- `POST /api/scripts/tts` -> kick TTS-only; `{ text, ttsTemplateId, sessionId? }`
- `GET /api/scripts/tts/{jobId}/status` -> `{ status, wavPath?, error? }`
- `POST /api/templates/tts` -> CRUD for TTS templates

## Templates
- `GET /api/templates` -> list all (video/tts)
- `POST /api/templates/video` -> create/update video template

## Videos / Finals
- `GET /api/videos` -> list videos with status and paths
- `GET /api/videos/{id}` -> detail, artifacts
- `POST /api/videos/{id}/publish` -> trigger publish (YouTube, etc.)

## Publish
- `POST /api/publish/youtube` -> `{ videoId, credentialsRef?, metadata }`
- `GET /api/publish/tasks/{id}` -> status/log

## Schedules
- `POST /api/schedules` -> create schedule `{ cron, pipeline, options }`
- `GET /api/schedules` -> list
- `POST /api/schedules/{id}/run` -> manual trigger

## Integrations
- `POST /api/integrations/test-call` -> simple health echo
- `POST /api/webhooks/{provider}` -> webhook ingress

## Orchestrator/TTS (Python)
- Orchestrator CLI: `python orchestrator/orchestrator.py {run|enqueue|worker|report|status}`
- TTS service: `POST /synthesize` `{ session_id, text, engine, voice, ... }` -> `{ ok, path, meta }`; `GET /` -> status; `POST /batch_synthesize`, `DELETE /cache`.

## Events (outline)
- `automation.checkpoint.recorded`: `{ sessionId, stage, status, metadata }`
- `tts.job.completed`: `{ jobId, sessionId, wavPath, engine, voice, lufs }`
- `video.render.completed`: `{ jobId, sessionId, videoPath, duration }`
- `publish.completed`: `{ taskId, videoId, provider, url }`

## Dependency rules
- Frontend feature calls its domain API only.
- Backend modules expose controllers per domain; cross-domain calls go through application services, not repositories.
- Orchestrator invoked via REST/CLI; avoid Java code directly touching Python internals.
