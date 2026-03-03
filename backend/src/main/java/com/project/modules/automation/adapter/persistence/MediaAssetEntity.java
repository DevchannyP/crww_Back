package com.project.modules.automation.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "media_assets", indexes = {
    @Index(name = "idx_media_tags", columnList = "tags"),
    @Index(name = "idx_media_kind", columnList = "kind"),
    @Index(name = "idx_media_hash", columnList = "fileHash")
})
public class MediaAssetEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false)
    private String kind; // 'broll', 'music', 'font', 'sfx', 'title', 'transition'
    
    @Column(unique = true, length = 1024)
    private String path; // 파일 경로
    
    @Column(length = 2048)
    private String tags; // 'topic,emotion:uplift,city,outdoor'
    
    private Integer durationMs; // 밀리초 단위 길이
    
    @Column(length = 64)
    private String fileHash; // 파일 해시 (중복 체크용)
    
    private Long fileSize; // 바이트 단위
    
    // 메타데이터
    private String originalName;
    private String mimeType;
    private Integer width; // 비디오/이미지의 경우
    private Integer height;
    private Integer sampleRate; // 오디오의 경우
    private Integer channels; // 오디오의 경우
    private String codecName;
    
    // 사용 통계
    private Integer usageCount = 0;
    private Instant lastUsedAt;
    
    // 품질/등급
    private Integer qualityRating = 5; // 1-10
    private String qualityNotes;
    
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();
    
    private String createdBy;
    private Boolean active = true;
    
    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }

    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }

    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }

    public Integer getDurationMs() { return durationMs; }
    public void setDurationMs(Integer durationMs) { this.durationMs = durationMs; }

    public String getFileHash() { return fileHash; }
    public void setFileHash(String fileHash) { this.fileHash = fileHash; }

    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }

    public String getOriginalName() { return originalName; }
    public void setOriginalName(String originalName) { this.originalName = originalName; }

    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }

    public Integer getWidth() { return width; }
    public void setWidth(Integer width) { this.width = width; }

    public Integer getHeight() { return height; }
    public void setHeight(Integer height) { this.height = height; }

    public Integer getSampleRate() { return sampleRate; }
    public void setSampleRate(Integer sampleRate) { this.sampleRate = sampleRate; }

    public Integer getChannels() { return channels; }
    public void setChannels(Integer channels) { this.channels = channels; }

    public String getCodecName() { return codecName; }
    public void setCodecName(String codecName) { this.codecName = codecName; }

    public Integer getUsageCount() { return usageCount; }
    public void setUsageCount(Integer usageCount) { this.usageCount = usageCount; }

    public Instant getLastUsedAt() { return lastUsedAt; }
    public void setLastUsedAt(Instant lastUsedAt) { this.lastUsedAt = lastUsedAt; }

    public Integer getQualityRating() { return qualityRating; }
    public void setQualityRating(Integer qualityRating) { this.qualityRating = qualityRating; }

    public String getQualityNotes() { return qualityNotes; }
    public void setQualityNotes(String qualityNotes) { this.qualityNotes = qualityNotes; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    
    // 편의 메서드
    public void incrementUsage() {
        this.usageCount++;
        this.lastUsedAt = Instant.now();
    }
}