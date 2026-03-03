package com.project.modules.automation.app.services;

import com.project.modules.automation.adapter.persistence.*;
import com.project.config.TemplateConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
public class TtsTemplateService {
    
    private static final Logger logger = LoggerFactory.getLogger(TtsTemplateService.class);
    
    private final TtsTemplateJpaRepository templateRepo;
    private final ObjectMapper objectMapper;
    private final TemplateConfig templateConfig;
    
    public TtsTemplateService(TtsTemplateJpaRepository templateRepo, ObjectMapper objectMapper, TemplateConfig templateConfig) {
        this.templateRepo = templateRepo;
        this.objectMapper = objectMapper;
        this.templateConfig = templateConfig;
    }

    public List<TtsTemplateEntity> getAllTemplates() {
        return templateRepo.findAll();
    }

    public Optional<TtsTemplateEntity> getTemplateByName(String name) {
        return templateRepo.findByName(name);
    }

    public TtsTemplateEntity createTemplate(TtsTemplateEntity template) {
        if (templateRepo.existsByName(template.getName())) {
            throw new IllegalArgumentException("Template with name already exists: " + template.getName());
        }
        return templateRepo.save(template);
    }

    public TtsTemplateEntity updateTemplate(Long id, TtsTemplateEntity template) {
        TtsTemplateEntity existing = templateRepo.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Template not found: " + id));
        
        existing.setYamlConfig(template.getYamlConfig());
        existing.setDescription(template.getDescription());
        existing.setVoicePreset(template.getVoicePreset());
        existing.setLanguage(template.getLanguage());
        existing.setGender(template.getGender());
        existing.setSampleRate(template.getSampleRate());
        existing.setSpeed(template.getSpeed());
        existing.setPitch(template.getPitch());
        existing.setNormalizeLufs(template.getNormalizeLufs());
        
        return templateRepo.save(existing);
    }

    public void deleteTemplate(Long id) {
        templateRepo.deleteById(id);
    }

    /**
     * 텍스트를 음성으로 합성
     */
    public TtsSynthesisResult synthesizeText(String text, String templateName, String jobId) {
        try {
            // 템플릿 로드
            TtsTemplateEntity template = templateRepo.findByName(templateName)
                .orElseThrow(() -> new IllegalArgumentException("TTS template not found: " + templateName));

            // 출력 경로 생성
            Path outputDir = Paths.get(templateConfig.getPaths().getTtsOut(), jobId);
            Files.createDirectories(outputDir);
            
            String wavFileName = generateWavFileName(text, templateName);
            Path wavPath = outputDir.resolve(wavFileName);
            boolean cached = Files.exists(wavPath) && Files.size(wavPath) > 0;
            
            // YAML 설정 파일 생성
            Path yamlPath = outputDir.resolve("tts_config.yaml");
            Files.writeString(yamlPath, template.getYamlConfig());
            
            // Python TTS 스크립트 실행 (캐시 미존재 시에만)
            boolean success = cached || executeTtsScript(text, yamlPath.toString(), wavPath.toString());
            
            if (success && Files.exists(wavPath)) {
                // 자막 파일 생성 (개선 로직)
                String srtPath = generateSubtitlesImproved(text, wavPath, outputDir);
                
                return new TtsSynthesisResult(
                    wavPath.toString(), 
                    srtPath, 
                    "completed",
                    null
                );
            } else {
                return new TtsSynthesisResult(
                    null, 
                    null, 
                    "failed",
                    "TTS synthesis failed"
                );
            }
            
        } catch (Exception e) {
            e.printStackTrace();
            return new TtsSynthesisResult(
                null, 
                null, 
                "failed",
                e.getMessage()
            );
        }
    }
    

    private boolean executeTtsScript(String text, String yamlPath, String outputPath) {
        try {
            ProcessBuilder pb = new ProcessBuilder(
                templateConfig.getPaths().getPython(),
                templateConfig.getTts().getScript(),
                "--text", text,
                "--yaml", yamlPath,
                "--out", outputPath
            );
            
            pb.redirectErrorStream(true);
            Process process = pb.start();
            
            // 출력 로그 읽기
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    System.out.println("TTS: " + line);
                }
            }
            
            boolean finished = process.waitFor(300, TimeUnit.SECONDS); // 5분 타임아웃
            
            if (finished && process.exitValue() == 0) {
                System.out.println("TTS 합성 성공: " + outputPath);
                return true;
            } else {
                System.err.println("TTS 합성 실패, exit code: " + process.exitValue());
                return false;
            }
            
        } catch (Exception e) {
            System.err.println("TTS 스크립트 실행 오류: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    private String generateWavFileName(String text, String templateName) {
        String hash = Integer.toHexString((text + templateName).hashCode());
        return String.format("%s_%s.wav", templateName, hash);
    }

    private String generateSubtitles(String text, Path wavPath, Path outputDir) {
        try {
            // 간단한 SRT 생성 (전체 텍스트를 하나의 자막으로)
            String srtFileName = wavPath.getFileName().toString().replace(".wav", ".srt");
            Path srtPath = outputDir.resolve(srtFileName);
            
            // WAV 파일 길이 추정 (실제로는 오디오 파일 분석 필요)
            double estimatedDuration = Math.max(text.length() * 0.1, 1.0);
            
            String srtContent = String.format(
                "1\n00:00:00,000 --> %s\n%s\n\n",
                formatSrtTime(estimatedDuration),
                text.replace("\n", " ")
            );
            
            Files.writeString(srtPath, srtContent);
            System.out.println("자막 파일 생성: " + srtPath);
            
            return srtPath.toString();
            
        } catch (Exception e) {
            System.err.println("자막 생성 실패: " + e.getMessage());
            return null;
        }
    }

    private String formatSrtTime(double seconds) {
        int hours = (int) (seconds / 3600);
        int minutes = (int) ((seconds % 3600) / 60);
        int secs = (int) (seconds % 60);
        int millis = (int) ((seconds % 1) * 1000);
        
        return String.format("%02d:%02d:%02d,%03d", hours, minutes, secs, millis);
    }

    // Improved subtitle generation using actual WAV duration and sentence segmentation
    private String generateSubtitlesImproved(String text, Path wavPath, Path outputDir) {
        try {
            String srtFileName = wavPath.getFileName().toString().replace(".wav", ".srt");
            Path srtPath = outputDir.resolve(srtFileName);

            double totalSec = Math.max(readWavDurationSeconds(wavPath), 0.5);
            String normalized = text == null ? "" : text.replace("\r", " ").replace("\n", " ").trim();
            if (normalized.isEmpty()) {
                String srtContent = String.format("1\n00:00:00,000 --> %s\n%s\n\n", formatSrtTime(totalSec), "");
                Files.writeString(srtPath, srtContent);
                return srtPath.toString();
            }

            String[] rawParts = normalized.split("(?<=[\\.\\!\\?]|[\u3002\uFF01\uFF1F])\\s+");
            java.util.List<String> parts = new java.util.ArrayList<>();
            for (String p : rawParts) { String t = p.trim(); if (!t.isEmpty()) parts.add(t); }
            if (parts.isEmpty()) parts = java.util.List.of(normalized);

            int totalChars = parts.stream().mapToInt(String::length).sum();
            double minGap = 0.2;
            double allocTotal = Math.max(totalSec - (parts.size() - 1) * minGap, 0.2);
            double cursor = 0.0;
            StringBuilder srt = new StringBuilder();
            for (int i = 0; i < parts.size(); i++) {
                String seg = parts.get(i);
                double share = totalChars > 0 ? ((double) seg.length() / totalChars) : 1.0 / parts.size();
                double dur = Math.max(0.4, allocTotal * share);
                double start = cursor;
                double end = Math.min(totalSec, start + dur);
                srt.append(i + 1).append("\n")
                   .append(formatSrtTime(start)).append(" --> ").append(formatSrtTime(end)).append("\n")
                   .append(seg).append("\n\n");
                cursor = end + minGap;
                if (cursor > totalSec) break;
            }
            Files.writeString(srtPath, srt.toString());
            return srtPath.toString();
        } catch (Exception e) {
            System.err.println("Subtitle generation (improved) failed: " + e.getMessage());
            return null;
        }
    }

    private double readWavDurationSeconds(Path wavPath) {
        try (java.io.InputStream in = java.nio.file.Files.newInputStream(wavPath)) {
            javax.sound.sampled.AudioInputStream ais = javax.sound.sampled.AudioSystem.getAudioInputStream(in);
            javax.sound.sampled.AudioFormat format = ais.getFormat();
            long frames = ais.getFrameLength();
            double frameRate = format.getFrameRate();
            if (frames > 0 && frameRate > 0) return frames / frameRate;
        } catch (Exception ignore) {}
        return 0.0;
    }

    public static class TtsSynthesisResult {
        public final String wavPath;
        public final String srtPath;
        public final String status;
        public final String error;

        public TtsSynthesisResult(String wavPath, String srtPath, String status, String error) {
            this.wavPath = wavPath;
            this.srtPath = srtPath;
            this.status = status;
            this.error = error;
        }
    }
}
