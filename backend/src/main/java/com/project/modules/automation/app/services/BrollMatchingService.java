package com.project.modules.automation.app.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.automation.adapter.persistence.MediaAssetEntity;
import com.project.modules.automation.adapter.persistence.MediaAssetJpaRepository;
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
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 브롤(B-roll) 자동 매칭 서비스
 * - FFprobe 기반 씬 경계 추출
 * - 키워드/감정 기반 브롤 매칭
 * - 부족 시 BG loop 보간
 * - L/J 컷 지원
 */
@Service
public class BrollMatchingService {
    
    private static final Logger logger = LoggerFactory.getLogger(BrollMatchingService.class);
    
    private final MediaAssetJpaRepository assetRepo;
    private final VideoJobEventJpaRepository eventRepo;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    public BrollMatchingService(MediaAssetJpaRepository assetRepo, VideoJobEventJpaRepository eventRepo) {
        this.assetRepo = assetRepo;
        this.eventRepo = eventRepo;
    }
    
    /**
     * 씬 경계 정보 클래스
     */
    public static class SceneBoundary {
        private double timestamp;
        private double confidence;
        private String type; // "cut", "fade", "dissolve"
        
        public SceneBoundary(double timestamp, double confidence, String type) {
            this.timestamp = timestamp;
            this.confidence = confidence;
            this.type = type;
        }
        
        public double getTimestamp() { return timestamp; }
        public void setTimestamp(double timestamp) { this.timestamp = timestamp; }
        
        public double getConfidence() { return confidence; }
        public void setConfidence(double confidence) { this.confidence = confidence; }
        
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
    }
    
    /**
     * 브롤 매칭 결과 클래스
     */
    public static class BrollMatch {
        private String assetPath;
        private String assetName;
        private List<String> matchedKeywords = new ArrayList<>();
        private double matchScore;
        private double startTime;
        private double duration;
        private boolean needsLoop;
        private String transitionType = "cut";
        
        public String getAssetPath() { return assetPath; }
        public void setAssetPath(String assetPath) { this.assetPath = assetPath; }
        
        public String getAssetName() { return assetName; }
        public void setAssetName(String assetName) { this.assetName = assetName; }
        
        public List<String> getMatchedKeywords() { return matchedKeywords; }
        public void setMatchedKeywords(List<String> matchedKeywords) { this.matchedKeywords = matchedKeywords; }
        
        public double getMatchScore() { return matchScore; }
        public void setMatchScore(double matchScore) { this.matchScore = matchScore; }
        
        public double getStartTime() { return startTime; }
        public void setStartTime(double startTime) { this.startTime = startTime; }
        
        public double getDuration() { return duration; }
        public void setDuration(double duration) { this.duration = duration; }
        
        public boolean isNeedsLoop() { return needsLoop; }
        public void setNeedsLoop(boolean needsLoop) { this.needsLoop = needsLoop; }
        
        public String getTransitionType() { return transitionType; }
        public void setTransitionType(String transitionType) { this.transitionType = transitionType; }
    }
    
    /**
     * 비디오 분석 및 브롤 매칭 전체 처리
     */
    public List<BrollMatch> processVideoForBroll(Path videoPath, List<String> keywords, String emotionContext, Long sessionId) throws IOException {
        long startTime = System.currentTimeMillis();
        
        logEvent(sessionId, "BROLL_PROCESSING_START", "INFO", 0, "브롤 매칭 처리 시작");
        
        try {
            // 1. 씬 경계 추출
            logEvent(sessionId, "BROLL_SCENE_DETECTION", "INFO", 20, "씬 경계 추출 중...");
            List<SceneBoundary> sceneBoundaries = extractSceneBoundaries(videoPath, sessionId);
            
            // 2. 키워드 기반 브롤 후보 검색
            logEvent(sessionId, "BROLL_KEYWORD_SEARCH", "INFO", 40, "키워드 기반 브롤 검색 중...");
            List<MediaAssetEntity> brollCandidates = searchBrollCandidates(keywords, emotionContext);
            
            // 3. 씬별 브롤 매칭
            logEvent(sessionId, "BROLL_SCENE_MATCHING", "INFO", 60, "씬별 브롤 매칭 중...");
            List<BrollMatch> matches = matchBrollToScenes(sceneBoundaries, brollCandidates, keywords, emotionContext);
            
            // 4. 부족한 구간에 BG loop 보간
            logEvent(sessionId, "BROLL_INTERPOLATION", "INFO", 80, "부족 구간 보간 중...");
            matches = interpolateMissingSegments(matches, videoPath, sessionId);
            
            long duration = System.currentTimeMillis() - startTime;
            logEventWithDuration(sessionId, "BROLL_PROCESSING_COMPLETE", "OK", 100, 
                String.format("브롤 매칭 완료 - %d개 씬, %d개 매칭", sceneBoundaries.size(), matches.size()), duration);
            
            return matches;
            
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            logErrorEvent(sessionId, "BROLL_PROCESSING_ERROR", "BROLL_001", e.getMessage(), duration);
            throw new IOException("브롤 매칭 실패: " + e.getMessage(), e);
        }
    }
    
    /**
     * FFprobe를 사용한 씬 경계 추출
     */
    public List<SceneBoundary> extractSceneBoundaries(Path videoPath, Long sessionId) throws IOException {
        List<SceneBoundary> boundaries = new ArrayList<>();
        
        // FFprobe 명령으로 씬 변화 감지
        List<String> cmd = Arrays.asList(
            "ffprobe", "-v", "quiet",
            "-show_entries", "frame=pkt_pts_time,pict_type",
            "-select_streams", "v:0",
            "-print_format", "json",
            "-i", videoPath.toString()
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
            
            boolean finished = process.waitFor(30, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new IOException("FFprobe 타임아웃");
            }
            
            int exitCode = process.exitValue();
            if (exitCode != 0) {
                throw new IOException("FFprobe 실행 실패: " + output);
            }
            
            // JSON 파싱 및 씬 경계 추출
            boundaries = parseSceneBoundariesFromJson(output.toString());
            
            logger.info("씬 경계 추출 완료 - {} 개 경계점", boundaries.size());
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("씬 경계 추출 중단됨", e);
        }
        
        return boundaries;
    }
    
    /**
     * FFprobe JSON 출력에서 씬 경계 파싱
     */
    private List<SceneBoundary> parseSceneBoundariesFromJson(String jsonOutput) throws IOException {
        List<SceneBoundary> boundaries = new ArrayList<>();
        
        try {
            JsonNode root = objectMapper.readTree(jsonOutput);
            JsonNode frames = root.get("frames");
            
            if (frames != null && frames.isArray()) {
                double lastIFrameTime = 0;
                
                for (JsonNode frame : frames) {
                    String pictType = frame.has("pict_type") ? frame.get("pict_type").asText() : "";
                    double time = frame.has("pkt_pts_time") ? frame.get("pkt_pts_time").asDouble() : 0;
                    
                    // I-frame (키프레임)을 씬 경계로 간주
                    if ("I".equals(pictType) && time > lastIFrameTime + 2.0) { // 최소 2초 간격
                        boundaries.add(new SceneBoundary(time, 0.8, "cut"));
                        lastIFrameTime = time;
                    }
                }
            }
            
        } catch (Exception e) {
            logger.warn("씬 경계 JSON 파싱 실패, 기본 경계 사용: {}", e.getMessage());
            
            // 파싱 실패 시 기본 경계점들 (매 10초)
            for (int i = 10; i <= 60; i += 10) {
                boundaries.add(new SceneBoundary(i, 0.5, "cut"));
            }
        }
        
        return boundaries;
    }
    
    /**
     * 키워드 및 감정 기반 브롤 후보 검색
     */
    private List<MediaAssetEntity> searchBrollCandidates(List<String> keywords, String emotionContext) {
        List<MediaAssetEntity> candidates = new ArrayList<>();
        
        // 브롤 타입 에셋만 검색
        List<MediaAssetEntity> allBroll = assetRepo.findByKindAndActiveTrue("broll");
        
        for (String keyword : keywords) {
            List<MediaAssetEntity> keywordMatches = assetRepo.findByKindAndTagsContainingAndActiveTrue("broll", keyword);
            candidates.addAll(keywordMatches);
            
            // 사용 횟수 증가 (인기 브롤 추적)
            keywordMatches.forEach(asset -> {
                asset.incrementUsage();
                assetRepo.save(asset);
            });
        }
        
        // 감정 컨텍스트 매칭
        if (emotionContext != null && !emotionContext.isEmpty()) {
            List<MediaAssetEntity> emotionMatches = assetRepo.findByKindAndTagsContainingAndActiveTrue("broll", "emotion:" + emotionContext);
            candidates.addAll(emotionMatches);
        }
        
        // 중복 제거 및 품질순 정렬
        candidates = candidates.stream()
            .distinct()
            .sorted((a, b) -> Integer.compare(b.getQualityRating(), a.getQualityRating()))
            .collect(Collectors.toList());
        
        // 후보가 부족하면 고품질 범용 브롤 추가
        if (candidates.size() < 5) {
            List<MediaAssetEntity> genericBroll = assetRepo.findByQualityRatingGreaterThanEqual(7)
                .stream()
                .filter(asset -> "broll".equals(asset.getKind()))
                .limit(10)
                .collect(Collectors.toList());
            
            candidates.addAll(genericBroll);
            candidates = candidates.stream().distinct().collect(Collectors.toList());
        }
        
        logger.info("브롤 후보 검색 완료 - {} 개 후보", candidates.size());
        return candidates;
    }
    
    /**
     * 씬별 브롤 매칭
     */
    private List<BrollMatch> matchBrollToScenes(List<SceneBoundary> sceneBoundaries, 
                                              List<MediaAssetEntity> candidates, 
                                              List<String> keywords, 
                                              String emotionContext) {
        List<BrollMatch> matches = new ArrayList<>();
        
        for (int i = 0; i < sceneBoundaries.size(); i++) {
            SceneBoundary currentBoundary = sceneBoundaries.get(i);
            SceneBoundary nextBoundary = i < sceneBoundaries.size() - 1 ? sceneBoundaries.get(i + 1) : null;
            
            double sceneStartTime = currentBoundary.getTimestamp();
            double sceneDuration = nextBoundary != null ? 
                nextBoundary.getTimestamp() - sceneStartTime : 
                5.0; // 기본 5초
            
            // 이 씬에 가장 적합한 브롤 찾기
            MediaAssetEntity bestMatch = findBestBrollForScene(candidates, keywords, emotionContext, sceneDuration);
            
            if (bestMatch != null) {
                BrollMatch match = new BrollMatch();
                match.setAssetPath(bestMatch.getPath());
                match.setAssetName(bestMatch.getOriginalName());
                match.setStartTime(sceneStartTime);
                match.setDuration(sceneDuration);
                match.setMatchScore(calculateMatchScore(bestMatch, keywords, emotionContext));
                match.setTransitionType(determineTransitionType(currentBoundary));
                
                // 브롤 길이가 필요한 길이보다 짧으면 루핑 필요
                if (bestMatch.getDurationMs() != null && bestMatch.getDurationMs() < sceneDuration * 1000) {
                    match.setNeedsLoop(true);
                }
                
                // 매칭된 키워드 식별
                match.setMatchedKeywords(findMatchedKeywords(bestMatch, keywords));
                
                matches.add(match);
                
                // 후보에서 제거 (다양성 확보)
                candidates.remove(bestMatch);
            }
        }
        
        logger.info("씬별 브롤 매칭 완료 - {} 개 매칭", matches.size());
        return matches;
    }
    
    /**
     * 씬에 가장 적합한 브롤 선택
     */
    private MediaAssetEntity findBestBrollForScene(List<MediaAssetEntity> candidates, 
                                                 List<String> keywords, 
                                                 String emotionContext, 
                                                 double sceneDuration) {
        if (candidates.isEmpty()) {
            return null;
        }
        
        MediaAssetEntity bestMatch = null;
        double bestScore = 0;
        
        for (MediaAssetEntity candidate : candidates) {
            double score = calculateMatchScore(candidate, keywords, emotionContext);
            
            // 길이 점수 (씬 길이와 비슷할수록 좋음)
            if (candidate.getDurationMs() != null) {
                double durationScore = 1.0 - Math.abs(candidate.getDurationMs() / 1000.0 - sceneDuration) / sceneDuration;
                score += durationScore * 0.3; // 30% 가중치
            }
            
            if (score > bestScore) {
                bestScore = score;
                bestMatch = candidate;
            }
        }
        
        return bestMatch;
    }
    
    /**
     * 브롤 매칭 점수 계산
     */
    private double calculateMatchScore(MediaAssetEntity asset, List<String> keywords, String emotionContext) {
        double score = 0;
        
        String tags = asset.getTags() != null ? asset.getTags().toLowerCase() : "";
        
        // 키워드 매칭 점수
        for (String keyword : keywords) {
            if (tags.contains(keyword.toLowerCase())) {
                score += 1.0;
            }
        }
        
        // 감정 매칭 점수
        if (emotionContext != null && tags.contains("emotion:" + emotionContext.toLowerCase())) {
            score += 2.0;
        }
        
        // 품질 점수
        score += (asset.getQualityRating() / 10.0) * 0.5;
        
        // 사용 빈도 점수 (너무 자주 사용된 것은 감점)
        if (asset.getUsageCount() > 10) {
            score -= 0.2;
        }
        
        return score;
    }
    
    /**
     * 전환 타입 결정
     */
    private String determineTransitionType(SceneBoundary boundary) {
        return switch (boundary.getType()) {
            case "fade" -> "crossfade";
            case "dissolve" -> "dissolve";
            default -> "cut";
        };
    }
    
    /**
     * 매칭된 키워드 찾기
     */
    private List<String> findMatchedKeywords(MediaAssetEntity asset, List<String> keywords) {
        List<String> matched = new ArrayList<>();
        String tags = asset.getTags() != null ? asset.getTags().toLowerCase() : "";
        
        for (String keyword : keywords) {
            if (tags.contains(keyword.toLowerCase())) {
                matched.add(keyword);
            }
        }
        
        return matched;
    }
    
    /**
     * 부족한 구간에 BG loop 보간
     */
    private List<BrollMatch> interpolateMissingSegments(List<BrollMatch> matches, Path videoPath, Long sessionId) throws IOException {
        if (matches.isEmpty()) {
            // 전체 비디오 길이 구하기
            double videoDuration = getVideoDuration(videoPath);
            
            // 범용 배경 브롤로 전체 구간 채우기
            List<MediaAssetEntity> backgroundAssets = assetRepo.findByKindAndTagsContainingAndActiveTrue("broll", "background");
            
            if (!backgroundAssets.isEmpty()) {
                MediaAssetEntity bgAsset = backgroundAssets.get(0);
                
                BrollMatch bgMatch = new BrollMatch();
                bgMatch.setAssetPath(bgAsset.getPath());
                bgMatch.setAssetName(bgAsset.getOriginalName());
                bgMatch.setStartTime(0);
                bgMatch.setDuration(videoDuration);
                bgMatch.setNeedsLoop(true);
                bgMatch.setMatchScore(0.3); // 낮은 점수
                bgMatch.getMatchedKeywords().add("background");
                
                matches.add(bgMatch);
                
                logger.info("전체 구간을 배경 브롤로 보간 - {}", bgAsset.getOriginalName());
            }
        } else {
            // 구간 사이 빈 공간 채우기
            Collections.sort(matches, Comparator.comparingDouble(BrollMatch::getStartTime));
            
            List<BrollMatch> interpolated = new ArrayList<>();
            double lastEndTime = 0;
            
            for (BrollMatch match : matches) {
                // 빈 구간이 있다면 보간
                if (match.getStartTime() > lastEndTime + 1.0) { // 1초 이상 빈 구간
                    BrollMatch gap = createGapFillerMatch(lastEndTime, match.getStartTime() - lastEndTime);
                    if (gap != null) {
                        interpolated.add(gap);
                    }
                }
                
                interpolated.add(match);
                lastEndTime = match.getStartTime() + match.getDuration();
            }
            
            matches = interpolated;
        }
        
        return matches;
    }
    
    /**
     * 빈 구간 채우기용 매칭 생성
     */
    private BrollMatch createGapFillerMatch(double startTime, double duration) {
        List<MediaAssetEntity> fillerAssets = assetRepo.findByKindAndTagsContainingAndActiveTrue("broll", "filler");
        
        if (fillerAssets.isEmpty()) {
            fillerAssets = assetRepo.findByKindAndTagsContainingAndActiveTrue("broll", "background");
        }
        
        if (fillerAssets.isEmpty()) {
            return null;
        }
        
        MediaAssetEntity fillerAsset = fillerAssets.get(0);
        
        BrollMatch fillerMatch = new BrollMatch();
        fillerMatch.setAssetPath(fillerAsset.getPath());
        fillerMatch.setAssetName(fillerAsset.getOriginalName());
        fillerMatch.setStartTime(startTime);
        fillerMatch.setDuration(duration);
        fillerMatch.setNeedsLoop(true);
        fillerMatch.setMatchScore(0.2);
        fillerMatch.getMatchedKeywords().add("filler");
        
        return fillerMatch;
    }
    
    /**
     * FFprobe로 비디오 길이 구하기
     */
    private double getVideoDuration(Path videoPath) throws IOException {
        List<String> cmd = Arrays.asList(
            "ffprobe", "-v", "quiet",
            "-show_entries", "format=duration",
            "-print_format", "json",
            "-i", videoPath.toString()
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
            
            boolean finished = process.waitFor(10, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return 30.0; // 기본값
            }
            
            JsonNode root = objectMapper.readTree(output.toString());
            JsonNode format = root.get("format");
            if (format != null && format.has("duration")) {
                return format.get("duration").asDouble();
            }
            
        } catch (Exception e) {
            logger.warn("비디오 길이 확인 실패: {}", e.getMessage());
        }
        
        return 30.0; // 기본값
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