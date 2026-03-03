package com.project.modules.automation.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "workflow_sessions", indexes = {
    @Index(name = "idx_session_user", columnList = "userId"),
    @Index(name = "idx_session_post", columnList = "postId"),
    @Index(name = "idx_session_status", columnList = "status"),
    @Index(name = "idx_session_created", columnList = "createdAt")
})
public class WorkflowSessionEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private String userId; // 사용자 식별
    
    @Column(nullable = false)
    private Long postId; // 작업 대상 Reddit 포스트 ID
    
    @Column(length = 50, nullable = false)
    private String status = "DRAFT"; // DRAFT, SCRIPT_GENERATED, TTS_PROCESSING, EDITING, COMPLETED, FAILED
    
    // 스크립트 관련
    @Column(columnDefinition = "LONGTEXT")
    private String originalContent; // Reddit 제목 + 댓글 원본
    
    @Column(columnDefinition = "LONGTEXT")
    private String scriptPrompt; // 사용된 GPT 프롬프트
    
    @Column(columnDefinition = "LONGTEXT")
    private String generatedScript; // 생성된 대본
    
    @Column(length = 200)
    private String scriptTemplateId; // 사용된 스크립트 템플릿 ID
    
    // TTS 관련
    @Column(length = 200)
    private String ttsTemplateId; // 사용된 TTS 템플릿 ID
    
    @Column(length = 1000)
    private String ttsOutputPath; // 생성된 TTS 파일 경로
    
    @Column(length = 1000)
    private String subtitlePath; // 생성된 자막 파일 경로
    
    // 영상 편집 관련
    @Column(length = 200)
    private String videoTemplateId; // 사용된 비디오 템플릿 ID
    
    @Column(length = 1000)
    private String finalVideoPath; // 최종 영상 파일 경로
    
    @Column(length = 1000)
    private String resolveProjectPath; // DaVinci Resolve 프로젝트 경로
    
    // 메타 정보
    @Column(columnDefinition = "TEXT")
    private String processingLog; // 처리 로그
    
    @Column(columnDefinition = "TEXT")
    private String errorMessage; // 에러 메시지
    
    @Column(nullable = false)
    private Instant createdAt = Instant.now();
    
    private Instant updatedAt;
    
    private Instant completedAt; // 완료 시간
    
    // 설정 정보 (JSON)
    @Column(columnDefinition = "TEXT")
    private String configurationJson; // 추가 설정 정보
    
    // Constructors
    public WorkflowSessionEntity() {}
    
    public WorkflowSessionEntity(Long postId, String userId) {
        this.postId = postId;
        this.userId = userId;
    }
    
    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    
    public Long getPostId() { return postId; }
    public void setPostId(Long postId) { this.postId = postId; }
    
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    
    public String getOriginalContent() { return originalContent; }
    public void setOriginalContent(String originalContent) { this.originalContent = originalContent; }
    
    public String getScriptPrompt() { return scriptPrompt; }
    public void setScriptPrompt(String scriptPrompt) { this.scriptPrompt = scriptPrompt; }
    
    public String getGeneratedScript() { return generatedScript; }
    public void setGeneratedScript(String generatedScript) { this.generatedScript = generatedScript; }
    
    public String getScriptTemplateId() { return scriptTemplateId; }
    public void setScriptTemplateId(String scriptTemplateId) { this.scriptTemplateId = scriptTemplateId; }
    
    public String getTtsTemplateId() { return ttsTemplateId; }
    public void setTtsTemplateId(String ttsTemplateId) { this.ttsTemplateId = ttsTemplateId; }
    
    public String getTtsOutputPath() { return ttsOutputPath; }
    public void setTtsOutputPath(String ttsOutputPath) { this.ttsOutputPath = ttsOutputPath; }
    
    public String getSubtitlePath() { return subtitlePath; }
    public void setSubtitlePath(String subtitlePath) { this.subtitlePath = subtitlePath; }
    
    public String getVideoTemplateId() { return videoTemplateId; }
    public void setVideoTemplateId(String videoTemplateId) { this.videoTemplateId = videoTemplateId; }
    
    public String getFinalVideoPath() { return finalVideoPath; }
    public void setFinalVideoPath(String finalVideoPath) { this.finalVideoPath = finalVideoPath; }
    
    public String getResolveProjectPath() { return resolveProjectPath; }
    public void setResolveProjectPath(String resolveProjectPath) { this.resolveProjectPath = resolveProjectPath; }
    
    public String getProcessingLog() { return processingLog; }
    public void setProcessingLog(String processingLog) { this.processingLog = processingLog; }
    
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
    
    public String getConfigurationJson() { return configurationJson; }
    public void setConfigurationJson(String configurationJson) { this.configurationJson = configurationJson; }
    
    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }
    
    public void appendLog(String message) {
        String timestamp = Instant.now().toString();
        String logEntry = String.format("[%s] %s%n", timestamp, message);
        
        if (this.processingLog == null) {
            this.processingLog = logEntry;
        } else {
            this.processingLog += logEntry;
        }
    }
}