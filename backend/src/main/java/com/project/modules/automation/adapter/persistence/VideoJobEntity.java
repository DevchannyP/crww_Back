package com.project.modules.automation.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "video_jobs")
public class VideoJobEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String videoId; // 외부 식별자 (Reddit ID 등)

    private String title;

    @Lob
    @Column(length = 10000)
    private String scriptText; // ChatGPT 웹 UI 결과 붙여넣기

    private String scriptTemplateName;
    private String ttsTemplateName;
    private String videoTemplateName;

    // TTS 관련
    private String ttsWavPath; // 합성 산출물
    private String subtitlesPath; // SRT 파일
    private String ttsStatus; // pending, processing, completed, failed

    // 자산 경로
    private String assetsDir; // broll/bgm 등
    private String sourceVideoPath; // 원본 비디오

    // Resolve 관련
    private String resolveProjectName;
    private String resolveScriptPath; // 생성된 Python 스크립트 경로
    private String resolveStatus; // pending, processing, completed, failed

    // 최종 산출물
    private String finalVideoPath;
    private String exportMetadata; // JSON 형태의 메타데이터

    @Enumerated(EnumType.STRING)
    private JobStatus status = JobStatus.PENDING;

    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public enum JobStatus {
        PENDING, PROCESSING, TTS_COMPLETED, VIDEO_COMPLETED, FAILED
    }

    // Getters and setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getVideoId() { return videoId; }
    public void setVideoId(String videoId) { this.videoId = videoId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getScriptText() { return scriptText; }
    public void setScriptText(String scriptText) { this.scriptText = scriptText; }

    public String getScriptTemplateName() { return scriptTemplateName; }
    public void setScriptTemplateName(String scriptTemplateName) { this.scriptTemplateName = scriptTemplateName; }

    public String getTtsTemplateName() { return ttsTemplateName; }
    public void setTtsTemplateName(String ttsTemplateName) { this.ttsTemplateName = ttsTemplateName; }

    public String getVideoTemplateName() { return videoTemplateName; }
    public void setVideoTemplateName(String videoTemplateName) { this.videoTemplateName = videoTemplateName; }

    public String getTtsWavPath() { return ttsWavPath; }
    public void setTtsWavPath(String ttsWavPath) { this.ttsWavPath = ttsWavPath; }

    public String getSubtitlesPath() { return subtitlesPath; }
    public void setSubtitlesPath(String subtitlesPath) { this.subtitlesPath = subtitlesPath; }

    public String getTtsStatus() { return ttsStatus; }
    public void setTtsStatus(String ttsStatus) { this.ttsStatus = ttsStatus; }

    public String getAssetsDir() { return assetsDir; }
    public void setAssetsDir(String assetsDir) { this.assetsDir = assetsDir; }

    public String getSourceVideoPath() { return sourceVideoPath; }
    public void setSourceVideoPath(String sourceVideoPath) { this.sourceVideoPath = sourceVideoPath; }

    public String getResolveProjectName() { return resolveProjectName; }
    public void setResolveProjectName(String resolveProjectName) { this.resolveProjectName = resolveProjectName; }

    public String getResolveScriptPath() { return resolveScriptPath; }
    public void setResolveScriptPath(String resolveScriptPath) { this.resolveScriptPath = resolveScriptPath; }

    public String getResolveStatus() { return resolveStatus; }
    public void setResolveStatus(String resolveStatus) { this.resolveStatus = resolveStatus; }

    public String getFinalVideoPath() { return finalVideoPath; }
    public void setFinalVideoPath(String finalVideoPath) { this.finalVideoPath = finalVideoPath; }

    public String getExportMetadata() { return exportMetadata; }
    public void setExportMetadata(String exportMetadata) { this.exportMetadata = exportMetadata; }

    public JobStatus getStatus() { return status; }
    public void setStatus(JobStatus status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}