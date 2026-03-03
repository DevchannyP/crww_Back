package com.project.modules.automation.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "script_templates")
public class ScriptTemplateEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String name; // ex) comic-short, drama-long

    @Lob
    @Column(length = 10000)
    private String guidance; // ChatGPT에 상주시킬 지침(문서)

    @Lob
    @Column(length = 5000)
    private String samplePayloadJson; // 입력 페이로드 샘플(JSON)

    @Column(length = 1000)
    private String description; // 템플릿 설명

    private String style; // comic, drama, news, documentary
    private String length; // short, long
    private String targetAudience; // 타겟 시청자층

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

    public String getGuidance() { return guidance; }
    public void setGuidance(String guidance) { this.guidance = guidance; }

    public String getSamplePayloadJson() { return samplePayloadJson; }
    public void setSamplePayloadJson(String samplePayloadJson) { this.samplePayloadJson = samplePayloadJson; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getStyle() { return style; }
    public void setStyle(String style) { this.style = style; }

    public String getLength() { return length; }
    public void setLength(String length) { this.length = length; }

    public String getTargetAudience() { return targetAudience; }
    public void setTargetAudience(String targetAudience) { this.targetAudience = targetAudience; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}