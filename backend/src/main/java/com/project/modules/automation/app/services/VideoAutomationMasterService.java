package com.project.modules.automation.app.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.automation.adapter.persistence.*;
import com.project.modules.automation.app.services.AudioRoundtripService.AudioPolicy;
import com.project.modules.automation.app.services.BrollMatchingService.BrollMatch;
import com.project.modules.automation.app.services.DaVinciResolveService.ResolveProjectData;
import com.project.modules.automation.app.services.SafeModeVideoService.SafeModeConfig;
import com.project.modules.automation.app.services.VideoJobCheckpointService.JobCheckpointState;
import com.project.modules.automation.app.services.VideoQualityControlService.QualityCheckResult;
import com.project.modules.automation.app.services.VideoQualityControlService.QcConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * 비디오 자동화 마스터 오케스트레이터
 * 모든 동영상 자동화 서비스를 통합하여 완전한 파이프라인을 제공
 */
@Service
public class VideoAutomationMasterService {
    
    private static final Logger logger = LoggerFactory.getLogger(VideoAutomationMasterService.class);
    
    // 서비스 의존성들
    private final VideoJobCheckpointService checkpointService;
    private final AudioRoundtripService audioService;
    private final DaVinciResolveService resolveService;
    private final BrollMatchingService brollService;
    private final VideoQualityControlService qcService;
    private final SafeModeVideoService safeModeService;
    private final VideoTemplateJpaRepository templateRepo;
    private final MediaAssetJpaRepository assetRepo;
    private final RedditPostJpaRepository postRepo;
    
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    public VideoAutomationMasterService(VideoJobCheckpointService checkpointService,
                                      AudioRoundtripService audioService,
                                      DaVinciResolveService resolveService,
                                      BrollMatchingService brollService,
                                      VideoQualityControlService qcService,
                                      SafeModeVideoService safeModeService,
                                      VideoTemplateJpaRepository templateRepo,
                                      MediaAssetJpaRepository assetRepo,
                                      RedditPostJpaRepository postRepo) {
        this.checkpointService = checkpointService;
        this.audioService = audioService;
        this.resolveService = resolveService;
        this.brollService = brollService;
        this.qcService = qcService;
        this.safeModeService = safeModeService;
        this.templateRepo = templateRepo;
        this.assetRepo = assetRepo;
        this.postRepo = postRepo;
    }
    
    /**
     * 전체 자동화 파이프라인 실행 설정
     */
    public static class AutomationRequest {
        private List<Long> videoIds = new ArrayList<>();
        private String templateName = "default";
        private String outputFormat = "mp4";
        private boolean enableQualityCheck = true;
        private boolean enableSafeMode = true;
        private String platform = "youtube"; // youtube, instagram, tiktok
        private Map<String, String> customMetadata = new HashMap<>();
        
        // Getters and setters
        public List<Long> getVideoIds() { return videoIds; }
        public void setVideoIds(List<Long> videoIds) { this.videoIds = videoIds; }
        
        public String getTemplateName() { return templateName; }
        public void setTemplateName(String templateName) { this.templateName = templateName; }
        
        public String getOutputFormat() { return outputFormat; }
        public void setOutputFormat(String outputFormat) { this.outputFormat = outputFormat; }
        
        public boolean isEnableQualityCheck() { return enableQualityCheck; }
        public void setEnableQualityCheck(boolean enableQualityCheck) { this.enableQualityCheck = enableQualityCheck; }
        
        public boolean isEnableSafeMode() { return enableSafeMode; }
        public void setEnableSafeMode(boolean enableSafeMode) { this.enableSafeMode = enableSafeMode; }
        
        public String getPlatform() { return platform; }
        public void setPlatform(String platform) { this.platform = platform; }
        
        public Map<String, String> getCustomMetadata() { return customMetadata; }
        public void setCustomMetadata(Map<String, String> customMetadata) { this.customMetadata = customMetadata; }
    }
    
    /**
     * 자동화 결과
     */
    public static class AutomationResult {
        private Long sessionId;
        private boolean success;
        private String finalVideoPath;
        private String resolveScriptPath;
        private QualityCheckResult qualityResult;
        private List<String> processedVideos = new ArrayList<>();
        private List<String> errors = new ArrayList<>();
        private List<String> warnings = new ArrayList<>();
        private Map<String, Object> metadata = new HashMap<>();
        private long totalProcessingTimeMs;
        
        // Getters and setters
        public Long getSessionId() { return sessionId; }
        public void setSessionId(Long sessionId) { this.sessionId = sessionId; }
        
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        
        public String getFinalVideoPath() { return finalVideoPath; }
        public void setFinalVideoPath(String finalVideoPath) { this.finalVideoPath = finalVideoPath; }
        
        public String getResolveScriptPath() { return resolveScriptPath; }
        public void setResolveScriptPath(String resolveScriptPath) { this.resolveScriptPath = resolveScriptPath; }
        
        public QualityCheckResult getQualityResult() { return qualityResult; }
        public void setQualityResult(QualityCheckResult qualityResult) { this.qualityResult = qualityResult; }
        
        public List<String> getProcessedVideos() { return processedVideos; }
        public void setProcessedVideos(List<String> processedVideos) { this.processedVideos = processedVideos; }
        
        public List<String> getErrors() { return errors; }
        public void setErrors(List<String> errors) { this.errors = errors; }
        
        public List<String> getWarnings() { return warnings; }
        public void setWarnings(List<String> warnings) { this.warnings = warnings; }
        
        public Map<String, Object> getMetadata() { return metadata; }
        public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }
        
        public long getTotalProcessingTimeMs() { return totalProcessingTimeMs; }
        public void setTotalProcessingTimeMs(long totalProcessingTimeMs) { this.totalProcessingTimeMs = totalProcessingTimeMs; }
    }
    
    /**
     * 메인 자동화 파이프라인 실행
     */
    @Async
    public CompletableFuture<AutomationResult> executeFullAutomation(AutomationRequest request) {
        Long sessionId = System.currentTimeMillis(); // 간단한 세션 ID
        long startTime = System.currentTimeMillis();
        
        logger.info("🚀 비디오 자동화 파이프라인 시작 - 세션: {}", sessionId);
        
        AutomationResult result = new AutomationResult();
        result.setSessionId(sessionId);
        
        try {
            // 1. 체크포인트 시스템 초기화
            JobCheckpointState checkpoint = checkpointService.startJob(sessionId);
            
            // 2. 입력 비디오들 로드 및 검증
            List<RedditPostEntity> posts = loadAndValidateVideos(request.getVideoIds(), result);
            if (posts.isEmpty()) {
                result.setSuccess(false);
                result.getErrors().add("처리할 유효한 비디오가 없습니다");
                return CompletableFuture.completedFuture(result);
            }
            
            // 3. 템플릿 로드
            VideoTemplateEntity template = loadTemplate(request.getTemplateName(), result);
            if (template == null) {
                result.setSuccess(false);
                result.getErrors().add("템플릿을 로드할 수 없습니다: " + request.getTemplateName());
                return CompletableFuture.completedFuture(result);
            }
            
            // 4. 각 비디오별 처리
            for (RedditPostEntity post : posts) {
                try {
                    boolean processed = processSingleVideo(post, template, request, result, sessionId);
                    if (processed) {
                        result.getProcessedVideos().add(post.getTitle());
                    }
                } catch (Exception e) {
                    logger.error("비디오 처리 실패 - {}: {}", post.getTitle(), e.getMessage(), e);
                    result.getErrors().add("비디오 처리 실패 - " + post.getTitle() + ": " + e.getMessage());
                }
            }
            
            // 5. 성공 여부 결정
            result.setSuccess(!result.getProcessedVideos().isEmpty());
            
            // 6. 체크포인트 완료
            checkpointService.completeJob(sessionId);
            
            result.setTotalProcessingTimeMs(System.currentTimeMillis() - startTime);
            
            logger.info("✅ 비디오 자동화 파이프라인 완료 - 세션: {}, 성공: {}, 처리된 비디오: {}", 
                sessionId, result.isSuccess(), result.getProcessedVideos().size());
            
        } catch (Exception e) {
            logger.error("❌ 자동화 파이프라인 실패 - 세션: {}", sessionId, e);
            result.setSuccess(false);
            result.getErrors().add("파이프라인 실패: " + e.getMessage());
            result.setTotalProcessingTimeMs(System.currentTimeMillis() - startTime);
        }
        
        return CompletableFuture.completedFuture(result);
    }
    
    /**
     * 단일 비디오 처리
     */
    private boolean processSingleVideo(RedditPostEntity post, VideoTemplateEntity template, 
                                     AutomationRequest request, AutomationResult result, Long sessionId) throws Exception {
        
        logger.info("🎬 비디오 처리 시작 - {}", post.getTitle());
        
        // TTS_READY 단계
        checkpointService.saveCheckpoint(sessionId, VideoJobCheckpointService.STAGE_TTS_READY, null);
        
        // 1. 오디오 라운드트립 처리
        Path audioPath = null;
        try {
            if (post.getAudioPath() != null && Files.exists(Paths.get(post.getAudioPath()))) {
                AudioPolicy audioPolicy = createAudioPolicy(template);
                Optional<Path> musicPath = findBackgroundMusic(post);
                
                audioPath = audioService.processVoice(
                    Paths.get(post.getAudioPath()), 
                    musicPath, 
                    audioPolicy, 
                    sessionId
                );
                
                checkpointService.saveCheckpoint(sessionId, VideoJobCheckpointService.STAGE_AUDIO_POST_DONE, 
                    Map.of("audio_path", audioPath.toString()));
            } else {
                result.getWarnings().add("오디오 파일 없음 - " + post.getTitle());
                return false;
            }
        } catch (Exception e) {
            checkpointService.handleStageError(sessionId, VideoJobCheckpointService.STAGE_TTS_DONE, 
                "오디오 처리 실패", e);
            throw e;
        }
        
        // 2. 브롤 매칭 (비디오 파일이 있는 경우)
        List<BrollMatch> brollMatches = new ArrayList<>();
        if (post.getVideoPath() != null && Files.exists(Paths.get(post.getVideoPath()))) {
            try {
                List<String> keywords = extractKeywords(post);
                String emotion = extractEmotion(post);
                
                brollMatches = brollService.processVideoForBroll(
                    Paths.get(post.getVideoPath()), 
                    keywords, 
                    emotion, 
                    sessionId
                );
            } catch (Exception e) {
                logger.warn("브롤 매칭 실패 - {}: {}", post.getTitle(), e.getMessage());
                result.getWarnings().add("브롤 매칭 실패 - " + post.getTitle());
            }
        }
        
        // 3. DaVinci Resolve 스크립트 생성 시도
        Path resolveScript = null;
        try {
            ResolveProjectData projectData = createProjectData(post, audioPath, brollMatches);
            resolveScript = resolveService.generateResolveScript(
                template.getTemplateJson(), 
                projectData, 
                sessionId
            );
            
            checkpointService.saveCheckpoint(sessionId, VideoJobCheckpointService.STAGE_TIMELINE_BUILT, 
                Map.of("resolve_script", resolveScript.toString()));
                
            result.setResolveScriptPath(resolveScript.toString());
        } catch (Exception e) {
            logger.warn("DaVinci Resolve 스크립트 생성 실패: {}", e.getMessage());
            result.getWarnings().add("Resolve 스크립트 생성 실패");
        }
        
        // 4. 세이프모드 비디오 생성 (백업용)
        Path safeModeVideo = null;
        if (request.isEnableSafeMode()) {
            try {
                SafeModeConfig safeModeConfig = createSafeModeConfig(post, request.getPlatform());
                Optional<Path> subtitlePath = findSubtitleFile(post);
                
                safeModeVideo = safeModeService.generateSafeModeVideo(
                    audioPath, 
                    subtitlePath, 
                    safeModeConfig, 
                    sessionId
                );
                
                checkpointService.saveCheckpoint(sessionId, VideoJobCheckpointService.STAGE_RENDERING, 
                    Map.of("safe_mode_video", safeModeVideo.toString()));
                    
                result.setFinalVideoPath(safeModeVideo.toString());
            } catch (Exception e) {
                logger.error("세이프모드 비디오 생성 실패: {}", e.getMessage());
                result.getErrors().add("세이프모드 비디오 생성 실패: " + e.getMessage());
            }
        }
        
        // 5. 품질 검증 (생성된 비디오가 있는 경우)
        if (request.isEnableQualityCheck() && safeModeVideo != null) {
            try {
                QcConfig qcConfig = createQcConfig(request.getPlatform());
                QualityCheckResult qcResult = qcService.performQualityCheck(safeModeVideo, qcConfig, sessionId);
                
                result.setQualityResult(qcResult);
                
                if (qcResult.isPassed()) {
                    checkpointService.saveCheckpoint(sessionId, VideoJobCheckpointService.STAGE_QC_PASS, null);
                } else {
                    checkpointService.saveCheckpoint(sessionId, VideoJobCheckpointService.STAGE_QC_FAIL, null);
                    result.getWarnings().add("품질 검증 실패 - " + post.getTitle() + " (점수: " + qcResult.getOverallScore() + ")");
                }
            } catch (Exception e) {
                logger.warn("품질 검증 실패: {}", e.getMessage());
                result.getWarnings().add("품질 검증 실패");
            }
        }
        
        // 6. 메타데이터 업데이트
        updatePostMetadata(post, audioPath, resolveScript, safeModeVideo, result);
        
        logger.info("✅ 비디오 처리 완료 - {}", post.getTitle());
        return true;
    }
    
    /**
     * 비디오들 로드 및 검증
     */
    private List<RedditPostEntity> loadAndValidateVideos(List<Long> videoIds, AutomationResult result) {
        List<RedditPostEntity> validPosts = new ArrayList<>();
        
        for (Long videoId : videoIds) {
            Optional<RedditPostEntity> postOpt = postRepo.findById(videoId);
            if (postOpt.isPresent()) {
                RedditPostEntity post = postOpt.get();
                
                // 기본 검증
                if (post.getTitle() != null && !post.getTitle().trim().isEmpty()) {
                    validPosts.add(post);
                } else {
                    result.getWarnings().add("제목이 없는 비디오 스킵 - ID: " + videoId);
                }
            } else {
                result.getWarnings().add("비디오를 찾을 수 없음 - ID: " + videoId);
            }
        }
        
        return validPosts;
    }
    
    /**
     * 템플릿 로드
     */
    private VideoTemplateEntity loadTemplate(String templateName, AutomationResult result) {
        Optional<VideoTemplateEntity> templateOpt = templateRepo.findByNameAndActiveTrue(templateName);
        
        if (templateOpt.isPresent()) {
            return templateOpt.get();
        }
        
        // 기본 템플릿 사용
        List<VideoTemplateEntity> defaultTemplates = templateRepo.findByActiveTrueOrderByPriorityDesc();
        if (!defaultTemplates.isEmpty()) {
            result.getWarnings().add("요청한 템플릿을 찾을 수 없어 기본 템플릿 사용: " + templateName);
            return defaultTemplates.get(0);
        }
        
        return null;
    }
    
    /**
     * 오디오 정책 생성
     */
    private AudioPolicy createAudioPolicy(VideoTemplateEntity template) {
        // 템플릿에서 오디오 설정 추출
        AudioPolicy policy = AudioRoundtripService.createKoreanTtsPolicy(); // 기본값
        
        if (template.getVoiceLufs() != null) {
            policy.setVoiceLufs(template.getVoiceLufs());
        }
        if (template.getTruePeak() != null) {
            policy.setTruePeak(template.getTruePeak());
        }
        if (template.getMusicDuckDb() != null) {
            policy.setMusicDuckDb(template.getMusicDuckDb());
        }
        if (template.getDuckDynamic() != null) {
            policy.setDuckDynamic(template.getDuckDynamic());
        }
        
        return policy;
    }
    
    /**
     * 배경음악 찾기
     */
    private Optional<Path> findBackgroundMusic(RedditPostEntity post) {
        // 카테고리별 배경음악 매칭
        List<MediaAssetEntity> musicAssets = assetRepo.findByKindAndTagsContainingAndActiveTrue("music", 
            post.getCategory().toLowerCase());
        
        if (!musicAssets.isEmpty()) {
            MediaAssetEntity music = musicAssets.get(0);
            return Optional.of(Paths.get(music.getPath()));
        }
        
        return Optional.empty();
    }
    
    /**
     * 키워드 추출
     */
    private List<String> extractKeywords(RedditPostEntity post) {
        List<String> keywords = new ArrayList<>();
        
        // 카테고리에서 키워드 추출
        keywords.add(post.getCategory().toLowerCase());
        
        // 제목에서 간단한 키워드 추출 (실제로는 더 정교한 NLP 사용 가능)
        String title = post.getTitle().toLowerCase();
        if (title.contains("funny") || title.contains("comedy")) keywords.add("comedy");
        if (title.contains("amazing") || title.contains("wow")) keywords.add("amazement");
        if (title.contains("cute") || title.contains("adorable")) keywords.add("cute");
        if (title.contains("epic") || title.contains("awesome")) keywords.add("epic");
        
        return keywords;
    }
    
    /**
     * 감정 추출
     */
    private String extractEmotion(RedditPostEntity post) {
        String title = post.getTitle().toLowerCase();
        
        if (title.contains("happy") || title.contains("joy") || title.contains("fun")) {
            return "happy";
        } else if (title.contains("sad") || title.contains("cry")) {
            return "sad";
        } else if (title.contains("angry") || title.contains("mad")) {
            return "angry";
        } else if (title.contains("surprise") || title.contains("shock")) {
            return "surprise";
        } else {
            return "neutral";
        }
    }
    
    /**
     * Resolve 프로젝트 데이터 생성
     */
    private ResolveProjectData createProjectData(RedditPostEntity post, Path audioPath, List<BrollMatch> brollMatches) {
        ResolveProjectData projectData = new ResolveProjectData();
        projectData.setTitle(post.getTitle());
        projectData.setCategory(post.getCategory());
        
        if (post.getVideoPath() != null) {
            projectData.setVideoPath(post.getVideoPath());
        }
        
        if (audioPath != null) {
            projectData.setAudioPath(audioPath.toString());
        }
        
        if (post.getSubtitlePath() != null) {
            projectData.setSubtitlePath(post.getSubtitlePath());
        }
        
        // 브롤 경로 추가
        List<String> brollPaths = brollMatches.stream()
            .map(BrollMatch::getAssetPath)
            .filter(Objects::nonNull)
            .toList();
        projectData.setBrollPaths(brollPaths);
        
        return projectData;
    }
    
    /**
     * 세이프모드 설정 생성
     */
    private SafeModeConfig createSafeModeConfig(RedditPostEntity post, String platform) {
        String title = post.getTitle();
        String subtitle = post.getCategory();
        
        return switch (platform.toLowerCase()) {
            case "youtube" -> SafeModeVideoService.createYouTubeConfig(title, subtitle);
            case "instagram" -> SafeModeVideoService.createInstagramConfig(title, subtitle);
            case "tiktok" -> SafeModeVideoService.createTikTokConfig(title, subtitle);
            default -> SafeModeVideoService.createDefaultConfig(title, subtitle);
        };
    }
    
    /**
     * QC 설정 생성
     */
    private QcConfig createQcConfig(String platform) {
        return switch (platform.toLowerCase()) {
            case "youtube" -> VideoQualityControlService.createStrictConfig();
            case "instagram", "tiktok" -> VideoQualityControlService.createLenientConfig();
            default -> VideoQualityControlService.createDefaultConfig();
        };
    }
    
    /**
     * 자막 파일 찾기
     */
    private Optional<Path> findSubtitleFile(RedditPostEntity post) {
        if (post.getSubtitlePath() != null) {
            Path subtitlePath = Paths.get(post.getSubtitlePath());
            if (Files.exists(subtitlePath)) {
                return Optional.of(subtitlePath);
            }
        }
        return Optional.empty();
    }
    
    /**
     * 포스트 메타데이터 업데이트
     */
    private void updatePostMetadata(RedditPostEntity post, Path audioPath, Path resolveScript, 
                                  Path safeModeVideo, AutomationResult result) {
        try {
            if (audioPath != null) {
                post.setAudioPath(audioPath.toString());
            }
            
            if (resolveScript != null) {
                post.setDavinciScript(Files.readString(resolveScript));
            }
            
            if (safeModeVideo != null) {
                post.setFinalEditedPath(safeModeVideo.toString());
                post.setEditingCompleted(true);
            }
            
            // 메타데이터 JSON 생성
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("automation_session", result.getSessionId());
            metadata.put("processed_at", System.currentTimeMillis());
            metadata.put("processing_version", "2.0");
            
            post.setFinalVideoMetadata(objectMapper.writeValueAsString(metadata));
            
            postRepo.save(post);
        } catch (Exception e) {
            logger.error("포스트 메타데이터 업데이트 실패: {}", e.getMessage());
        }
    }
    
    /**
     * 간단한 자동화 (단일 비디오, 기본 설정)
     */
    @Async
    public CompletableFuture<AutomationResult> executeSimpleAutomation(Long videoId) {
        AutomationRequest request = new AutomationRequest();
        request.getVideoIds().add(videoId);
        request.setTemplateName("default");
        request.setEnableQualityCheck(false); // 빠른 처리를 위해 QC 생략
        
        return executeFullAutomation(request);
    }
    
    /**
     * 배치 자동화 (여러 비디오, 동일 설정)
     */
    @Async
    public CompletableFuture<AutomationResult> executeBatchAutomation(List<Long> videoIds, String platform) {
        AutomationRequest request = new AutomationRequest();
        request.setVideoIds(videoIds);
        request.setPlatform(platform);
        request.setTemplateName(platform + "_template");
        
        return executeFullAutomation(request);
    }
}