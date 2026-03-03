package com.project.modules.automation.app.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.automation.adapter.persistence.VideoJobEventJpaRepository;
import com.project.modules.automation.adapter.persistence.VideoJobEventEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Async;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 비디오 작업 체크포인트 관리 서비스
 * - 체크포인트 시스템으로 작업 상태 추적
 * - 재시도 메커니즘 
 * - 데드레터 큐 관리
 * - 아티팩트 해시 검증
 */
@Service
public class VideoJobCheckpointService {
    
    private static final Logger logger = LoggerFactory.getLogger(VideoJobCheckpointService.class);
    
    // 작업 단계 정의
    public static final String STAGE_TTS_READY = "TTS_READY";
    public static final String STAGE_TTS_DONE = "TTS_DONE";
    public static final String STAGE_AUDIO_POST_DONE = "AUDIO_POST_DONE";
    public static final String STAGE_TIMELINE_BUILT = "TIMELINE_BUILT";
    public static final String STAGE_RENDERING = "RENDERING";
    public static final String STAGE_QC_PASS = "QC_PASS";
    public static final String STAGE_QC_FAIL = "QC_FAIL";
    public static final String STAGE_DONE = "DONE";
    
    // 에러 단계
    public static final String STAGE_TTS_ERR = "TTS_ERR";
    public static final String STAGE_AUDIO_ERR = "AUDIO_ERR";
    public static final String STAGE_TIMELINE_ERR = "TIMELINE_ERR";
    public static final String STAGE_RENDER_ERR = "RENDER_ERR";
    public static final String STAGE_QC_ERR = "QC_ERR";
    
    // 재시도 설정
    private static final int MAX_RETRY_COUNT = 3;
    private static final long RETRY_DELAY_MS = 5000; // 5초
    
    private final VideoJobEventJpaRepository eventRepo;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    // 진행 중인 작업 추적
    private final Map<Long, JobCheckpointState> activeJobs = new ConcurrentHashMap<>();
    
    public VideoJobCheckpointService(VideoJobEventJpaRepository eventRepo) {
        this.eventRepo = eventRepo;
    }
    
    /**
     * 작업 체크포인트 상태 클래스
     */
    public static class JobCheckpointState {
        private Long sessionId;
        private String currentStage;
        private int retryCount = 0;
        private Instant lastCheckpoint = Instant.now();
        private Map<String, String> artifacts = new HashMap<>(); // 파일명 -> 해시
        private Map<String, Object> metadata = new HashMap<>();
        private boolean failed = false;
        private String failureReason;
        
        public JobCheckpointState(Long sessionId) {
            this.sessionId = sessionId;
        }
        
        // Getters and setters
        public Long getSessionId() { return sessionId; }
        public void setSessionId(Long sessionId) { this.sessionId = sessionId; }
        
        public String getCurrentStage() { return currentStage; }
        public void setCurrentStage(String currentStage) { this.currentStage = currentStage; }
        
        public int getRetryCount() { return retryCount; }
        public void setRetryCount(int retryCount) { this.retryCount = retryCount; }
        
        public Instant getLastCheckpoint() { return lastCheckpoint; }
        public void setLastCheckpoint(Instant lastCheckpoint) { this.lastCheckpoint = lastCheckpoint; }
        
        public Map<String, String> getArtifacts() { return artifacts; }
        public void setArtifacts(Map<String, String> artifacts) { this.artifacts = artifacts; }
        
        public Map<String, Object> getMetadata() { return metadata; }
        public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }
        
        public boolean isFailed() { return failed; }
        public void setFailed(boolean failed) { this.failed = failed; }
        
        public String getFailureReason() { return failureReason; }
        public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
        
        public void incrementRetry() {
            this.retryCount++;
        }
        
        public boolean canRetry() {
            return retryCount < MAX_RETRY_COUNT;
        }
    }
    
    /**
     * 작업 시작 - 체크포인트 초기화
     */
    public JobCheckpointState startJob(Long sessionId) {
        JobCheckpointState state = new JobCheckpointState(sessionId);
        activeJobs.put(sessionId, state);
        
        createCheckpointEvent(sessionId, "JOB_START", "INFO", 0, "작업 시작");
        logger.info("작업 시작 - 세션 ID: {}", sessionId);
        
        return state;
    }

    // --- Backward-compat adapter methods (used by web/controller/services) ---
    // Minimal implementations that persist checkpoint events via existing helpers.

    /**
     * Adapter: Return checkpoint timeline for a session/post.
     * Note: Current persistence is keyed by sessionId only; postId is ignored.
     */
    public List<Map<String, Object>> getCheckpoints(Long sessionId, Long postId) {
        List<VideoJobEventEntity> events = eventRepo.findBySessionIdOrderByTimestampAsc(sessionId);
        List<Map<String, Object>> result = new ArrayList<>(events.size());
        for (VideoJobEventEntity e : events) {
            Map<String, Object> m = new HashMap<>();
            m.put("stage", e.getStage());
            m.put("status", e.getStatus());
            m.put("progress", e.getProgress());
            m.put("message", e.getProgressMessage());
            m.put("createdAt", e.getTimestamp());
            result.add(m);
        }
        return result;
    }

    /**
     * Adapter: Create checkpoint without extra data.
     */
    public void createCheckpoint(Long sessionId, Long postId, String jobId, String stage) {
        createCheckpoint(sessionId, postId, jobId, stage, Collections.emptyMap());
    }

    /**
     * Adapter: Create/update checkpoint with metadata payload.
     */
    public void createCheckpoint(Long sessionId, Long postId, String jobId, String stage, Map<String, Object> data) {
        try {
            String message = data != null && data.containsKey("message")
                ? String.valueOf(data.get("message"))
                : stage;
            int progress = calculateProgress(stage);
            createCheckpointEvent(sessionId, stage, "INFO", progress, message);
        } catch (Exception ex) {
            logger.warn("Failed to create checkpoint: session={}, stage={}", sessionId, stage, ex);
        }
    }

    /**
     * Adapter: Update checkpoint (implemented as an event append).
     */
    public void updateCheckpoint(Long sessionId, Long postId, String jobId, String stage, Map<String, Object> data) {
        createCheckpoint(sessionId, postId, jobId, stage, data);
    }
    
    /**
     * 체크포인트 저장 - 성공한 단계 기록
     */
    public void saveCheckpoint(Long sessionId, String stage, Map<String, String> artifacts) {
        JobCheckpointState state = activeJobs.get(sessionId);
        if (state == null) {
            logger.warn("활성 작업을 찾을 수 없음 - 세션 ID: {}", sessionId);
            return;
        }
        
        state.setCurrentStage(stage);
        state.setLastCheckpoint(Instant.now());
        state.setRetryCount(0); // 성공 시 재시도 카운트 리셋
        
        // 아티팩트 해시 저장
        if (artifacts != null) {
            state.getArtifacts().putAll(artifacts);
        }
        
        // 체크포인트 파일 저장
        saveCheckpointToFile(sessionId, state);
        
        createCheckpointEvent(sessionId, stage, "OK", calculateProgress(stage), 
            String.format("%s 단계 완료", stage));
        
        logger.info("체크포인트 저장 - 세션 ID: {}, 단계: {}", sessionId, stage);
    }
    
    /**
     * 에러 처리 및 재시도 로직
     */
    @Async
    public CompletableFuture<Boolean> handleStageError(Long sessionId, String stage, String errorMessage, Exception exception) {
        JobCheckpointState state = activeJobs.get(sessionId);
        if (state == null) {
            logger.error("활성 작업을 찾을 수 없음 - 세션 ID: {}", sessionId);
            return CompletableFuture.completedFuture(false);
        }
        
        state.incrementRetry();
        
        String errorStage = stage + "_ERR";
        createErrorEvent(sessionId, errorStage, "RETRY_" + state.getRetryCount(), 
            errorMessage, exception);
        
        logger.error("단계 실패 - 세션 ID: {}, 단계: {}, 재시도 횟수: {}, 에러: {}", 
            sessionId, stage, state.getRetryCount(), errorMessage, exception);
        
        if (state.canRetry()) {
            // 재시도 가능한 경우
            logger.info("재시도 예약 - 세션 ID: {}, {}ms 후", sessionId, RETRY_DELAY_MS);
            
            return CompletableFuture
                .runAsync(() -> {
                    try {
                        Thread.sleep(RETRY_DELAY_MS);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                })
                .thenApply(v -> {
                    createCheckpointEvent(sessionId, stage + "_RETRY", "INFO", 
                        calculateProgress(stage), 
                        String.format("%s 재시도 %d/%d", stage, state.getRetryCount(), MAX_RETRY_COUNT));
                    return true;
                });
        } else {
            // 데드레터로 이동
            moveToDeadLetter(sessionId, stage, errorMessage, exception);
            return CompletableFuture.completedFuture(false);
        }
    }
    
    /**
     * 데드레터 큐로 작업 이동
     */
    private void moveToDeadLetter(Long sessionId, String stage, String errorMessage, Exception exception) {
        JobCheckpointState state = activeJobs.get(sessionId);
        if (state != null) {
            state.setFailed(true);
            state.setFailureReason(errorMessage);
        }
        
        // 데드레터 파일 생성
        saveDeadLetterRecord(sessionId, stage, errorMessage, exception, state);
        
        createErrorEvent(sessionId, "DEAD_LETTER", "FINAL_FAILURE", errorMessage, exception);
        
        logger.error("데드레터 큐 이동 - 세션 ID: {}, 단계: {}, 최대 재시도 횟수 초과", sessionId, stage);
    }
    
    /**
     * 아티팩트 해시 검증
     */
    public boolean validateArtifacts(Long sessionId, Map<String, Path> expectedArtifacts) {
        JobCheckpointState state = activeJobs.get(sessionId);
        if (state == null) {
            return false;
        }
        
        for (Map.Entry<String, Path> entry : expectedArtifacts.entrySet()) {
            String filename = entry.getKey();
            Path filePath = entry.getValue();
            
            if (!Files.exists(filePath)) {
                logger.error("아티팩트 파일 없음 - {}: {}", filename, filePath);
                return false;
            }
            
            try {
                String currentHash = calculateFileHash(filePath);
                String expectedHash = state.getArtifacts().get(filename);
                
                if (expectedHash != null && !currentHash.equals(expectedHash)) {
                    logger.error("아티팩트 해시 불일치 - {}: 기대값={}, 실제값={}", 
                        filename, expectedHash, currentHash);
                    return false;
                }
                
                // 해시 업데이트
                state.getArtifacts().put(filename, currentHash);
                
            } catch (Exception e) {
                logger.error("아티팩트 해시 계산 실패 - {}: {}", filename, e.getMessage());
                return false;
            }
        }
        
        return true;
    }
    
    /**
     * 재현 토큰 생성 (100% 재현 가능한 작업 정보)
     */
    public String generateReproToken(Long sessionId) {
        JobCheckpointState state = activeJobs.get(sessionId);
        if (state == null) {
            return null;
        }
        
        Map<String, Object> reproData = new HashMap<>();
        reproData.put("sessionId", sessionId);
        reproData.put("currentStage", state.getCurrentStage());
        reproData.put("artifacts", state.getArtifacts());
        reproData.put("metadata", state.getMetadata());
        reproData.put("timestamp", Instant.now().toString());
        
        // 작업 이벤트 히스토리
        List<VideoJobEventEntity> events = eventRepo.findBySessionIdOrderByTimestampAsc(sessionId);
        reproData.put("eventHistory", events);
        
        try {
            String reproJson = objectMapper.writeValueAsString(reproData);
            String reproHash = calculateStringHash(reproJson);
            
            // 재현 파일 저장
            Path reproPath = Paths.get("tmp", "repro", sessionId + "_repro.json");
            Files.createDirectories(reproPath.getParent());
            Files.write(reproPath, reproJson.getBytes("UTF-8"));
            
            logger.info("재현 토큰 생성 완료 - 세션 ID: {}, 해시: {}", sessionId, reproHash);
            return reproHash;
            
        } catch (Exception e) {
            logger.error("재현 토큰 생성 실패 - 세션 ID: {}", sessionId, e);
            return null;
        }
    }
    
    /**
     * 작업 완료 처리
     */
    public void completeJob(Long sessionId) {
        JobCheckpointState state = activeJobs.get(sessionId);
        if (state != null) {
            state.setCurrentStage(STAGE_DONE);
            saveCheckpoint(sessionId, STAGE_DONE, null);
            
            // 재현 토큰 생성
            generateReproToken(sessionId);
            
            activeJobs.remove(sessionId);
            logger.info("작업 완료 - 세션 ID: {}", sessionId);
        }
    }
    
    /**
     * 진행률 계산
     */
    private int calculateProgress(String stage) {
        return switch (stage) {
            case STAGE_TTS_READY -> 10;
            case STAGE_TTS_DONE -> 30;
            case STAGE_AUDIO_POST_DONE -> 50;
            case STAGE_TIMELINE_BUILT -> 70;
            case STAGE_RENDERING -> 85;
            case STAGE_QC_PASS -> 95;
            case STAGE_DONE -> 100;
            default -> 0;
        };
    }
    
    /**
     * 체크포인트 파일 저장
     */
    private void saveCheckpointToFile(Long sessionId, JobCheckpointState state) {
        try {
            Path checkpointPath = Paths.get("tmp", "checkpoints", sessionId + "_checkpoint.json");
            Files.createDirectories(checkpointPath.getParent());
            
            String stateJson = objectMapper.writeValueAsString(state);
            Files.write(checkpointPath, stateJson.getBytes("UTF-8"));
            
        } catch (Exception e) {
            logger.error("체크포인트 파일 저장 실패 - 세션 ID: {}", sessionId, e);
        }
    }
    
    /**
     * 데드레터 레코드 저장
     */
    private void saveDeadLetterRecord(Long sessionId, String stage, String errorMessage, 
                                    Exception exception, JobCheckpointState state) {
        try {
            Path deadLetterPath = Paths.get("tmp", "dead_letter", sessionId + "_dead.json");
            Files.createDirectories(deadLetterPath.getParent());
            
            Map<String, Object> deadLetterData = new HashMap<>();
            deadLetterData.put("sessionId", sessionId);
            deadLetterData.put("stage", stage);
            deadLetterData.put("errorMessage", errorMessage);
            deadLetterData.put("timestamp", Instant.now().toString());
            
            if (exception != null) {
                deadLetterData.put("exceptionClass", exception.getClass().getSimpleName());
                deadLetterData.put("exceptionMessage", exception.getMessage());
            }
            
            if (state != null) {
                deadLetterData.put("retryCount", state.getRetryCount());
                deadLetterData.put("artifacts", state.getArtifacts());
                deadLetterData.put("metadata", state.getMetadata());
            }
            
            String deadLetterJson = objectMapper.writeValueAsString(deadLetterData);
            Files.write(deadLetterPath, deadLetterJson.getBytes("UTF-8"));
            
        } catch (Exception e) {
            logger.error("데드레터 레코드 저장 실패 - 세션 ID: {}", sessionId, e);
        }
    }
    
    /**
     * 파일 해시 계산
     */
    private String calculateFileHash(Path filePath) throws IOException, NoSuchAlgorithmException {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] fileBytes = Files.readAllBytes(filePath);
        byte[] hashBytes = md.digest(fileBytes);
        
        StringBuilder sb = new StringBuilder();
        for (byte b : hashBytes) {
            sb.append(String.format("%02x", b));
        }
        
        return sb.toString();
    }
    
    /**
     * 문자열 해시 계산
     */
    private String calculateStringHash(String input) throws NoSuchAlgorithmException {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] hashBytes = md.digest(input.getBytes());
        
        StringBuilder sb = new StringBuilder();
        for (byte b : hashBytes) {
            sb.append(String.format("%02x", b));
        }
        
        return sb.toString();
    }
    
    // 이벤트 생성 헬퍼 메서드들
    private void createCheckpointEvent(Long sessionId, String stage, String status, int progress, String message) {
        VideoJobEventEntity event = VideoJobEventEntity.createProgressEvent(sessionId, stage, progress, message);
        event.setStatus(status);
        eventRepo.save(event);
    }
    
    private void createErrorEvent(Long sessionId, String stage, String errorCode, String errorMessage, Exception exception) {
        VideoJobEventEntity event = VideoJobEventEntity.createErrorEvent(sessionId, stage, errorCode, errorMessage);
        
        if (exception != null) {
            event.setStackTrace(getStackTrace(exception));
        }
        
        eventRepo.save(event);
    }
    
    private String getStackTrace(Exception exception) {
        java.io.StringWriter sw = new java.io.StringWriter();
        java.io.PrintWriter pw = new java.io.PrintWriter(sw);
        exception.printStackTrace(pw);
        return sw.toString();
    }
    
    /**
     * 활성 작업 상태 조회
     */
    public JobCheckpointState getJobState(Long sessionId) {
        return activeJobs.get(sessionId);
    }
    
    /**
     * 모든 활성 작업 조회
     */
    public Map<Long, JobCheckpointState> getAllActiveJobs() {
        return new HashMap<>(activeJobs);
    }
    
    /**
     * 실패한 작업 정리 (정기적으로 실행)
     */
    public void cleanupFailedJobs() {
        Instant cutoff = Instant.now().minusSeconds(3600); // 1시간 이전
        
        activeJobs.entrySet().removeIf(entry -> {
            JobCheckpointState state = entry.getValue();
            return state.isFailed() || state.getLastCheckpoint().isBefore(cutoff);
        });
        
        logger.info("실패한 작업 정리 완료");
    }
}
