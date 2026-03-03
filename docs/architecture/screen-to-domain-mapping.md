# Screen → Domain/Service Mapping

| Route (app) | Purpose | Primary Domain | Backend Touchpoints | Orchestrator/TTS | Notes |
| --- | --- | --- | --- | --- | --- |
| / | Landing overview | home | N/A | N/A | Static entry |
| /automation | Automation dashboard | automation | `AutomationController`, `AutomationOrchestrator`, checkpoints | orchestrator jobs status | Shows automation sessions |
| /automation/detail/[id] | Session detail/logs | automation | `AutomationController#getSession`, `VideoJobCheckpointService` | N/A | Reads checkpoints/logs |
| /automation/workflow | Workflow builder/run | automation | `IntegratedWorkflowController`, `IntegratedWorkflowService` | orchestrator pipelines | Launches TTS/render pipelines |
| /crawl | Crawl jobs | crawl | `CrawlController`, `CrawlExecutor` | N/A | Manage fetch jobs |
| /finals | Final outputs | videos | `FinalVideoManagementService` | N/A | Lists delivered videos |
| /integrations | External integrations | integrations | `TestCallService`, webhook endpoints | N/A | Health/test calls |
| /publish | Publishing flows | publish | `VideoPublishController` (YouTube) | N/A | Upload/export |
| /schedules | Pipelines scheduling | schedules | `SchedulesController`, sched entities | N/A | Cron/interval configs |
| /scripts | Script/TTS run | scripts + tts | `VideoJobController` (script+tts), `TemplateOrchestrationService` | orchestrator TTS engine | Kicks off TTS only flow |
| /templates | Template management | templates | `TemplateController`, `TemplateInitializationService`, `TtsTemplateService` | N/A | CRUD templates |
| /videos | Video catalog | videos | `VideoController`, `VideoProcessingService` | N/A | Video status/files |
| /automation detail (TTS logs) | TTS checkpoint view | automation + tts | `VideoJobCheckpointService`, `VideoJobEventEntity` | tts.fastapi engine | Read-only logs |
| Health/CLI | Service health | shared | N/A | `orchestrator.py --help/status`, `tools/tts/app_tts.py --help` | CLI smoke |

Data ownership (current):
- automation: workflow session, checkpoints, job events.
- crawl: reddit posts/comments.
- scripts/tts: templates, TTS job metadata.
- videos/publish: video artifacts, publish tasks.
- schedules: pipeline schedules.

Gaps/assumptions:
- Integrations/publish use YouTube upload placeholders (no creds committed).
- TTS audio files stored under tools/tts data path; orchestrator state in sqlite `orchestrator/state.db`.
