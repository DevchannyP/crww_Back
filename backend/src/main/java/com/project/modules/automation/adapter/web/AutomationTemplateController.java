package com.project.modules.automation.adapter.web;

import com.project.modules.automation.adapter.persistence.*;
import com.project.modules.automation.app.services.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/automation-templates")
@CrossOrigin(origins = "http://localhost:3000")
public class AutomationTemplateController {

    private final TtsTemplateService ttsTemplateService;
    private final VideoTemplateService videoTemplateService;
    private final ScriptTemplateJpaRepository scriptTemplateRepo;
    private final TtsTemplateJpaRepository ttsTemplateRepo;
    private final VideoTemplateJpaRepository videoTemplateRepo;

    public AutomationTemplateController(
            TtsTemplateService ttsTemplateService,
            VideoTemplateService videoTemplateService,
            ScriptTemplateJpaRepository scriptTemplateRepo,
            TtsTemplateJpaRepository ttsTemplateRepo,
            VideoTemplateJpaRepository videoTemplateRepo) {
        this.ttsTemplateService = ttsTemplateService;
        this.videoTemplateService = videoTemplateService;
        this.scriptTemplateRepo = scriptTemplateRepo;
        this.ttsTemplateRepo = ttsTemplateRepo;
        this.videoTemplateRepo = videoTemplateRepo;
    }

    // Script Templates
    @GetMapping("/script")
    public ResponseEntity<List<ScriptTemplateEntity>> getAllScriptTemplates() {
        return ResponseEntity.ok(scriptTemplateRepo.findAll());
    }

    @GetMapping("/script/{name}")
    public ResponseEntity<ScriptTemplateEntity> getScriptTemplate(@PathVariable String name) {
        return scriptTemplateRepo.findByName(name)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/script")
    public ResponseEntity<?> createScriptTemplate(@RequestBody ScriptTemplateRequest request) {
        try {
            if (scriptTemplateRepo.existsByName(request.name)) {
                return ResponseEntity.badRequest().body(Map.of("error", "Template name already exists"));
            }

            ScriptTemplateEntity template = new ScriptTemplateEntity();
            template.setName(request.name);
            template.setGuidance(request.guidance);
            template.setSamplePayloadJson(request.samplePayloadJson);
            template.setDescription(request.description);
            template.setStyle(request.style);
            template.setLength(request.length);
            template.setTargetAudience(request.targetAudience);

            ScriptTemplateEntity saved = scriptTemplateRepo.save(template);
            return ResponseEntity.ok(saved);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/script/{id}")
    public ResponseEntity<?> updateScriptTemplate(@PathVariable Long id, @RequestBody ScriptTemplateRequest request) {
        try {
            ScriptTemplateEntity existing = scriptTemplateRepo.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Template not found"));

            existing.setGuidance(request.guidance);
            existing.setSamplePayloadJson(request.samplePayloadJson);
            existing.setDescription(request.description);
            existing.setStyle(request.style);
            existing.setLength(request.length);
            existing.setTargetAudience(request.targetAudience);

            ScriptTemplateEntity saved = scriptTemplateRepo.save(existing);
            return ResponseEntity.ok(saved);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/script/{id}")
    public ResponseEntity<?> deleteScriptTemplate(@PathVariable Long id) {
        scriptTemplateRepo.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "Template deleted"));
    }

    // TTS Templates
    @GetMapping("/tts")
    public ResponseEntity<List<TtsTemplateEntity>> getAllTtsTemplates() {
        return ResponseEntity.ok(ttsTemplateService.getAllTemplates());
    }

    @GetMapping("/tts/{name}")
    public ResponseEntity<TtsTemplateEntity> getTtsTemplate(@PathVariable String name) {
        return ttsTemplateService.getTemplateByName(name)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/tts")
    public ResponseEntity<?> createTtsTemplate(@RequestBody TtsTemplateRequest request) {
        try {
            TtsTemplateEntity template = new TtsTemplateEntity();
            template.setName(request.name);
            template.setYamlConfig(request.yamlConfig);
            template.setDescription(request.description);
            template.setVoicePreset(request.voicePreset);
            template.setLanguage(request.language);
            template.setGender(request.gender);
            template.setSampleRate(request.sampleRate);
            template.setSpeed(request.speed);
            template.setPitch(request.pitch);
            template.setNormalizeLufs(request.normalizeLufs);

            TtsTemplateEntity saved = ttsTemplateService.createTemplate(template);
            return ResponseEntity.ok(saved);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/tts/{id}")
    public ResponseEntity<?> updateTtsTemplate(@PathVariable Long id, @RequestBody TtsTemplateRequest request) {
        try {
            TtsTemplateEntity template = new TtsTemplateEntity();
            template.setYamlConfig(request.yamlConfig);
            template.setDescription(request.description);
            template.setVoicePreset(request.voicePreset);
            template.setLanguage(request.language);
            template.setGender(request.gender);
            template.setSampleRate(request.sampleRate);
            template.setSpeed(request.speed);
            template.setPitch(request.pitch);
            template.setNormalizeLufs(request.normalizeLufs);

            TtsTemplateEntity saved = ttsTemplateService.updateTemplate(id, template);
            return ResponseEntity.ok(saved);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/tts/{id}")
    public ResponseEntity<?> deleteTtsTemplate(@PathVariable Long id) {
        ttsTemplateService.deleteTemplate(id);
        return ResponseEntity.ok(Map.of("message", "Template deleted"));
    }

    // Video Templates
    @GetMapping("/video")
    public ResponseEntity<List<VideoTemplateEntity>> getAllVideoTemplates() {
        return ResponseEntity.ok(videoTemplateService.getAllTemplates());
    }

    @GetMapping("/video/{name}")
    public ResponseEntity<VideoTemplateEntity> getVideoTemplate(@PathVariable String name) {
        return videoTemplateService.getTemplateByName(name)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/video")
    public ResponseEntity<?> createVideoTemplate(@RequestBody VideoTemplateRequest request) {
        try {
            VideoTemplateEntity template = new VideoTemplateEntity();
            template.setName(request.name);
            template.setTemplateJson(request.jsonConfig);
            template.setDescription(request.description);
            template.setResolution(request.resolution);
            template.setPlatform(request.platform);
            template.setAspectRatio(request.aspectRatio);
            template.setTargetDuration(request.targetDuration);
            template.setRenderPreset(request.renderPreset);
            template.setCodecPreset(request.codecPreset);
            template.setBitrate(request.bitrate);
            template.setHasSubtitles(request.hasSubtitles);
            template.setFontFamily(request.fontFamily);
            template.setFontSize(request.fontSize);
            template.setCaptionStyle(request.captionStyle);

            VideoTemplateEntity saved = videoTemplateService.createTemplate(template);
            return ResponseEntity.ok(saved);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/video/{id}")
    public ResponseEntity<?> updateVideoTemplate(@PathVariable Long id, @RequestBody VideoTemplateRequest request) {
        try {
            VideoTemplateEntity template = new VideoTemplateEntity();
            template.setTemplateJson(request.jsonConfig);
            template.setDescription(request.description);
            template.setResolution(request.resolution);
            template.setPlatform(request.platform);
            template.setAspectRatio(request.aspectRatio);
            template.setTargetDuration(request.targetDuration);
            template.setRenderPreset(request.renderPreset);
            template.setCodecPreset(request.codecPreset);
            template.setBitrate(request.bitrate);
            template.setHasSubtitles(request.hasSubtitles);
            template.setFontFamily(request.fontFamily);
            template.setFontSize(request.fontSize);
            template.setCaptionStyle(request.captionStyle);

            VideoTemplateEntity saved = videoTemplateService.updateTemplate(id, template);
            return ResponseEntity.ok(saved);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/video/{id}")
    public ResponseEntity<?> deleteVideoTemplate(@PathVariable Long id) {
        videoTemplateService.deleteTemplate(id);
        return ResponseEntity.ok(Map.of("message", "Template deleted"));
    }

    // DTOs
    public static class ScriptTemplateRequest {
        public String name;
        public String guidance;
        public String samplePayloadJson;
        public String description;
        public String style;
        public String length;
        public String targetAudience;
    }

    public static class TtsTemplateRequest {
        public String name;
        public String yamlConfig;
        public String description;
        public String voicePreset;
        public String language;
        public String gender;
        public Integer sampleRate;
        public Double speed;
        public Double pitch;
        public Integer normalizeLufs;
    }

    public static class VideoTemplateRequest {
        public String name;
        public String jsonConfig;
        public String description;
        public String resolution;
        public String platform;
        public String aspectRatio;
        public Integer targetDuration;
        public String renderPreset;
        public String codecPreset;
        public Integer bitrate;
        public Boolean hasSubtitles;
        public String fontFamily;
        public Integer fontSize;
        public String captionStyle;
    }
}