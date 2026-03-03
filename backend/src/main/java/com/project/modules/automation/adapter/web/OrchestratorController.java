package com.project.modules.automation.adapter.web;

import com.project.modules.automation.app.services.OrchestratorIntegrationService;
import com.project.modules.automation.app.services.VideoJobCheckpointService;
import com.project.modules.automation.app.services.AuditLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * 오케스트레이터 통합 컨트롤러
 * Python 오케스트레이터와의 REST API 연동 엔드포인트
 */
@RestController
@RequestMapping("/api/automation/orchestrator")
@CrossOrigin(origins = "*")
public class OrchestratorController {
    
    private static final Logger log = LoggerFactory.getLogger(OrchestratorController.class);
    
    private final OrchestratorIntegrationService orchestratorService;
    private final VideoJobCheckpointService checkpointService;
    private final AuditLogService auditLogService;
    
    public OrchestratorController(
            OrchestratorIntegrationService orchestratorService,
            VideoJobCheckpointService checkpointService,
            AuditLogService auditLogService) {
        this.orchestratorService = orchestratorService;
        this.checkpointService = checkpointService;
        this.auditLogService = auditLogService;
    }
    
    /**
     * 오케스트레이터에 작업 제출
     */
    @PostMapping("/submit")
    public ResponseEntity<Map<String, Object>> submitJob(@RequestBody Map<String, Object> request) {
        try {
            log.info("📤 Received job submission request: {}", request);
            
            // 요청 파라미터 추출
            Long sessionId = getLongFromRequest(request, "sessionId");
            Long postId = getLongFromRequest(request, "postId");
            
            if (sessionId == null || postId == null) {
                return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "error", "sessionId and postId are required"
                ));
            }
            
            // 처리 옵션 추출
            Map<String, Object> options = (Map<String, Object>) request.getOrDefault("options", Map.of());
            
            // 비동기 작업 제출
            CompletableFuture<Map<String, Object>> future = orchestratorService.submitToOrchestrator(
                sessionId, postId, options
            );
            
            // 즉시 응답 (작업은 백그라운드에서 계속)
            Map<String, Object> response = Map.of(
                "success", true,
                "message", "Job submitted to orchestrator",
                "sessionId", sessionId,
                "postId", postId,
                "status", "submitted"
            );
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("❌ Failed to submit job", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "success", false,
                "error", e.getMessage()
            ));
        }
    }
    
    /**
     * 작업 상태 조회
     */
    @GetMapping("/jobs/{sessionId}/{postId}/status")
    public ResponseEntity<Map<String, Object>> getJobStatus(
            @PathVariable Long sessionId,
            @PathVariable Long postId) {
        try {
            
            // 체크포인트에서 최신 상태 조회
            List<Map<String, Object>> checkpoints = checkpointService.getCheckpoints(sessionId, postId);
            
            if (checkpoints.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            
            // 최신 체크포인트
            Map<String, Object> latestCheckpoint = checkpoints.get(checkpoints.size() - 1);
            
            Map<String, Object> response = Map.of(
                "success", true,
                "sessionId", sessionId,
                "postId", postId,
                "status", latestCheckpoint.getOrDefault("status", "unknown"),
                "checkpoints", checkpoints,
                "last_updated", latestCheckpoint.getOrDefault("createdAt", "")
            );
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("❌ Failed to get job status", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "success", false,
                "error", e.getMessage()
            ));
        }
    }
    
    /**
     * 웹훅 엔드포인트 (오케스트레이터 → Java 백엔드)
     */
    @PostMapping("/webhook")
    public ResponseEntity<Map<String, Object>> handleWebhook(@RequestBody Map<String, Object> payload) {
        try {
            log.info("🔗 Received orchestrator webhook: {}", payload);
            
            // 웹훅 데이터 파싱
            String jobId = (String) payload.get("job_id");
            String status = (String) payload.get("status");
            String sessionIdStr = (String) payload.get("session_id");
            String postIdStr = (String) payload.get("post_id");
            
            if (jobId == null || status == null || sessionIdStr == null || postIdStr == null) {
                log.warn("⚠️ Invalid webhook payload: missing required fields");
                return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "error", "Missing required fields: job_id, status, session_id, post_id"
                ));
            }
            
            Long sessionId = Long.parseLong(sessionIdStr);
            Long postId = Long.parseLong(postIdStr);
            
            // 체크포인트 업데이트
            Map<String, Object> webhookData = new HashMap<>();
            webhookData.put("job_id", jobId);
            webhookData.put("status", status);
            webhookData.put("webhook_received_at", System.currentTimeMillis());
            
            // 추가 데이터가 있으면 포함
            if (payload.containsKey("progress")) {
                webhookData.put("progress", payload.get("progress"));
            }
            
            if (payload.containsKey("outputs")) {
                webhookData.put("outputs", payload.get("outputs"));
            }
            
            if (payload.containsKey("error")) {
                webhookData.put("error", payload.get("error"));
            }
            
            checkpointService.updateCheckpoint(sessionId, postId, jobId, 
                "webhook_" + status, webhookData);
            
            // 감사 로그
            auditLogService.logEvent("orchestrator_webhook_received", Map.of(
                "sessionId", sessionId,
                "postId", postId,
                "jobId", jobId,
                "status", status
            ));
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Webhook processed successfully"
            ));
            
        } catch (Exception e) {
            log.error("❌ Failed to process webhook", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "success", false,
                "error", e.getMessage()
            ));
        }
    }
    
    /**
     * 오케스트레이터 상태 확인
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> checkHealth() {
        try {
            Map<String, Object> healthStatus = orchestratorService.checkOrchestratorHealth();
            
            HttpStatus httpStatus = (Boolean) healthStatus.get("orchestrator_available") 
                ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
            
            return ResponseEntity.status(httpStatus).body(healthStatus);
            
        } catch (Exception e) {
            log.error("❌ Health check failed", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "orchestrator_available", false,
                "error", e.getMessage()
            ));
        }
    }
    
    /**
     * 활성 작업 목록 조회
     */
    @GetMapping("/jobs")
    public ResponseEntity<List<Map<String, Object>>> getActiveJobs(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "50") int limit) {
        try {
            
            List<Map<String, Object>> jobs = orchestratorService.getJobs(status, limit);
            
            return ResponseEntity.ok(jobs);
            
        } catch (Exception e) {
            log.error("❌ Failed to fetch active jobs", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(List.of());
        }
    }
    
    /**
     * 작업 재시도
     */
    @PostMapping("/jobs/{sessionId}/{postId}/retry")
    public ResponseEntity<Map<String, Object>> retryJob(
            @PathVariable Long sessionId,
            @PathVariable Long postId,
            @RequestBody(required = false) Map<String, Object> options) {
        try {
            
            if (options == null) {
                options = Map.of();
            }
            
            // 기존 작업 정보 조회하여 재시도
            CompletableFuture<Map<String, Object>> future = orchestratorService.submitToOrchestrator(
                sessionId, postId, options
            );
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Job retry submitted",
                "sessionId", sessionId,
                "postId", postId
            ));
            
        } catch (Exception e) {
            log.error("❌ Failed to retry job", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "success", false,
                "error", e.getMessage()
            ));
        }
    }
    
    /**
     * 작업 취소
     */
    @PostMapping("/jobs/{jobId}/cancel")
    public ResponseEntity<Map<String, Object>> cancelJob(@PathVariable String jobId) {
        try {
            // TODO: 오케스트레이터 작업 취소 API 호출
            log.info("🛑 Job cancellation requested: {}", jobId);
            
            // 임시로 성공 응답
            boolean cancelled = orchestratorService.cancelJob(jobId);
            return ResponseEntity.ok(Map.of(
                "success", cancelled,
                "message", cancelled ? "Job cancellation requested" : "Job cancellation failed",
                "jobId", jobId
            ));
            
        } catch (Exception e) {
            log.error("❌ Failed to cancel job", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "success", false,
                "error", e.getMessage()
            ));
        }
    }
    
    /**
     * 대시보드용 통계 조회
     */
    @GetMapping("/statistics")
    public ResponseEntity<Map<String, Object>> getStatistics(
            @RequestParam(defaultValue = "24") int hours) {
        try {
            
            // 최근 N시간 내의 작업 통계 (체크포인트 기반)
            Map<String, Object> stats = Map.of(
                "total_jobs", 0,
                "completed_jobs", 0,
                "failed_jobs", 0,
                "active_jobs", 0,
                "average_duration_minutes", 0,
                "success_rate_percent", 0.0
            );
            
            // TODO: 실제 통계 구현
            
            return ResponseEntity.ok(stats);
            
        } catch (Exception e) {
            log.error("❌ Failed to get statistics", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "error", e.getMessage()
            ));
        }
    }
    
    /**
     * 요청에서 Long 값 안전하게 추출
     */
    private Long getLongFromRequest(Map<String, Object> request, String key) {
        Object value = request.get(key);
        if (value == null) return null;
        
        try {
            if (value instanceof Number) {
                return ((Number) value).longValue();
            } else if (value instanceof String) {
                return Long.parseLong((String) value);
            }
        } catch (NumberFormatException e) {
            log.warn("Invalid number format for key {}: {}", key, value);
        }
        
        return null;
    }
}
