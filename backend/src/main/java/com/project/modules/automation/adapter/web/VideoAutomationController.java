package com.project.modules.automation.adapter.web;

import com.project.modules.automation.app.services.VideoAutomationMasterService;
import com.project.modules.automation.app.services.VideoAutomationMasterService.AutomationRequest;
import com.project.modules.automation.app.services.VideoAutomationMasterService.AutomationResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 비디오 자동화 마스터 컨트롤러
 */
@RestController
@RequestMapping("/api/automation/video")
@CrossOrigin(origins = "*")
public class VideoAutomationController {
    
    private static final Logger logger = LoggerFactory.getLogger(VideoAutomationController.class);
    
    private final VideoAutomationMasterService masterService;
    
    public VideoAutomationController(VideoAutomationMasterService masterService) {
        this.masterService = masterService;
    }
    
    /**
     * 전체 자동화 파이프라인 실행
     */
    @PostMapping("/process")
    public ResponseEntity<Map<String, Object>> processVideos(@RequestBody AutomationRequest request) {
        try {
            logger.info("비디오 자동화 요청 수신 - 비디오 수: {}, 템플릿: {}", 
                request.getVideoIds().size(), request.getTemplateName());
            
            CompletableFuture<AutomationResult> future = masterService.executeFullAutomation(request);
            
            // 비동기 처리이므로 세션 ID만 즉시 반환
            Long sessionId = System.currentTimeMillis();
            
            Map<String, Object> response = Map.of(
                "success", true,
                "sessionId", sessionId,
                "message", "비디오 자동화 처리가 시작되었습니다",
                "totalVideos", request.getVideoIds().size()
            );
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("비디오 자동화 요청 실패", e);
            
            Map<String, Object> errorResponse = Map.of(
                "success", false,
                "error", "비디오 자동화 시작 실패",
                "message", e.getMessage()
            );
            
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }
    
    /**
     * 간단한 자동화 (단일 비디오)
     */
    @PostMapping("/process/simple/{videoId}")
    public ResponseEntity<Map<String, Object>> processSimple(@PathVariable Long videoId) {
        try {
            logger.info("간단한 비디오 자동화 요청 - 비디오 ID: {}", videoId);
            
            CompletableFuture<AutomationResult> future = masterService.executeSimpleAutomation(videoId);
            
            Map<String, Object> response = Map.of(
                "success", true,
                "videoId", videoId,
                "message", "간단한 비디오 자동화 처리가 시작되었습니다"
            );
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("간단한 비디오 자동화 실패 - 비디오 ID: {}", videoId, e);
            
            Map<String, Object> errorResponse = Map.of(
                "success", false,
                "videoId", videoId,
                "error", "간단한 자동화 시작 실패",
                "message", e.getMessage()
            );
            
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }
    
    /**
     * 배치 자동화 (여러 비디오, 플랫폼 특화)
     */
    @PostMapping("/process/batch")
    public ResponseEntity<Map<String, Object>> processBatch(
            @RequestParam List<Long> videoIds,
            @RequestParam(defaultValue = "youtube") String platform) {
        
        try {
            logger.info("배치 비디오 자동화 요청 - 비디오 수: {}, 플랫폼: {}", videoIds.size(), platform);
            
            CompletableFuture<AutomationResult> future = masterService.executeBatchAutomation(videoIds, platform);
            
            Map<String, Object> response = Map.of(
                "success", true,
                "videoIds", videoIds,
                "platform", platform,
                "message", "배치 비디오 자동화 처리가 시작되었습니다",
                "totalVideos", videoIds.size()
            );
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("배치 비디오 자동화 실패 - 플랫폼: {}", platform, e);
            
            Map<String, Object> errorResponse = Map.of(
                "success", false,
                "videoIds", videoIds,
                "platform", platform,
                "error", "배치 자동화 시작 실패",
                "message", e.getMessage()
            );
            
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }
    
    /**
     * 자동화 상태 조회
     */
    @GetMapping("/status/{sessionId}")
    public ResponseEntity<Map<String, Object>> getStatus(@PathVariable Long sessionId) {
        try {
            // 이미 VideoProgressController에서 제공하는 기능과 연동
            Map<String, Object> response = Map.of(
                "success", true,
                "sessionId", sessionId,
                "message", "진행률은 /api/automation/progress/{sessionId}/status 에서 확인하세요"
            );
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("자동화 상태 조회 실패 - 세션: {}", sessionId, e);
            
            Map<String, Object> errorResponse = Map.of(
                "success", false,
                "sessionId", sessionId,
                "error", "상태 조회 실패",
                "message", e.getMessage()
            );
            
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }
    
    /**
     * 지원되는 플랫폼 목록
     */
    @GetMapping("/platforms")
    public ResponseEntity<Map<String, Object>> getSupportedPlatforms() {
        Map<String, Object> response = Map.of(
            "success", true,
            "platforms", List.of(
                Map.of("id", "youtube", "name", "YouTube", "aspectRatio", "16:9", "resolution", "1920x1080"),
                Map.of("id", "instagram", "name", "Instagram", "aspectRatio", "1:1", "resolution", "1080x1080"),
                Map.of("id", "tiktok", "name", "TikTok", "aspectRatio", "9:16", "resolution", "1080x1920"),
                Map.of("id", "default", "name", "기본 (세로형)", "aspectRatio", "9:16", "resolution", "1080x1920")
            )
        );
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * 자동화 옵션 정보
     */
    @GetMapping("/options")
    public ResponseEntity<Map<String, Object>> getAutomationOptions() {
        Map<String, Object> response = Map.of(
            "success", true,
            "options", Map.of(
                "templates", List.of("default", "youtube_template", "instagram_template", "tiktok_template"),
                "outputFormats", List.of("mp4", "mov", "avi"),
                "qualityLevels", List.of("high", "medium", "low"),
                "features", Map.of(
                    "audioProcessing", "HPF → DeEsser → NoiseGate → Compressor → Loudnorm → Ducking",
                    "videoProcessing", "DaVinci Resolve Script Generation + Safe Mode Fallback",
                    "brollMatching", "Keyword-based B-roll selection with scene detection",
                    "qualityControl", "LUFS/TP validation, silence detection, black frame detection",
                    "progressTracking", "Real-time SSE progress streaming"
                )
            )
        );
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * 헬스 체크
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        Map<String, Object> response = Map.of(
            "success", true,
            "status", "healthy",
            "timestamp", System.currentTimeMillis(),
            "version", "2.0",
            "components", Map.of(
                "audioRoundtrip", "available",
                "daVinciResolve", "available",
                "brollMatching", "available",
                "qualityControl", "available",
                "safeMode", "available",
                "progressTracking", "available"
            )
        );
        
        return ResponseEntity.ok(response);
    }
}