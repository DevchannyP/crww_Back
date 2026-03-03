package com.project.modules.automation.adapter.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.automation.adapter.persistence.VideoJobEventJpaRepository;
import com.project.modules.automation.adapter.persistence.VideoJobEventEntity;
import com.project.modules.automation.app.services.VideoJobCheckpointService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 비디오 작업 진행률 SSE 스트리밍 컨트롤러
 */
@RestController
@RequestMapping("/api/automation/progress")
@CrossOrigin(origins = "*")
public class VideoProgressController {
    
    private static final Logger logger = LoggerFactory.getLogger(VideoProgressController.class);
    
    private final VideoJobEventJpaRepository eventRepo;
    private final VideoJobCheckpointService checkpointService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    // SSE 연결 관리
    private final Map<String, SseEmitter> activeConnections = new ConcurrentHashMap<>();
    private final Map<Long, Set<String>> sessionSubscribers = new ConcurrentHashMap<>();
    
    // 스케줄러
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
    
    public VideoProgressController(VideoJobEventJpaRepository eventRepo, 
                                 VideoJobCheckpointService checkpointService) {
        this.eventRepo = eventRepo;
        this.checkpointService = checkpointService;
        
        // 주기적으로 진행률 브로드캐스트
        scheduler.scheduleAtFixedRate(this::broadcastProgress, 1, 1, TimeUnit.SECONDS);
        
        // 연결 정리
        scheduler.scheduleAtFixedRate(this::cleanupConnections, 30, 30, TimeUnit.SECONDS);
    }
    
    /**
     * SSE 스트림 시작 - 특정 세션 구독
     */
    @GetMapping(value = "/stream/{sessionId}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamProgress(@PathVariable Long sessionId, 
                                   @RequestParam(defaultValue = "anonymous") String clientId) {
        
        SseEmitter emitter = new SseEmitter(600000L); // 10분 타임아웃
        String connectionId = clientId + "_" + sessionId + "_" + System.currentTimeMillis();
        
        logger.info("SSE 연결 시작 - 세션: {}, 클라이언트: {}, 연결ID: {}", sessionId, clientId, connectionId);
        
        // 연결 등록
        activeConnections.put(connectionId, emitter);
        sessionSubscribers.computeIfAbsent(sessionId, k -> ConcurrentHashMap.newKeySet()).add(connectionId);
        
        // 연결 정리 핸들러
        emitter.onCompletion(() -> {
            logger.info("SSE 연결 완료 - 연결ID: {}", connectionId);
            cleanupConnection(connectionId, sessionId);
        });
        
        emitter.onTimeout(() -> {
            logger.info("SSE 연결 타임아웃 - 연결ID: {}", connectionId);
            cleanupConnection(connectionId, sessionId);
        });
        
        emitter.onError(throwable -> {
            logger.error("SSE 연결 에러 - 연결ID: {}", connectionId, throwable);
            cleanupConnection(connectionId, sessionId);
        });
        
        // 초기 상태 전송
        try {
            Map<String, Object> initialStatus = getCurrentStatus(sessionId);
            sendEvent(emitter, "initial", initialStatus);
        } catch (Exception e) {
            logger.error("초기 상태 전송 실패 - 세션: {}", sessionId, e);
        }
        
        return emitter;
    }
    
    /**
     * 전체 활성 작업들의 SSE 스트림
     */
    @GetMapping(value = "/stream/all", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamAllProgress(@RequestParam(defaultValue = "anonymous") String clientId) {
        
        SseEmitter emitter = new SseEmitter(600000L); // 10분 타임아웃
        String connectionId = "all_" + clientId + "_" + System.currentTimeMillis();
        
        logger.info("전체 진행률 SSE 연결 시작 - 클라이언트: {}, 연결ID: {}", clientId, connectionId);
        
        activeConnections.put(connectionId, emitter);
        
        // 연결 정리 핸들러
        emitter.onCompletion(() -> cleanupConnection(connectionId, null));
        emitter.onTimeout(() -> cleanupConnection(connectionId, null));
        emitter.onError(throwable -> cleanupConnection(connectionId, null));
        
        // 초기 전체 상태 전송
        try {
            Map<String, Object> allStatus = getAllActiveJobsStatus();
            sendEvent(emitter, "all_initial", allStatus);
        } catch (Exception e) {
            logger.error("전체 초기 상태 전송 실패", e);
        }
        
        return emitter;
    }
    
    /**
     * REST API - 현재 진행률 조회
     */
    @GetMapping("/{sessionId}/status")
    public ResponseEntity<Map<String, Object>> getProgressStatus(@PathVariable Long sessionId) {
        try {
            Map<String, Object> status = getCurrentStatus(sessionId);
            return ResponseEntity.ok(status);
        } catch (Exception e) {
            logger.error("진행률 조회 실패 - 세션: {}", sessionId, e);
            Map<String, Object> errorResponse = Map.of(
                "error", "진행률 조회 실패",
                "message", e.getMessage()
            );
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }
    
    /**
     * REST API - 모든 활성 작업 상태 조회
     */
    @GetMapping("/status/all")
    public ResponseEntity<Map<String, Object>> getAllProgressStatus() {
        try {
            Map<String, Object> allStatus = getAllActiveJobsStatus();
            return ResponseEntity.ok(allStatus);
        } catch (Exception e) {
            logger.error("전체 진행률 조회 실패", e);
            Map<String, Object> errorResponse = Map.of(
                "error", "전체 진행률 조회 실패",
                "message", e.getMessage()
            );
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }
    
    /**
     * 세션별 이벤트 히스토리 조회
     */
    @GetMapping("/{sessionId}/events")
    public ResponseEntity<List<Map<String, Object>>> getEventHistory(@PathVariable Long sessionId,
                                                                   @RequestParam(defaultValue = "50") int limit) {
        try {
            List<VideoJobEventEntity> events = eventRepo.findBySessionIdOrderByTimestampAsc(sessionId);
            
            List<Map<String, Object>> eventData = events.stream()
                .limit(limit)
                .map(this::mapEventToResponse)
                .toList();
            
            return ResponseEntity.ok(eventData);
        } catch (Exception e) {
            logger.error("이벤트 히스토리 조회 실패 - 세션: {}", sessionId, e);
            return ResponseEntity.internalServerError().body(List.of());
        }
    }
    
    /**
     * 현재 세션 상태 조회
     */
    private Map<String, Object> getCurrentStatus(Long sessionId) {
        Map<String, Object> status = new HashMap<>();
        
        // 체크포인트 상태
        VideoJobCheckpointService.JobCheckpointState checkpointState = checkpointService.getJobState(sessionId);
        if (checkpointState != null) {
            status.put("sessionId", sessionId);
            status.put("currentStage", checkpointState.getCurrentStage());
            status.put("retryCount", checkpointState.getRetryCount());
            status.put("failed", checkpointState.isFailed());
            status.put("failureReason", checkpointState.getFailureReason());
            status.put("lastCheckpoint", checkpointState.getLastCheckpoint().toString());
            status.put("artifacts", checkpointState.getArtifacts());
            status.put("metadata", checkpointState.getMetadata());
        } else {
            status.put("sessionId", sessionId);
            status.put("currentStage", "NOT_FOUND");
            status.put("failed", false);
        }
        
        // 최신 진행률 이벤트
        VideoJobEventEntity latestProgress = eventRepo.findLatestProgressBySessionId(sessionId);
        if (latestProgress != null) {
            status.put("progress", latestProgress.getProgress());
            status.put("progressMessage", latestProgress.getProgressMessage());
            status.put("lastUpdate", latestProgress.getTimestamp().toString());
        } else {
            status.put("progress", 0);
            status.put("progressMessage", "상태 정보 없음");
        }
        
        // 에러 카운트
        long errorCount = eventRepo.countErrorsBySessionId(sessionId);
        status.put("errorCount", errorCount);
        
        // 최근 에러
        List<VideoJobEventEntity> recentErrors = eventRepo.findErrorsBySessionId(sessionId);
        if (!recentErrors.isEmpty()) {
            List<Map<String, Object>> errors = recentErrors.stream()
                .limit(3)
                .map(event -> {
                    Map<String, Object> errorMap = new HashMap<>();
                    errorMap.put("stage", event.getStage());
                    errorMap.put("errorCode", event.getErrorCode() != null ? event.getErrorCode() : "");
                    errorMap.put("errorMessage", event.getErrorMessage() != null ? event.getErrorMessage() : "");
                    errorMap.put("timestamp", event.getTimestamp().toString());
                    return errorMap;
                })
                .toList();
            status.put("recentErrors", errors);
        }
        
        status.put("timestamp", Instant.now().toString());
        return status;
    }
    
    /**
     * 모든 활성 작업 상태 조회
     */
    private Map<String, Object> getAllActiveJobsStatus() {
        Map<String, Object> allStatus = new HashMap<>();
        
        Map<Long, VideoJobCheckpointService.JobCheckpointState> activeJobs = checkpointService.getAllActiveJobs();
        
        List<Map<String, Object>> jobStatuses = activeJobs.entrySet().stream()
            .map(entry -> {
                Long sessionId = entry.getKey();
                VideoJobCheckpointService.JobCheckpointState state = entry.getValue();
                
                Map<String, Object> jobStatus = new HashMap<>();
                jobStatus.put("sessionId", sessionId);
                jobStatus.put("currentStage", state.getCurrentStage());
                jobStatus.put("retryCount", state.getRetryCount());
                jobStatus.put("failed", state.isFailed());
                jobStatus.put("lastCheckpoint", state.getLastCheckpoint().toString());
                
                // 최신 진행률
                VideoJobEventEntity latestProgress = eventRepo.findLatestProgressBySessionId(sessionId);
                if (latestProgress != null) {
                    jobStatus.put("progress", latestProgress.getProgress());
                    jobStatus.put("progressMessage", latestProgress.getProgressMessage());
                } else {
                    jobStatus.put("progress", 0);
                    jobStatus.put("progressMessage", "상태 정보 없음");
                }
                
                return jobStatus;
            })
            .toList();
        
        allStatus.put("activeJobs", jobStatuses);
        allStatus.put("totalActiveJobs", jobStatuses.size());
        allStatus.put("timestamp", Instant.now().toString());
        
        return allStatus;
    }
    
    /**
     * 주기적 진행률 브로드캐스트
     */
    private void broadcastProgress() {
        try {
            // 세션별 구독자들에게 업데이트 전송
            for (Map.Entry<Long, Set<String>> entry : sessionSubscribers.entrySet()) {
                Long sessionId = entry.getKey();
                Set<String> subscribers = entry.getValue();
                
                if (!subscribers.isEmpty()) {
                    Map<String, Object> status = getCurrentStatus(sessionId);
                    
                    for (String connectionId : new HashSet<>(subscribers)) {
                        SseEmitter emitter = activeConnections.get(connectionId);
                        if (emitter != null) {
                            try {
                                sendEvent(emitter, "progress_update", status);
                            } catch (Exception e) {
                                logger.warn("진행률 전송 실패 - 연결ID: {}", connectionId, e);
                                cleanupConnection(connectionId, sessionId);
                            }
                        }
                    }
                }
            }
            
            // 전체 구독자들에게 업데이트 전송
            Map<String, Object> allStatus = getAllActiveJobsStatus();
            Set<String> allSubscribers = activeConnections.keySet().stream()
                .filter(id -> id.startsWith("all_"))
                .collect(java.util.stream.Collectors.toSet());
            
            for (String connectionId : new HashSet<>(allSubscribers)) {
                SseEmitter emitter = activeConnections.get(connectionId);
                if (emitter != null) {
                    try {
                        sendEvent(emitter, "all_progress_update", allStatus);
                    } catch (Exception e) {
                        logger.warn("전체 진행률 전송 실패 - 연결ID: {}", connectionId, e);
                        cleanupConnection(connectionId, null);
                    }
                }
            }
            
        } catch (Exception e) {
            logger.error("진행률 브로드캐스트 실패", e);
        }
    }
    
    /**
     * SSE 이벤트 전송
     */
    private void sendEvent(SseEmitter emitter, String eventType, Object data) throws IOException {
        String jsonData = objectMapper.writeValueAsString(data);
        SseEmitter.SseEventBuilder event = SseEmitter.event()
            .name(eventType)
            .data(jsonData)
            .id(String.valueOf(System.currentTimeMillis()));
        
        emitter.send(event);
    }
    
    /**
     * 연결 정리
     */
    private void cleanupConnection(String connectionId, Long sessionId) {
        activeConnections.remove(connectionId);
        
        if (sessionId != null) {
            Set<String> subscribers = sessionSubscribers.get(sessionId);
            if (subscribers != null) {
                subscribers.remove(connectionId);
                if (subscribers.isEmpty()) {
                    sessionSubscribers.remove(sessionId);
                }
            }
        }
        
        logger.debug("연결 정리 완료 - 연결ID: {}", connectionId);
    }
    
    /**
     * 주기적 연결 정리
     */
    private void cleanupConnections() {
        try {
            int beforeCount = activeConnections.size();
            
            // 끊어진 연결들 제거
            Set<String> deadConnections = new HashSet<>();
            
            for (Map.Entry<String, SseEmitter> entry : activeConnections.entrySet()) {
                try {
                    // 간단한 heartbeat 전송으로 연결 상태 확인
                    sendEvent(entry.getValue(), "heartbeat", Map.of("timestamp", Instant.now().toString()));
                } catch (Exception e) {
                    deadConnections.add(entry.getKey());
                }
            }
            
            for (String connectionId : deadConnections) {
                Long sessionId = extractSessionIdFromConnectionId(connectionId);
                cleanupConnection(connectionId, sessionId);
            }
            
            int afterCount = activeConnections.size();
            if (beforeCount != afterCount) {
                logger.info("연결 정리 완료 - 이전: {}, 이후: {}, 제거됨: {}", 
                    beforeCount, afterCount, beforeCount - afterCount);
            }
            
        } catch (Exception e) {
            logger.error("연결 정리 중 에러", e);
        }
    }
    
    /**
     * 연결ID에서 세션ID 추출 (가능한 경우)
     */
    private Long extractSessionIdFromConnectionId(String connectionId) {
        try {
            String[] parts = connectionId.split("_");
            if (parts.length >= 2) {
                return Long.parseLong(parts[1]);
            }
        } catch (Exception e) {
            // 파싱 실패 시 null 반환
        }
        return null;
    }
    
    /**
     * 이벤트를 응답 형태로 매핑
     */
    private Map<String, Object> mapEventToResponse(VideoJobEventEntity event) {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("id", event.getId());
        eventData.put("sessionId", event.getSessionId());
        eventData.put("stage", event.getStage());
        eventData.put("status", event.getStatus());
        eventData.put("timestamp", event.getTimestamp().toString());
        
        if (event.getProgress() != null) {
            eventData.put("progress", event.getProgress());
        }
        
        if (event.getProgressMessage() != null) {
            eventData.put("progressMessage", event.getProgressMessage());
        }
        
        if (event.getErrorCode() != null) {
            eventData.put("errorCode", event.getErrorCode());
        }
        
        if (event.getErrorMessage() != null) {
            eventData.put("errorMessage", event.getErrorMessage());
        }
        
        if (event.getDurationMs() != null) {
            eventData.put("durationMs", event.getDurationMs());
        }
        
        return eventData;
    }
    
    /**
     * 컨트롤러 종료 시 정리
     */
    @PreDestroy
    public void shutdown() {
        logger.info("VideoProgressController 종료 - {} 개 연결 정리", activeConnections.size());
        
        // 모든 연결 종료
        for (SseEmitter emitter : activeConnections.values()) {
            try {
                emitter.complete();
            } catch (Exception e) {
                // 무시
            }
        }
        
        activeConnections.clear();
        sessionSubscribers.clear();
        
        scheduler.shutdown();
    }
}