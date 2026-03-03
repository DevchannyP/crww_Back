package com.project.modules.automation.app.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.automation.adapter.persistence.VideoJobEventJpaRepository;
import com.project.modules.automation.adapter.persistence.VideoJobEventEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * 비디오 품질 관리 (QC) 게이트 서비스
 * - LUFS/TP 오디오 품질 검증
 * - 무음 구간 검출
 * - 검은 프레임 검출
 * - 비디오 길이 검증
 * - 자동 품질 개선 시도
 */
@Service
public class VideoQualityControlService {
    
    private static final Logger logger = LoggerFactory.getLogger(VideoQualityControlService.class);
    
    private final VideoJobEventJpaRepository eventRepo;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    public VideoQualityControlService(VideoJobEventJpaRepository eventRepo) {
        this.eventRepo = eventRepo;
    }
    
    /**
     * QC 검증 결과 클래스
     */
    public static class QualityCheckResult {
        private boolean passed;
        private double overallScore = 0.0; // 0-100
        private Map<String, QualityMetric> metrics = new HashMap<>();
        private List<String> failures = new ArrayList<>();
        private List<String> warnings = new ArrayList<>();
        private List<String> suggestions = new ArrayList<>();
        
        public boolean isPassed() { return passed; }
        public void setPassed(boolean passed) { this.passed = passed; }
        
        public double getOverallScore() { return overallScore; }
        public void setOverallScore(double overallScore) { this.overallScore = overallScore; }
        
        public Map<String, QualityMetric> getMetrics() { return metrics; }
        public void setMetrics(Map<String, QualityMetric> metrics) { this.metrics = metrics; }
        
        public List<String> getFailures() { return failures; }
        public void setFailures(List<String> failures) { this.failures = failures; }
        
        public List<String> getWarnings() { return warnings; }
        public void setWarnings(List<String> warnings) { this.warnings = warnings; }
        
        public List<String> getSuggestions() { return suggestions; }
        public void setSuggestions(List<String> suggestions) { this.suggestions = suggestions; }
        
        public void addFailure(String message) { this.failures.add(message); }
        public void addWarning(String message) { this.warnings.add(message); }
        public void addSuggestion(String message) { this.suggestions.add(message); }
    }
    
    /**
     * 품질 메트릭 클래스
     */
    public static class QualityMetric {
        private String name;
        private double value;
        private double threshold;
        private boolean passed;
        private String unit;
        
        public QualityMetric(String name, double value, double threshold, String unit) {
            this.name = name;
            this.value = value;
            this.threshold = threshold;
            this.unit = unit;
            this.passed = true; // 기본값
        }
        
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public double getValue() { return value; }
        public void setValue(double value) { this.value = value; }
        
        public double getThreshold() { return threshold; }
        public void setThreshold(double threshold) { this.threshold = threshold; }
        
        public boolean isPassed() { return passed; }
        public void setPassed(boolean passed) { this.passed = passed; }
        
        public String getUnit() { return unit; }
        public void setUnit(String unit) { this.unit = unit; }
    }
    
    /**
     * QC 설정 클래스
     */
    public static class QcConfig {
        // 오디오 임계값
        private double minLufs = -25.0;
        private double maxLufs = -14.0;
        private double maxTruePeak = -1.0;
        
        // 무음 검출
        private double silenceThresholdDb = -40.0;
        private double maxSilenceDuration = 3.0; // 초
        
        // 검은 프레임 검출
        private double blackFrameThreshold = 0.1; // 0-1
        private int maxBlackFrames = 30; // 프레임 수
        
        // 비디오 길이 검증
        private double minDuration = 5.0; // 초
        private double maxDuration = 600.0; // 10분
        
        // 기타 품질 임계값
        private double minOverallScore = 70.0; // 전체 품질 점수
        
        // Getters and setters
        public double getMinLufs() { return minLufs; }
        public void setMinLufs(double minLufs) { this.minLufs = minLufs; }
        
        public double getMaxLufs() { return maxLufs; }
        public void setMaxLufs(double maxLufs) { this.maxLufs = maxLufs; }
        
        public double getMaxTruePeak() { return maxTruePeak; }
        public void setMaxTruePeak(double maxTruePeak) { this.maxTruePeak = maxTruePeak; }
        
        public double getSilenceThresholdDb() { return silenceThresholdDb; }
        public void setSilenceThresholdDb(double silenceThresholdDb) { this.silenceThresholdDb = silenceThresholdDb; }
        
        public double getMaxSilenceDuration() { return maxSilenceDuration; }
        public void setMaxSilenceDuration(double maxSilenceDuration) { this.maxSilenceDuration = maxSilenceDuration; }
        
        public double getBlackFrameThreshold() { return blackFrameThreshold; }
        public void setBlackFrameThreshold(double blackFrameThreshold) { this.blackFrameThreshold = blackFrameThreshold; }
        
        public int getMaxBlackFrames() { return maxBlackFrames; }
        public void setMaxBlackFrames(int maxBlackFrames) { this.maxBlackFrames = maxBlackFrames; }
        
        public double getMinDuration() { return minDuration; }
        public void setMinDuration(double minDuration) { this.minDuration = minDuration; }
        
        public double getMaxDuration() { return maxDuration; }
        public void setMaxDuration(double maxDuration) { this.maxDuration = maxDuration; }
        
        public double getMinOverallScore() { return minOverallScore; }
        public void setMinOverallScore(double minOverallScore) { this.minOverallScore = minOverallScore; }
    }
    
    /**
     * 전체 품질 검증 실행
     */
    public QualityCheckResult performQualityCheck(Path videoPath, QcConfig config, Long sessionId) throws IOException {
        long startTime = System.currentTimeMillis();
        
        logEvent(sessionId, "QC_START", "INFO", 0, "품질 검증 시작");
        
        QualityCheckResult result = new QualityCheckResult();
        
        try {
            // 1. 기본 비디오 정보 검증
            logEvent(sessionId, "QC_BASIC_INFO", "INFO", 10, "기본 정보 검증 중...");
            checkBasicVideoInfo(videoPath, config, result, sessionId);
            
            // 2. 오디오 품질 검증 (LUFS, True Peak)
            logEvent(sessionId, "QC_AUDIO_LEVELS", "INFO", 30, "오디오 레벨 검증 중...");
            checkAudioLevels(videoPath, config, result, sessionId);
            
            // 3. 무음 구간 검출
            logEvent(sessionId, "QC_SILENCE_DETECTION", "INFO", 50, "무음 구간 검출 중...");
            checkSilenceSegments(videoPath, config, result, sessionId);
            
            // 4. 검은 프레임 검출
            logEvent(sessionId, "QC_BLACK_FRAME_DETECTION", "INFO", 70, "검은 프레임 검출 중...");
            checkBlackFrames(videoPath, config, result, sessionId);
            
            // 5. 전체 품질 점수 계산
            logEvent(sessionId, "QC_SCORE_CALCULATION", "INFO", 90, "품질 점수 계산 중...");
            calculateOverallScore(result);
            
            // 6. 최종 판정
            result.setPassed(result.getOverallScore() >= config.getMinOverallScore() && result.getFailures().isEmpty());
            
            long duration = System.currentTimeMillis() - startTime;
            String status = result.isPassed() ? "QC_PASS" : "QC_FAIL";
            logEventWithDuration(sessionId, status, result.isPassed() ? "OK" : "WARN", 100, 
                String.format("품질 검증 완료 - 점수: %.1f/100, %s", 
                    result.getOverallScore(), result.isPassed() ? "통과" : "실패"), duration);
            
            return result;
            
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            logErrorEvent(sessionId, "QC_ERROR", "QC_001", e.getMessage(), duration);
            throw new IOException("품질 검증 실패: " + e.getMessage(), e);
        }
    }
    
    /**
     * 기본 비디오 정보 검증
     */
    private void checkBasicVideoInfo(Path videoPath, QcConfig config, QualityCheckResult result, Long sessionId) throws IOException {
        Map<String, Object> videoInfo = getVideoInfo(videoPath);
        
        // 파일 크기 검증
        long fileSize = Files.size(videoPath);
        if (fileSize < 1024) { // 1KB 미만
            result.addFailure("비디오 파일이 너무 작음: " + fileSize + " bytes");
        }
        
        // 비디오 길이 검증
        double duration = (Double) videoInfo.getOrDefault("duration", 0.0);
        QualityMetric durationMetric = new QualityMetric("duration", duration, config.getMinDuration(), "초");
        
        if (duration < config.getMinDuration()) {
            durationMetric.setPassed(false);
            result.addFailure(String.format("비디오가 너무 짧음: %.1f초 (최소 %.1f초 필요)", duration, config.getMinDuration()));
        } else if (duration > config.getMaxDuration()) {
            durationMetric.setPassed(false);
            result.addFailure(String.format("비디오가 너무 긺: %.1f초 (최대 %.1f초)", duration, config.getMaxDuration()));
        }
        
        result.getMetrics().put("duration", durationMetric);
        
        // 해상도 검증
        int width = (Integer) videoInfo.getOrDefault("width", 0);
        int height = (Integer) videoInfo.getOrDefault("height", 0);
        
        if (width < 480 || height < 480) {
            result.addWarning(String.format("해상도가 낮음: %dx%d", width, height));
        }
        
        QualityMetric resolutionMetric = new QualityMetric("resolution", width * height, 480 * 480, "픽셀");
        resolutionMetric.setPassed(width >= 480 && height >= 480);
        result.getMetrics().put("resolution", resolutionMetric);
        
        logger.info("기본 정보 검증 완료 - 길이: {}초, 해상도: {}x{}", duration, width, height);
    }
    
    /**
     * 오디오 레벨 검증 (LUFS, True Peak)
     */
    private void checkAudioLevels(Path videoPath, QcConfig config, QualityCheckResult result, Long sessionId) throws IOException {
        List<String> cmd = Arrays.asList(
            "ffmpeg", "-i", videoPath.toString(),
            "-af", "loudnorm=print_format=json",
            "-f", "null", "-"
        );
        
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        
        try {
            Process process = pb.start();
            
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }
            
            boolean finished = process.waitFor(60, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new IOException("오디오 분석 타임아웃");
            }
            
            // loudnorm JSON 출력 파싱
            String outputStr = output.toString();
            int jsonStart = outputStr.indexOf("{");
            int jsonEnd = outputStr.lastIndexOf("}") + 1;
            
            if (jsonStart >= 0 && jsonEnd > jsonStart) {
                String jsonStr = outputStr.substring(jsonStart, jsonEnd);
                JsonNode audioData = objectMapper.readTree(jsonStr);
                
                // LUFS 검증
                double inputI = audioData.has("input_i") ? audioData.get("input_i").asDouble() : 0;
                QualityMetric lufsMetric = new QualityMetric("lufs", inputI, config.getMaxLufs(), "LUFS");
                
                if (inputI < config.getMinLufs()) {
                    lufsMetric.setPassed(false);
                    result.addFailure(String.format("LUFS가 너무 낮음: %.1f (최소 %.1f)", inputI, config.getMinLufs()));
                } else if (inputI > config.getMaxLufs()) {
                    lufsMetric.setPassed(false);
                    result.addFailure(String.format("LUFS가 너무 높음: %.1f (최대 %.1f)", inputI, config.getMaxLufs()));
                }
                
                result.getMetrics().put("lufs", lufsMetric);
                
                // True Peak 검증
                double inputTp = audioData.has("input_tp") ? audioData.get("input_tp").asDouble() : 0;
                QualityMetric tpMetric = new QualityMetric("true_peak", inputTp, config.getMaxTruePeak(), "dBFS");
                
                if (inputTp > config.getMaxTruePeak()) {
                    tpMetric.setPassed(false);
                    result.addFailure(String.format("True Peak이 너무 높음: %.1f (최대 %.1f)", inputTp, config.getMaxTruePeak()));
                }
                
                result.getMetrics().put("true_peak", tpMetric);
                
                logger.info("오디오 레벨 검증 완료 - LUFS: {}, True Peak: {}", inputI, inputTp);
            } else {
                result.addWarning("오디오 레벨 분석 데이터를 파싱할 수 없음");
            }
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("오디오 분석 중단됨", e);
        }
    }
    
    /**
     * 무음 구간 검출
     */
    private void checkSilenceSegments(Path videoPath, QcConfig config, QualityCheckResult result, Long sessionId) throws IOException {
        List<String> cmd = Arrays.asList(
            "ffmpeg", "-i", videoPath.toString(),
            "-af", String.format("silencedetect=noise=%fdB:d=0.5", config.getSilenceThresholdDb()),
            "-f", "null", "-"
        );
        
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        
        try {
            Process process = pb.start();
            
            List<Double> silenceDurations = new ArrayList<>();
            StringBuilder output = new StringBuilder();
            
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                    
                    // 무음 구간 파싱
                    if (line.contains("silence_duration")) {
                        String[] parts = line.split("silence_duration: ");
                        if (parts.length > 1) {
                            try {
                                double duration = Double.parseDouble(parts[1].trim());
                                silenceDurations.add(duration);
                            } catch (NumberFormatException e) {
                                // 파싱 실패 무시
                            }
                        }
                    }
                }
            }
            
            boolean finished = process.waitFor(60, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new IOException("무음 검출 타임아웃");
            }
            
            // 무음 구간 분석
            double totalSilence = silenceDurations.stream().mapToDouble(Double::doubleValue).sum();
            double maxSilence = silenceDurations.stream().mapToDouble(Double::doubleValue).max().orElse(0);
            
            QualityMetric silenceMetric = new QualityMetric("max_silence", maxSilence, config.getMaxSilenceDuration(), "초");
            
            if (maxSilence > config.getMaxSilenceDuration()) {
                silenceMetric.setPassed(false);
                result.addFailure(String.format("긴 무음 구간 발견: %.1f초 (최대 %.1f초)", maxSilence, config.getMaxSilenceDuration()));
            }
            
            if (silenceDurations.size() > 10) {
                result.addWarning(String.format("많은 무음 구간: %d개", silenceDurations.size()));
            }
            
            result.getMetrics().put("silence", silenceMetric);
            
            logger.info("무음 구간 검출 완료 - {} 개 구간, 최대 {}초", silenceDurations.size(), maxSilence);
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("무음 검출 중단됨", e);
        }
    }
    
    /**
     * 검은 프레임 검출
     */
    private void checkBlackFrames(Path videoPath, QcConfig config, QualityCheckResult result, Long sessionId) throws IOException {
        List<String> cmd = Arrays.asList(
            "ffmpeg", "-i", videoPath.toString(),
            "-vf", String.format("blackframe=threshold=%f", config.getBlackFrameThreshold()),
            "-f", "null", "-"
        );
        
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        
        try {
            Process process = pb.start();
            
            int blackFrameCount = 0;
            StringBuilder output = new StringBuilder();
            
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                    
                    // 검은 프레임 카운팅
                    if (line.contains("blackframe") && line.contains("pblack:")) {
                        blackFrameCount++;
                    }
                }
            }
            
            boolean finished = process.waitFor(60, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new IOException("검은 프레임 검출 타임아웃");
            }
            
            QualityMetric blackFrameMetric = new QualityMetric("black_frames", blackFrameCount, config.getMaxBlackFrames(), "프레임");
            
            if (blackFrameCount > config.getMaxBlackFrames()) {
                blackFrameMetric.setPassed(false);
                result.addFailure(String.format("너무 많은 검은 프레임: %d개 (최대 %d개)", blackFrameCount, config.getMaxBlackFrames()));
            }
            
            if (blackFrameCount > 0 && blackFrameCount <= config.getMaxBlackFrames()) {
                result.addWarning(String.format("검은 프레임 발견: %d개", blackFrameCount));
            }
            
            result.getMetrics().put("black_frames", blackFrameMetric);
            
            logger.info("검은 프레임 검출 완료 - {} 개 프레임", blackFrameCount);
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("검은 프레임 검출 중단됨", e);
        }
    }
    
    /**
     * 전체 품질 점수 계산
     */
    private void calculateOverallScore(QualityCheckResult result) {
        double totalScore = 0;
        int metricCount = 0;
        
        for (QualityMetric metric : result.getMetrics().values()) {
            if (metric.isPassed()) {
                totalScore += 100;
            } else {
                totalScore += 50; // 실패한 메트릭은 50점
            }
            metricCount++;
        }
        
        if (metricCount > 0) {
            result.setOverallScore(totalScore / metricCount);
        }
        
        // 실패 항목에 대한 감점
        result.setOverallScore(result.getOverallScore() - (result.getFailures().size() * 10));
        result.setOverallScore(result.getOverallScore() - (result.getWarnings().size() * 2));
        
        // 최소/최대값 제한
        result.setOverallScore(Math.max(0, Math.min(100, result.getOverallScore())));
        
        // 개선 제안 생성
        generateSuggestions(result);
    }
    
    /**
     * 개선 제안 생성
     */
    private void generateSuggestions(QualityCheckResult result) {
        for (QualityMetric metric : result.getMetrics().values()) {
            if (!metric.isPassed()) {
                switch (metric.getName()) {
                    case "lufs":
                        if (metric.getValue() < metric.getThreshold()) {
                            result.addSuggestion("오디오를 loudnorm 필터로 정규화하세요");
                        } else {
                            result.addSuggestion("오디오 볼륨을 낮추세요");
                        }
                        break;
                    case "true_peak":
                        result.addSuggestion("리미터를 적용하여 True Peak을 제한하세요");
                        break;
                    case "max_silence":
                        result.addSuggestion("긴 무음 구간을 편집으로 제거하세요");
                        break;
                    case "black_frames":
                        result.addSuggestion("검은 프레임을 제거하거나 다른 클립으로 교체하세요");
                        break;
                }
            }
        }
        
        if (result.getOverallScore() < 80) {
            result.addSuggestion("전체적인 품질 개선이 필요합니다");
        }
    }
    
    /**
     * FFprobe로 비디오 기본 정보 가져오기
     */
    private Map<String, Object> getVideoInfo(Path videoPath) throws IOException {
        List<String> cmd = Arrays.asList(
            "ffprobe", "-v", "quiet",
            "-show_entries", "format=duration:stream=width,height,r_frame_rate",
            "-print_format", "json",
            "-i", videoPath.toString()
        );
        
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        
        Map<String, Object> info = new HashMap<>();
        
        try {
            Process process = pb.start();
            
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }
            
            boolean finished = process.waitFor(10, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return info;
            }
            
            JsonNode root = objectMapper.readTree(output.toString());
            
            // 길이 정보
            JsonNode format = root.get("format");
            if (format != null && format.has("duration")) {
                info.put("duration", format.get("duration").asDouble());
            }
            
            // 스트림 정보
            JsonNode streams = root.get("streams");
            if (streams != null && streams.isArray() && streams.size() > 0) {
                JsonNode videoStream = streams.get(0);
                if (videoStream.has("width")) {
                    info.put("width", videoStream.get("width").asInt());
                }
                if (videoStream.has("height")) {
                    info.put("height", videoStream.get("height").asInt());
                }
            }
            
        } catch (Exception e) {
            logger.warn("비디오 정보 가져오기 실패: {}", e.getMessage());
        }
        
        return info;
    }
    
    /**
     * 기본 QC 설정 생성
     */
    public static QcConfig createDefaultConfig() {
        return new QcConfig();
    }
    
    /**
     * 엄격한 QC 설정 생성 (방송용)
     */
    public static QcConfig createStrictConfig() {
        QcConfig config = new QcConfig();
        config.setMinLufs(-25.0);
        config.setMaxLufs(-16.0);
        config.setMaxTruePeak(-2.0);
        config.setMaxSilenceDuration(1.0);
        config.setMaxBlackFrames(5);
        config.setMinOverallScore(85.0);
        return config;
    }
    
    /**
     * 관대한 QC 설정 생성 (소셜미디어용)
     */
    public static QcConfig createLenientConfig() {
        QcConfig config = new QcConfig();
        config.setMinLufs(-30.0);
        config.setMaxLufs(-12.0);
        config.setMaxTruePeak(0.0);
        config.setMaxSilenceDuration(5.0);
        config.setMaxBlackFrames(60);
        config.setMinOverallScore(60.0);
        return config;
    }
    
    // 이벤트 로깅 헬퍼 메서드들
    private void logEvent(Long sessionId, String stage, String status, int progress, String message) {
        VideoJobEventEntity event = VideoJobEventEntity.createProgressEvent(sessionId, stage, progress, message);
        event.setStatus(status);
        eventRepo.save(event);
    }
    
    private void logEventWithDuration(Long sessionId, String stage, String status, int progress, String message, long durationMs) {
        VideoJobEventEntity event = VideoJobEventEntity.createProgressEvent(sessionId, stage, progress, message);
        event.setStatus(status);
        event.setDurationMs(durationMs);
        eventRepo.save(event);
    }
    
    private void logErrorEvent(Long sessionId, String stage, String errorCode, String errorMessage, long durationMs) {
        VideoJobEventEntity event = VideoJobEventEntity.createErrorEvent(sessionId, stage, errorCode, errorMessage);
        event.setDurationMs(durationMs);
        eventRepo.save(event);
    }
}