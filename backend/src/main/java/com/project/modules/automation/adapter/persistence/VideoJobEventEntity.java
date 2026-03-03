package com.project.modules.automation.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "video_job_events", indexes = {
    @Index(name = "idx_job_event_sess", columnList = "sessionId, timestamp"),
    @Index(name = "idx_job_event_stage", columnList = "stage"),
    @Index(name = "idx_job_event_status", columnList = "status")
})
public class VideoJobEventEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false)
    private Long sessionId;
    
    @Column(nullable = false, length = 40)
    private String stage; // TTS_READY, TTS_DONE, AUDIO_POST_DONE, TIMELINE_BUILT, RENDERING, QC_PASS, QC_FAIL, DONE
    
    @Column(nullable = false, length = 10)
    private String status; // OK, ERR, WARN, INFO
    
    @Column(columnDefinition = "TEXT")
    private String metadata; // JSON 형태의 추가 정보
    
    @Column(nullable = false)
    private Instant timestamp = Instant.now();
    
    // 진행률 관련
    private Integer progress; // 0-100
    private String progressMessage;
    
    // 성능 메트릭
    private Long durationMs; // 해당 단계 소요 시간
    private Long memoryUsageMb; // 메모리 사용량
    private Long diskUsageMb; // 디스크 사용량
    
    // 에러 관련
    private String errorCode;
    private String errorMessage;
    @Column(columnDefinition = "TEXT")
    private String stackTrace;
    
    // 파일 관련
    private String inputFiles; // 입력 파일 목록 (JSON)
    private String outputFiles; // 출력 파일 목록 (JSON)
    
    private String createdBy;

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }

    public String getStage() { return stage; }
    public void setStage(String stage) { this.stage = stage; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getMetadata() { return metadata; }
    public void setMetadata(String metadata) { this.metadata = metadata; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }

    public Integer getProgress() { return progress; }
    public void setProgress(Integer progress) { this.progress = progress; }

    public String getProgressMessage() { return progressMessage; }
    public void setProgressMessage(String progressMessage) { this.progressMessage = progressMessage; }

    public Long getDurationMs() { return durationMs; }
    public void setDurationMs(Long durationMs) { this.durationMs = durationMs; }

    public Long getMemoryUsageMb() { return memoryUsageMb; }
    public void setMemoryUsageMb(Long memoryUsageMb) { this.memoryUsageMb = memoryUsageMb; }

    public Long getDiskUsageMb() { return diskUsageMb; }
    public void setDiskUsageMb(Long diskUsageMb) { this.diskUsageMb = diskUsageMb; }

    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public String getStackTrace() { return stackTrace; }
    public void setStackTrace(String stackTrace) { this.stackTrace = stackTrace; }

    public String getInputFiles() { return inputFiles; }
    public void setInputFiles(String inputFiles) { this.inputFiles = inputFiles; }

    public String getOutputFiles() { return outputFiles; }
    public void setOutputFiles(String outputFiles) { this.outputFiles = outputFiles; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    // 편의 메서드
    public static VideoJobEventEntity createEvent(Long sessionId, String stage, String status) {
        VideoJobEventEntity event = new VideoJobEventEntity();
        event.setSessionId(sessionId);
        event.setStage(stage);
        event.setStatus(status);
        return event;
    }

    public static VideoJobEventEntity createProgressEvent(Long sessionId, String stage, int progress, String message) {
        VideoJobEventEntity event = createEvent(sessionId, stage, "INFO");
        event.setProgress(progress);
        event.setProgressMessage(message);
        return event;
    }

    public static VideoJobEventEntity createErrorEvent(Long sessionId, String stage, String errorCode, String errorMessage) {
        VideoJobEventEntity event = createEvent(sessionId, stage, "ERR");
        event.setErrorCode(errorCode);
        event.setErrorMessage(errorMessage);
        return event;
    }
}