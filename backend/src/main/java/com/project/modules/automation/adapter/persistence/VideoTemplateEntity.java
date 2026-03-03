package com.project.modules.automation.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "video_templates")
public class VideoTemplateEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String name; // ex) yt-1080p-comic, instagram-story

    @Column(nullable = false)
    private String version = "2.0";
    
    @Column(nullable = false)
    private String kind; // 'video', 'caption', 'brand', 'audio'
    
    @Column(columnDefinition = "LONGTEXT")
    private String templateJson; // Template-DSL v2 JSON - 기존 jsonConfig 대체

    @Column(length = 1000)
    private String description; // 템플릿 설명

    private String resolution = "1080x1920"; // 세로형 기본
    private String platform; // youtube, instagram, tiktok
    private String aspectRatio; // 16:9, 9:16, 1:1
    private Integer targetDuration; // 초 단위
    
    // 렌더 설정
    private String renderPreset; // YouTube_1080p, Instagram_Story
    private String codecPreset; // H264, H265
    private Integer bitrate = 192; // kbps

    // 스타일 설정
    private Boolean hasSubtitles = true;
    private String fontFamily = "Noto Sans KR";
    private Integer fontSize = 62;
    private String captionStyle = "bottom"; // bottom, center, dynamic
    
    // Brand kit fields
    private String brandName = "default";
    private String primaryColor = "#08F";
    
    // Timeline settings  
    private Integer fps = 30;
    private String videoCodec = "h264";
    
    // Audio policy defaults
    private Double voiceLufs = -16.0;
    private Double truePeak = -1.5;
    private Double musicDuckDb = -14.0;
    private Boolean duckDynamic = true;
    
    private Boolean active = true;
    private Integer priority = 0;
    private String createdBy;

    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    // Getters and setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    
    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }

    public String getTemplateJson() { return templateJson; }
    public void setTemplateJson(String templateJson) { this.templateJson = templateJson; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getResolution() { return resolution; }
    public void setResolution(String resolution) { this.resolution = resolution; }

    public String getPlatform() { return platform; }
    public void setPlatform(String platform) { this.platform = platform; }

    public String getAspectRatio() { return aspectRatio; }
    public void setAspectRatio(String aspectRatio) { this.aspectRatio = aspectRatio; }

    public Integer getTargetDuration() { return targetDuration; }
    public void setTargetDuration(Integer targetDuration) { this.targetDuration = targetDuration; }

    public String getRenderPreset() { return renderPreset; }
    public void setRenderPreset(String renderPreset) { this.renderPreset = renderPreset; }

    public String getCodecPreset() { return codecPreset; }
    public void setCodecPreset(String codecPreset) { this.codecPreset = codecPreset; }

    public Integer getBitrate() { return bitrate; }
    public void setBitrate(Integer bitrate) { this.bitrate = bitrate; }

    public Boolean getHasSubtitles() { return hasSubtitles; }
    public void setHasSubtitles(Boolean hasSubtitles) { this.hasSubtitles = hasSubtitles; }

    public String getFontFamily() { return fontFamily; }
    public void setFontFamily(String fontFamily) { this.fontFamily = fontFamily; }

    public Integer getFontSize() { return fontSize; }
    public void setFontSize(Integer fontSize) { this.fontSize = fontSize; }

    public String getCaptionStyle() { return captionStyle; }
    public void setCaptionStyle(String captionStyle) { this.captionStyle = captionStyle; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    
    public String getPrimaryColor() { return primaryColor; }
    public void setPrimaryColor(String primaryColor) { this.primaryColor = primaryColor; }
    
    public Integer getFps() { return fps; }
    public void setFps(Integer fps) { this.fps = fps; }
    
    public String getVideoCodec() { return videoCodec; }
    public void setVideoCodec(String videoCodec) { this.videoCodec = videoCodec; }
    
    public Double getVoiceLufs() { return voiceLufs; }
    public void setVoiceLufs(Double voiceLufs) { this.voiceLufs = voiceLufs; }
    
    public Double getTruePeak() { return truePeak; }
    public void setTruePeak(Double truePeak) { this.truePeak = truePeak; }
    
    public Double getMusicDuckDb() { return musicDuckDb; }
    public void setMusicDuckDb(Double musicDuckDb) { this.musicDuckDb = musicDuckDb; }
    
    public Boolean getDuckDynamic() { return duckDynamic; }
    public void setDuckDynamic(Boolean duckDynamic) { this.duckDynamic = duckDynamic; }
    
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    
    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }
    
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}