Mission: Fix backend compile errors with minimal changes (Reddit automation orchestrator integration).

RCA: Missing spring-retry dependency for @EnableRetry and absent adapter/helper methods referenced by orchestrator controller/service.

Options:
- A) Add spring-retry + AOP and provide adapter methods in services (chosen)
- B) Refactor callers to new service APIs
- C) Remove retry/related calls

Plan:
1) Reproduce build failure
2) Add dependencies (spring-retry, aop)
3) Add adapter methods in VideoJobCheckpointService, FileManagementService, AuditLogService
4) Rebuild and verify

Result: backend builds successfully (gradle build -x test).

