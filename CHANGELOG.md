## [Unreleased] — 2025-09-06
- Fix build: add spring-retry and AOP, provide backward-compatible adapter methods in services to resolve compile errors in orchestrator integration (no API/DTO changes).
 - Fix downloads path management: default to D:\CrawlingSaas\downloads on Windows (if available), ensure trailing separator and auto-create directory; orchestrator now uses normalized base path for correct date/category folders.
