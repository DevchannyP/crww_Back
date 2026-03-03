# 백엔드 모듈 맵

## 모듈 목록
| 모듈 | 패키지 경로 | 주요 컨트롤러 | 데이터(엔티티) |
|---|---|---|---|
| automation | com.project.modules.automation | AutomationController, OrchestratorController | AutomationTaskEntity, VideoJobEntity |
| crawl | com.project.modules.crawl | CrawlController, PipelineController | CrawlJobEntity, CrawlItemEntity |
| library | com.project.modules.library | LibraryController, SnapshotController | VideoItemEntity, SnapshotEntity |
| integrations | com.project.modules.integrations | IntegrationController | IntegrationEntity |
| publish-youtube | com.project.modules.publish.youtube | YoutubePublishController | YtPublishTaskEntity, YtTemplateEntity |
| script-tts | com.project.modules.script.tts | SttController | SttJobEntity |
| templates | com.project.modules.templates | TemplateController | (템플릿 엔티티) |
| renders | com.project.modules.renders | RendersController | (렌더 엔티티) |
| patches | com.project.modules.patches | PatchesController | (패치 엔티티) |
| schedules | com.project.modules.schedules | SchedulesController | (스케줄 엔티티) |
| finals | com.project.modules.finals | FinalsController | (엔티티) |
| audio | com.project.modules.audio | AudioController | (엔티티) |
| resolve | com.project.modules.resolve | ResolveController | (엔티티) |
| analysis | com.project.modules.analysis | AnalysisController | (엔티티) |
| effects | com.project.modules.effects | EffectsController | (엔티티) |
| fonts | com.project.modules.fonts | FontsController | (엔티티) |

## 진단 포인트
- 모듈별 컨트롤러 → 서비스 → 리포지토리 순으로 원인 추적
- API 경로는 컨트롤러 클래스 기준으로 확인
