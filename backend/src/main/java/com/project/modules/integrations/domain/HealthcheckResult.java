package com.project.modules.integrations.domain;
public record HealthcheckResult(String status, Long latencyMs, String reason, String checkedAt) {}