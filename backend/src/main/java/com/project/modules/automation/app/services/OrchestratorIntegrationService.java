package com.project.modules.automation.app.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.automation.adapter.persistence.*;
import com.project.modules.automation.app.exceptions.AutomationServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.beans.factory.annotation.Qualifier;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.nio.file.Path;
import java.nio.file.Paths;

// Correct entity imports
import com.project.modules.automation.adapter.persistence.WorkflowSessionEntity;
import com.project.modules.automation.adapter.persistence.RedditPostEntity;
import com.project.modules.automation.app.exceptions.AutomationServiceException;
import com.project.modules.automation.app.exceptions.AutomationServiceException.ErrorType;

/**
 * 오케스트레이터 통합 서비스
 * Python 오케스트레이터와의 연동을 담당하는 Java 서비스
 * 
 * 주요 기능:
 * - Reddit 게시물을 오케스트레이터 파이프라인으로 전송
 * - 작업 상태 모니터링 및 업데이트
 * - 완성된 비디오 결과 수신 및 처리
 * - 에러 처리 및 재시도 로직
 */
@Service
@Transactional(rollbackFor = {Exception.class, Error.class})
public class OrchestratorIntegrationService {
    
    private static final Logger log = LoggerFactory.getLogger(OrchestratorIntegrationService.class);
    
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final RedditPostJpaRepository postRepo;
    private final WorkflowSessionJpaRepository sessionRepo;
    private final VideoJobCheckpointService checkpointService;
    private final FileManagementService fileManagementService;
    private final AuditLogService auditLogService;
    
    // 오케스트레이터 설정
    private final String orchestratorBaseUrl;
    private final int maxRetries = 3;
    private final int timeoutMs = 30000;
    
    public OrchestratorIntegrationService(
            @Qualifier("orchestratorRestTemplate") RestTemplate restTemplate,
            ObjectMapper objectMapper,
            RedditPostJpaRepository postRepo,
            WorkflowSessionJpaRepository sessionRepo,
            VideoJobCheckpointService checkpointService,
            FileManagementService fileManagementService,
            AuditLogService auditLogService) {
        
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.postRepo = postRepo;
        this.sessionRepo = sessionRepo;
        this.checkpointService = checkpointService;
        this.fileManagementService = fileManagementService;
        this.auditLogService = auditLogService;
        
        // 환경변수에서 오케스트레이터 URL 읽기
        this.orchestratorBaseUrl = System.getenv().getOrDefault(
            "ORCHESTRATOR_URL", "http://localhost:8100"
        );
    }
    
    /**
     * Reddit 게시물을 오케스트레이터 파이프라인으로 제출
     */
    @Async
    public CompletableFuture<Map<String, Object>> submitToOrchestrator(
            Long sessionId, Long postId, Map<String, Object> options) {
        
        try {
            log.info("📤 Submitting post {} to orchestrator for session {}", postId, sessionId);
            
            // 1. 세션 및 포스트 정보 조회
            var session = sessionRepo.findById(sessionId)
                .orElseThrow(() -> new AutomationServiceException(
                    ErrorType.RESOURCE_NOT_FOUND,
                    "Session not found: " + sessionId,
                    "orch-int"
                ));
            
            var post = postRepo.findById(postId)
                .orElseThrow(() -> new AutomationServiceException(
                    ErrorType.RESOURCE_NOT_FOUND,
                    "Post not found: " + postId,
                    "orch-int"
                ));
            
            // 2. 오케스트레이터 작업 요청 구성
            Map<String, Object> jobRequest = createJobRequest(session, post, options);
            
            // 3. 작업 제출
            String jobId = submitJob(jobRequest);
            
            // 4. 체크포인트 생성
            checkpointService.createCheckpoint(sessionId, postId, jobId, "orchestrator_submitted");
            
            // 5. 작업 상태 모니터링 시작
            monitorJobAsync(sessionId, postId, jobId);
            
            // 6. 감사 로그
            auditLogService.logEvent("orchestrator_job_submitted", Map.of(
                "sessionId", sessionId,
                "postId", postId,
                "jobId", jobId,
                "pipeline", options.getOrDefault("pipeline", "default")
            ));
            
            return CompletableFuture.completedFuture(Map.of(
                "success", true,
                "jobId", jobId,
                "status", "submitted",
                "message", "작업이 오케스트레이터에 제출되었습니다"
            ));
            
        } catch (Exception e) {
            log.error("❌ Failed to submit job to orchestrator", e);
            return CompletableFuture.completedFuture(Map.of(
                "success", false,
                "error", e.getMessage(),
                "message", "오케스트레이터 작업 제출 실패"
            ));
        }
    }
    
    /**
     * 작업 요청 데이터 구성
     */
    private Map<String, Object> createJobRequest(
            WorkflowSessionEntity session, RedditPostEntity post, Map<String, Object> options) {
        
        Map<String, Object> jobRequest = new HashMap<>();
        
        // 기본 작업 정보
        jobRequest.put("job_type", "reddit_video_creation");
        jobRequest.put("session_id", String.valueOf(session.getId()));
        jobRequest.put("post_id", String.valueOf(post.getId()));
        jobRequest.put("created_by", session.getUserId());
        jobRequest.put("priority", options.getOrDefault("priority", "normal"));
        
        // Reddit 포스트 데이터
        Map<String, Object> postData = new HashMap<>();
        postData.put("title", post.getTitle());
        postData.put("content", post.getSelfText());
        postData.put("url", post.getPostUrl());
        postData.put("subreddit", post.getSubreddit());
        postData.put("author", post.getAuthor());
        postData.put("score", post.getScore());
        postData.put("num_comments", post.getNumComments());
        postData.put("created_utc", post.getRedditCreatedUtc());
        
        // 미디어 정보 (있는 경우)
        if (post.getVideoUrl() != null) {
            postData.put("video_url", post.getVideoUrl());
        }
        // Image URLs are not modeled in RedditPostEntity; keep optional key absent
        
        jobRequest.put("post_data", postData);
        
        // 파이프라인 설정
        String pipelineName = (String) options.getOrDefault("pipeline", "reddit_video_ko");
        jobRequest.put("pipeline", pipelineName);
        
        // 프로세싱 옵션
        Map<String, Object> processingOptions = new HashMap<>();
        processingOptions.put("language", "ko");
        processingOptions.put("voice_engine", options.getOrDefault("voice_engine", "melo"));
        processingOptions.put("voice_id", options.getOrDefault("voice_id", "ko_standard_f"));
        processingOptions.put("video_format", options.getOrDefault("video_format", "mp4"));
        processingOptions.put("quality", options.getOrDefault("quality", "high"));
        
        // 자막 설정
        processingOptions.put("subtitle_enabled", options.getOrDefault("subtitle_enabled", true));
        processingOptions.put("subtitle_style", options.getOrDefault("subtitle_style", "ko_default"));
        
        // 오디오 설정
        processingOptions.put("background_music", options.getOrDefault("background_music", true));
        processingOptions.put("ducking_enabled", options.getOrDefault("ducking_enabled", true));
        
        jobRequest.put("processing_options", processingOptions);
        
        // 출력 설정
        Map<String, Object> outputOptions = new HashMap<>();
        outputOptions.put("generate_preview", true);
        outputOptions.put("generate_shorts", options.getOrDefault("generate_shorts", false));
        outputOptions.put("webhook_url", buildWebhookUrl());
        
        jobRequest.put("output_options", outputOptions);
        
        return jobRequest;
    }
    
    /**
     * 오케스트레이터에 작업 제출
     */
    private String submitJob(Map<String, Object> jobRequest) throws Exception {
        String submitUrl = orchestratorBaseUrl + "/api/jobs/submit";
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(jobRequest, headers);
        
        int retryCount = 0;
        Exception lastException = null;
        
        while (retryCount < maxRetries) {
            try {
                log.debug("🔄 Submitting job to orchestrator (attempt {})", retryCount + 1);
                
                ResponseEntity<Map> response = restTemplate.postForEntity(
                    submitUrl, request, Map.class
                );
                
                if (response.getStatusCode() == HttpStatus.OK) {
                    Map<String, Object> responseBody = response.getBody();
                    if (responseBody != null && Boolean.TRUE.equals(responseBody.get("success"))) {
                        String jobId = (String) responseBody.get("job_id");
                        log.info("✅ Job submitted successfully: {}", jobId);
                        return jobId;
                    } else {
                        throw new AutomationServiceException(
                            ErrorType.EXTERNAL_SERVICE_ERROR,
                            "Job submission failed: " + String.valueOf(responseBody),
                            "orch-submit"
                        );
                    }
                } else {
                    throw new AutomationServiceException(
                        ErrorType.EXTERNAL_SERVICE_ERROR,
                        "HTTP error: " + response.getStatusCode(),
                        "orch-submit"
                    );
                }
                
            } catch (ResourceAccessException e) {
                lastException = e;
                retryCount++;
                log.warn("⚠️ Connection failed (attempt {}): {}", retryCount, e.getMessage());
                
                if (retryCount < maxRetries) {
                    try {
                        Thread.sleep(1000 * retryCount); // 지수적 백오프
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new AutomationServiceException(
                            ErrorType.EXTERNAL_SERVICE_ERROR,
                            "Interrupted during retry",
                            "orch-submit",
                            ie
                        );
                    }
                }
            }
        }
        throw new AutomationServiceException(
            ErrorType.EXTERNAL_SERVICE_ERROR,
            "Failed to submit job after " + maxRetries + " attempts",
            "orch-submit",
            lastException
        );
    }
    
    /**
     * 작업 상태 비동기 모니터링
     */
    @Async
    public void monitorJobAsync(Long sessionId, Long postId, String jobId) {
        try {
            log.info("👁️ Starting job monitoring: {}", jobId);
            
            String statusUrl = orchestratorBaseUrl + "/api/jobs/" + jobId + "/status";
            boolean completed = false;
            int pollCount = 0;
            int maxPolls = 120; // 10분 (5초 간격)
            
            while (!completed && pollCount < maxPolls) {
                try {
                    Thread.sleep(5000); // 5초 대기
                    pollCount++;
                    
                    ResponseEntity<Map> response = restTemplate.getForEntity(statusUrl, Map.class);
                    
                    if (response.getStatusCode() == HttpStatus.OK) {
                        Map<String, Object> jobStatus = response.getBody();
                        
                        if (jobStatus != null) {
                            String status = (String) jobStatus.get("status");
                            Double progress = (Double) jobStatus.get("progress");
                            
                            log.debug("📊 Job {} status: {} ({}%)", jobId, status, 
                                progress != null ? Math.round(progress * 100) : "?");
                            
                            // 체크포인트 업데이트
                            updateJobProgress(sessionId, postId, jobId, status, progress, jobStatus);
                            
                            // 완료 상태 확인
                            if ("completed".equals(status) || "exported".equals(status)) {
                                handleJobCompletion(sessionId, postId, jobId, jobStatus);
                                completed = true;
                            } else if ("failed".equals(status) || "error".equals(status)) {
                                handleJobFailure(sessionId, postId, jobId, jobStatus);
                                completed = true;
                            }
                        }
                    }
                    
                } catch (Exception e) {
                    log.warn("⚠️ Error polling job status: {}", e.getMessage());
                }
            }
            
            if (!completed) {
                log.warn("⏰ Job monitoring timeout for job: {}", jobId);
                handleJobTimeout(sessionId, postId, jobId);
            }
            
        } catch (Exception e) {
            log.error("❌ Job monitoring failed for job: {}", jobId, e);
        }
    }
    
    /**
     * 작업 진행 상황 업데이트
     */
    private void updateJobProgress(Long sessionId, Long postId, String jobId, 
                                 String status, Double progress, Map<String, Object> details) {
        try {
            Map<String, Object> progressData = new HashMap<>();
            progressData.put("status", status);
            progressData.put("progress", progress);
            progressData.put("updated_at", Instant.now().toString());
            
            if (details.containsKey("current_stage")) {
                progressData.put("current_stage", details.get("current_stage"));
            }
            
            if (details.containsKey("metrics")) {
                progressData.put("metrics", details.get("metrics"));
            }
            
            checkpointService.updateCheckpoint(sessionId, postId, jobId, "orchestrator_progress", progressData);
            
        } catch (Exception e) {
            log.error("Failed to update job progress", e);
        }
    }
    
    /**
     * 작업 완료 처리
     */
    private void handleJobCompletion(Long sessionId, Long postId, String jobId, Map<String, Object> jobResult) {
        try {
            log.info("🎉 Job completed: {}", jobId);
            
            // 결과 파일 정보 추출
            Map<String, Object> outputs = (Map<String, Object>) jobResult.get("outputs");
            
            if (outputs != null) {
                // 완성된 비디오 파일들 처리
                String finalVideo = (String) outputs.get("final_mp4");
                String previewVideo = (String) outputs.get("preview_mp4");
                String subtitlesSrt = (String) outputs.get("subtitles_srt");
                String subtitlesAss = (String) outputs.get("subtitles_ass");
                
                // 파일들을 적절한 위치로 이동 및 DB 업데이트
                processCompletedFiles(sessionId, postId, jobId, outputs);
                
                // 체크포인트 업데이트
                checkpointService.createCheckpoint(sessionId, postId, jobId, "orchestrator_completed");
                
                // 감사 로그
                auditLogService.logEvent("orchestrator_job_completed", Map.of(
                    "sessionId", sessionId,
                    "postId", postId,
                    "jobId", jobId,
                    "outputs", outputs.keySet()
                ));
                
                log.info("✅ Job completion processed successfully: {}", jobId);
            }
            
        } catch (Exception e) {
            log.error("❌ Failed to handle job completion: {}", jobId, e);
        }
    }
    
    /**
     * 작업 실패 처리
     */
    private void handleJobFailure(Long sessionId, Long postId, String jobId, Map<String, Object> jobResult) {
        try {
            log.warn("💥 Job failed: {}", jobId);
            
            String errorMessage = (String) jobResult.getOrDefault("error", "Unknown error");
            Map<String, Object> errorDetails = (Map<String, Object>) jobResult.get("error_details");
            
            // 체크포인트 업데이트
            Map<String, Object> failureData = new HashMap<>();
            failureData.put("error", errorMessage);
            failureData.put("error_details", errorDetails);
            failureData.put("failed_at", Instant.now().toString());
            
            checkpointService.createCheckpoint(sessionId, postId, jobId, "orchestrator_failed", failureData);
            
            // 감사 로그
            auditLogService.logEvent("orchestrator_job_failed", Map.of(
                "sessionId", sessionId,
                "postId", postId,
                "jobId", jobId,
                "error", errorMessage
            ));
            
            // 재시도 로직 (옵션)
            if (shouldRetryJob(errorDetails)) {
                log.info("🔄 Scheduling job retry: {}", jobId);
                // 재시도 로직 구현 (추후 개발)
            }
            
        } catch (Exception e) {
            log.error("❌ Failed to handle job failure: {}", jobId, e);
        }
    }
    
    /**
     * 작업 타임아웃 처리
     */
    private void handleJobTimeout(Long sessionId, Long postId, String jobId) {
        try {
            log.warn("⏰ Job monitoring timeout: {}", jobId);
            
            Map<String, Object> timeoutData = new HashMap<>();
            timeoutData.put("error", "Job monitoring timeout");
            timeoutData.put("timeout_at", Instant.now().toString());
            
            checkpointService.createCheckpoint(sessionId, postId, jobId, "orchestrator_timeout", timeoutData);
            
            auditLogService.logEvent("orchestrator_job_timeout", Map.of(
                "sessionId", sessionId,
                "postId", postId,
                "jobId", jobId
            ));
            
        } catch (Exception e) {
            log.error("❌ Failed to handle job timeout: {}", jobId, e);
        }
    }
    
    /**
     * 완성된 파일들 처리
     */
    private void processCompletedFiles(Long sessionId, Long postId, String jobId, Map<String, Object> outputs) {
        try {
            // 대상 디렉토리 준비
            String targetDir = "outputs/session_" + sessionId + "/post_" + postId;
            Path targetPath = fileManagementService.ensureDirectoryExists(Paths.get(targetDir));
            
            // 각 출력 파일 처리
            for (Map.Entry<String, Object> entry : outputs.entrySet()) {
                String outputType = entry.getKey();
                String sourcePath = (String) entry.getValue();
                
                if (sourcePath != null && !sourcePath.isEmpty()) {
                    try {
                        Path sourceFile = Paths.get(sourcePath);
                        if (sourceFile.toFile().exists()) {
                            String fileName = jobId + "_" + outputType + getFileExtension(sourcePath);
                            Path targetFile = targetPath.resolve(fileName);
                            
                            // 파일 복사
                            fileManagementService.moveFile(sourceFile, targetFile);
                            
                            log.info("📁 File processed: {} -> {}", sourcePath, targetFile);
                            
                            // DB에 파일 정보 업데이트 (필요시)
                            // updatePostFileInfo(postId, outputType, targetFile.toString());
                        }
                    } catch (Exception e) {
                        log.error("Failed to process output file {}: {}", outputType, e.getMessage());
                    }
                }
            }
            
        } catch (Exception e) {
            log.error("Failed to process completed files", e);
        }
    }
    
    /**
     * 웹훅 URL 생성
     */
    private String buildWebhookUrl() {
        String baseUrl = System.getenv().getOrDefault("APP_BASE_URL", "http://localhost:8080");
        return baseUrl + "/api/automation/orchestrator/webhook";
    }
    
    /**
     * 재시도 가능한 오류인지 확인
     */
    private boolean shouldRetryJob(Map<String, Object> errorDetails) {
        if (errorDetails == null) return false;
        
        String errorType = (String) errorDetails.get("type");
        return "temporary_failure".equals(errorType) || 
               "network_error".equals(errorType) ||
               "service_unavailable".equals(errorType);
    }
    
    /**
     * 파일 확장자 추출
     */
    private String getFileExtension(String filePath) {
        if (filePath == null || filePath.isEmpty()) return "";
        
        int lastDot = filePath.lastIndexOf('.');
        return lastDot > 0 ? filePath.substring(lastDot) : "";
    }
    
    /**
     * 오케스트레이터 상태 확인
     */
    public Map<String, Object> checkOrchestratorHealth() {
        try {
            String healthUrl = orchestratorBaseUrl + "/api/health";
            
            ResponseEntity<Map> response = restTemplate.getForEntity(healthUrl, Map.class);
            
            if (response.getStatusCode() == HttpStatus.OK) {
                Map<String, Object> healthData = response.getBody();
                
                return Map.of(
                    "orchestrator_available", true,
                    "status", "healthy",
                    "details", healthData != null ? healthData : Map.of()
                );
            } else {
                return Map.of(
                    "orchestrator_available", false,
                    "status", "unhealthy",
                    "http_status", response.getStatusCode().value()
                );
            }
            
        } catch (Exception e) {
            log.warn("Orchestrator health check failed", e);
            return Map.of(
                "orchestrator_available", false,
                "status", "unavailable",
                "error", e.getMessage()
            );
        }
    }
    
    /**
     * 작업 목록 조회
     */
    public List<Map<String, Object>> getJobs(String status, int limit) {
        try {
            String jobsUrl = orchestratorBaseUrl + "/api/jobs?limit=" + limit;
            if (status != null && !status.isEmpty()) {
                jobsUrl += "&status=" + status;
            }
            
            ResponseEntity<Map> response = restTemplate.getForEntity(jobsUrl, Map.class);
            
            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                List<Map<String, Object>> jobs = (List<Map<String, Object>>) response.getBody().get("jobs");
                return jobs != null ? jobs : new ArrayList<>();
            }
            
            return new ArrayList<>();
            
        } catch (Exception e) {
            log.error("Failed to fetch jobs from orchestrator", e);
            return new ArrayList<>();
        }
    }

    /**
     * 오케스트레이터에 취소 요청 전달 (최소 변경, 부작용 없음)
     */
    public boolean cancelJob(String jobId) {
        try {
            String cancelUrl = orchestratorBaseUrl + "/api/jobs/" + jobId + "/cancel";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> req = new HttpEntity<>(Map.of(), headers);

            ResponseEntity<Map> response = restTemplate.postForEntity(cancelUrl, req, Map.class);
            if (response.getStatusCode() == HttpStatus.OK) {
                Map body = response.getBody();
                if (body != null) {
                    Object success = body.get("success");
                    if (success instanceof Boolean && (Boolean) success) return true;
                    Object status = body.get("status");
                    if ("cancelled".equals(String.valueOf(status))) return true;
                }
            }
            return false;
        } catch (Exception e) {
            log.warn("Cancel request failed for job {}: {}", jobId, e.toString());
            return false;
        }
    }
}
