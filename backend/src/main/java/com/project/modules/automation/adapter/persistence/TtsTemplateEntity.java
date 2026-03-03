package com.project.modules.automation.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "tts_templates")
public class TtsTemplateEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String name; // ex) ko_female_warm, ko_male_news

    @Lob
    @Column(length = 5000)
    private String yamlConfig; // 합성 옵션 YAML

    @Column(length = 1000)
    private String description; // 템플릿 설명

    private String voicePreset; // 보이스 프리셋명
    private String language; // ko, en, ja, zh
    private String gender; // male, female, neutral
    private Integer sampleRate; // 48000, 22050 등
    private Double speed; // 1.0 = 기본 속도
    private Double pitch; // 0 = 기본 피치
    private Integer normalizeLufs; // -23 (EBU R128 기준)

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

    public String getYamlConfig() { return yamlConfig; }
    public void setYamlConfig(String yamlConfig) { this.yamlConfig = yamlConfig; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getVoicePreset() { return voicePreset; }
    public void setVoicePreset(String voicePreset) { this.voicePreset = voicePreset; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public Integer getSampleRate() { return sampleRate; }
    public void setSampleRate(Integer sampleRate) { this.sampleRate = sampleRate; }

    public Double getSpeed() { return speed; }
    public void setSpeed(Double speed) { this.speed = speed; }

    public Double getPitch() { return pitch; }
    public void setPitch(Double pitch) { this.pitch = pitch; }

    public Integer getNormalizeLufs() { return normalizeLufs; }
    public void setNormalizeLufs(Integer normalizeLufs) { this.normalizeLufs = normalizeLufs; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}