package com.project.modules.automation.adapter.web;

import com.project.modules.automation.app.services.IntegratedWorkflowService;
import com.project.modules.automation.adapter.persistence.*;
import com.project.shared.dto.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/automation/workflow")
public class IntegratedWorkflowController {
    
    private static final Logger log = LoggerFactory.getLogger(IntegratedWorkflowController.class);
    
    private final IntegratedWorkflowService workflowService;
    private final ScriptTemplateJpaRepository scriptTemplateRepo;
    private final TtsTemplateJpaRepository ttsTemplateRepo;
    private final VideoTemplateJpaRepository videoTemplateRepo;
    private final RedditPostJpaRepository postRepo;
    // SimpleBookmarkService 제거 - IntegratedWorkflowService에서 통합 처리
    
    public IntegratedWorkflowController(
            IntegratedWorkflowService workflowService,
            ScriptTemplateJpaRepository scriptTemplateRepo,
            TtsTemplateJpaRepository ttsTemplateRepo,
            VideoTemplateJpaRepository videoTemplateRepo,
            RedditPostJpaRepository postRepo) {
        this.workflowService = workflowService;
        this.scriptTemplateRepo = scriptTemplateRepo;
        this.ttsTemplateRepo = ttsTemplateRepo;
        this.videoTemplateRepo = videoTemplateRepo;
        this.postRepo = postRepo;
    }
    
    // === 북마크/찜하기 API ===
    
    @PostMapping("/bookmarks")
    public ApiResponse<Object> addBookmark(@RequestBody Map<String, Object> request, HttpServletRequest httpRequest) {
        System.out.println("🎯🎯🎯 찜하기 컨트롤러 호출됨!!! 🎯🎯🎯");
        log.info("=== IntegratedWorkflowController.addBookmark 시작 ===");
        log.info("HTTP Method: {}", httpRequest.getMethod());
        log.info("Request URI: {}", httpRequest.getRequestURI());
        log.info("Content-Type: {}", httpRequest.getContentType());
        log.info("Accept: {}", httpRequest.getHeader("Accept"));
        log.info("User-Agent: {}", httpRequest.getHeader("User-Agent"));
        log.info("모든 헤더:");
        httpRequest.getHeaderNames().asIterator().forEachRemaining(headerName -> {
            log.info("  {}: {}", headerName, httpRequest.getHeader(headerName));
        });
        log.info("Request Body: {}", request);
        
        try {
            System.out.println("🎯 간단 찜하기 요청 받음: " + request);
            log.info("요청 파라미터 파싱 시작");
            
            String userId = (String) request.get("userId");
            log.info("userId 파싱: {}", userId);
            
            Object postIdObj = request.get("postId");
            log.info("postId 원본: {} (타입: {})", postIdObj, postIdObj != null ? postIdObj.getClass().getSimpleName() : "null");
            Long postId = Long.valueOf(postIdObj.toString());
            log.info("postId 파싱: {}", postId);
            
            String notes = (String) request.get("notes");
            log.info("notes 파싱: {}", notes);
            
            String category = (String) request.get("category");
            log.info("category 파싱: {}", category);
            
            Integer priority = request.get("priority") != null ? 
                Integer.valueOf(request.get("priority").toString()) : 5;
            log.info("priority 파싱: {}", priority);
            
            log.info("IntegratedWorkflowService.addBookmark 호출 시작");
            Map<String, Object> result = workflowService.addBookmark(userId, postId, notes, category, priority);
            log.info("IntegratedWorkflowService.addBookmark 호출 완료 - 결과: {}", result);
            
            System.out.println("📤 간단 찜하기 결과: " + result);
            
            log.info("ApiResponse.of 호출 시작 - result: {}", result);
            ApiResponse<Object> response = ApiResponse.of(result);
            log.info("ApiResponse.of 호출 완료 - response: {}", response);
            log.info("=== IntegratedWorkflowController.addBookmark 성공 완료 ===");
            
            return response;
            
        } catch (NumberFormatException e) {
            log.error("NumberFormatException 발생: {}", e.getMessage(), e);
            System.err.println("❌ 잘못된 postId 형식: " + e.getMessage());
            ApiResponse<Object> errorResponse = ApiResponse.of(Map.of("success", false, "message", "잘못된 게시물 ID 형식입니다"));
            log.error("NumberFormatException 응답: {}", errorResponse);
            return errorResponse;
        } catch (Exception e) {
            log.error("일반 Exception 발생: {}", e.getMessage(), e);
            log.error("Exception 타입: {}", e.getClass().getSimpleName());
            log.error("Exception 스택 트레이스:", e);
            System.err.println("❌ 찜하기 컨트롤러 오류: " + e.getMessage());
            e.printStackTrace();
            ApiResponse<Object> errorResponse = ApiResponse.of(Map.of("success", false, "message", "북마크 추가 실패: " + e.getMessage()));
            log.error("Exception 응답: {}", errorResponse);
            log.error("=== IntegratedWorkflowController.addBookmark 오류 완료 ===");
            return errorResponse;
        }
    }
    
    @DeleteMapping("/bookmarks/{postId}")
    public ApiResponse<Object> removeBookmark(
            @PathVariable Long postId,
            @RequestParam String userId) {
        try {
            System.out.println("🗑️ 간단 찜하기 해제 요청: userId=" + userId + ", postId=" + postId);
            
            Map<String, Object> result = workflowService.removeBookmark(userId, postId);
            System.out.println("📤 간단 찜하기 해제 결과: " + result);
            
            return ApiResponse.of(result);
        } catch (Exception e) {
            System.err.println("❌ 찜하기 해제 컨트롤러 오류: " + e.getMessage());
            e.printStackTrace();
            return ApiResponse.of(Map.of("success", false, "message", "북마크 제거 실패: " + e.getMessage()));
        }
    }
    
    @GetMapping("/bookmarks")
    public ApiResponse<Object> getBookmarks(
            @RequestParam String userId,
            @RequestParam(required = false) String category) {
        try {
            System.out.println("📋 간단 북마크 목록 조회: userId=" + userId + ", category=" + category);
            
            Map<String, Object> result = workflowService.getBookmarks(userId, category);
            System.out.println("📤 간단 북마크 목록 결과: " + result.get("success") + ", 개수: " + 
                ((java.util.List<?>) result.getOrDefault("bookmarks", java.util.Collections.emptyList())).size());
            
            return ApiResponse.of(result);
        } catch (Exception e) {
            System.err.println("❌ 북마크 목록 조회 컨트롤러 오류: " + e.getMessage());
            e.printStackTrace();
            return ApiResponse.of(Map.of("success", false, "message", "북마크 목록 조회 실패: " + e.getMessage()));
        }
    }
    
    // === 작업 세션 API ===
    
    @PostMapping("/sessions")
    public ApiResponse<Object> createWorkflowSession(@RequestBody Map<String, Object> request) {
        try {
            System.out.println("🚀 Controller: 통합 작업 세션 생성 요청 받음");
            System.out.println("📋 요청 데이터: " + request);
            
            // 필수 파라미터 검증
            String userId = (String) request.getOrDefault("userId", "default");
            Object postIdObj = request.get("postId");
            
            if (postIdObj == null) {
                System.err.println("❌ postId가 누락됨");
                return ApiResponse.of(Map.of("success", false, "message", "postId는 필수입니다"));
            }
            
            Long postId;
            try {
                postId = Long.valueOf(postIdObj.toString());
            } catch (NumberFormatException e) {
                System.err.println("❌ 잘못된 postId 형식: " + postIdObj);
                return ApiResponse.of(Map.of("success", false, "message", "잘못된 postId 형식입니다"));
            }
            
            System.out.println("✅ Controller: 파라미터 검증 완료 - userId: " + userId + ", postId: " + postId);
            
            // 서비스 호출 전 추가 검증
            if (userId == null || userId.trim().isEmpty()) {
                System.err.println("❌ userId가 비어있음");
                return ApiResponse.of(Map.of("success", false, "message", "userId는 필수입니다"));
            }
            
            if (postId <= 0) {
                System.err.println("❌ 잘못된 postId 값: " + postId);
                return ApiResponse.of(Map.of("success", false, "message", "유효하지 않은 postId입니다"));
            }
            
            System.out.println("🔄 Controller: WorkflowService.createWorkflowSession 호출...");
            Map<String, Object> result = workflowService.createWorkflowSession(userId, postId);
            
            System.out.println("✅ Controller: 서비스 호출 완료 - success: " + result.get("success"));
            return ApiResponse.of(result);
            
        } catch (Exception e) {
            System.err.println("❌ Controller: 세션 생성 예외 발생: " + e.getMessage());
            e.printStackTrace();
            return ApiResponse.of(Map.of(
                "success", false, 
                "message", "세션 생성 실패: " + e.getMessage(),
                "error", e.getClass().getSimpleName()
            ));
        }
    }
    
    @GetMapping("/sessions/{sessionId}")
    public ApiResponse<Object> getWorkflowSession(
            @PathVariable Long sessionId,
            @RequestParam(defaultValue = "default") String userId) {
        Map<String, Object> result = workflowService.getWorkflowSession(userId, sessionId);
        return ApiResponse.of(result);
    }
    
    @PutMapping("/sessions/{sessionId}/script")
    public ApiResponse<Object> updateSessionScript(
            @PathVariable Long sessionId,
            @RequestBody Map<String, Object> request) {
        try {
            String userId = (String) request.getOrDefault("userId", "default");
            String scriptPrompt = (String) request.get("scriptPrompt");
            String generatedScript = (String) request.get("generatedScript");
            String scriptTemplateId = (String) request.get("scriptTemplateId");
            
            Map<String, Object> result = workflowService.updateSessionScript(
                userId, sessionId, scriptPrompt, generatedScript, scriptTemplateId);
            return ApiResponse.of(result);
        } catch (Exception e) {
            return ApiResponse.of(Map.of("success", false, "message", "대본 저장 실패: " + e.getMessage()));
        }
    }
    
    @PostMapping("/sessions/{sessionId}/process")
    public ApiResponse<Object> processWorkflowAutomation(
            @PathVariable Long sessionId,
            @RequestBody Map<String, Object> request) {
        try {
            String userId = (String) request.getOrDefault("userId", "default");
            String ttsTemplateId = (String) request.get("ttsTemplateId");
            String videoTemplateId = (String) request.get("videoTemplateId");
            
            // 비동기 처리 시작
            CompletableFuture<Map<String, Object>> future = workflowService.processWorkflowAutomation(
                userId, sessionId, ttsTemplateId, videoTemplateId);
            
            return ApiResponse.of(Map.of(
                "success", true,
                "message", "자동화 처리가 시작되었습니다",
                "sessionId", sessionId
            ));
        } catch (Exception e) {
            return ApiResponse.of(Map.of("success", false, "message", "자동화 처리 시작 실패: " + e.getMessage()));
        }
    }

    @PostMapping("/sessions/{sessionId}/process-tts-only")
    public ApiResponse<Object> processTtsOnly(
            @PathVariable Long sessionId,
            @RequestBody Map<String, Object> request) {
        try {
            String userId = (String) request.getOrDefault("userId", "default");
            String ttsTemplateId = (String) request.get("ttsTemplateId");

            CompletableFuture<Map<String, Object>> future = workflowService.processTtsOnly(userId, sessionId, ttsTemplateId);
            return ApiResponse.of(Map.of(
                "success", true,
                "message", "TTS만 처리를 시작했습니다",
                "sessionId", sessionId
            ));
        } catch (Exception e) {
            return ApiResponse.of(Map.of("success", false, "message", "TTS 처리 시작 실패: " + e.getMessage()));
        }
    }

    @PostMapping("/sessions/{sessionId}/process-video-only")
    public ApiResponse<Object> processVideoOnly(
            @PathVariable Long sessionId,
            @RequestBody Map<String, Object> request) {
        try {
            String userId = (String) request.getOrDefault("userId", "default");
            String videoTemplateId = (String) request.get("videoTemplateId");

            CompletableFuture<Map<String, Object>> future = workflowService.processVideoOnly(userId, sessionId, videoTemplateId);
            return ApiResponse.of(Map.of(
                "success", true,
                "message", "영상 편집만 처리를 시작했습니다",
                "sessionId", sessionId
            ));
        } catch (Exception e) {
            return ApiResponse.of(Map.of("success", false, "message", "영상 편집 처리 시작 실패: " + e.getMessage()));
        }
    }
    
    @GetMapping("/sessions")
    public ApiResponse<Object> getUserWorkflowSessions(
            @RequestParam(defaultValue = "default") String userId) {
        Map<String, Object> result = workflowService.getUserWorkflowSessions(userId);
        return ApiResponse.of(result);
    }
    
    // === 템플릿 관리 API ===
    
    @PostMapping("/templates/script")
    public ApiResponse<Object> createScriptTemplate(@RequestBody Map<String, Object> request) {
        try {
            ScriptTemplateEntity template = new ScriptTemplateEntity();
            template.setName((String) request.get("name"));
            template.setDescription((String) request.get("description"));
            template.setGuidance((String) request.get("guidance"));
            template.setStyle((String) request.get("style"));
            template.setLength((String) request.get("length"));
            template.setTargetAudience((String) request.get("targetAudience"));
            template.setCreatedAt(java.time.Instant.now());
            
            template = scriptTemplateRepo.save(template);
            
            return ApiResponse.of(Map.of(
                "success", true,
                "message", "스크립트 템플릿 생성 완료",
                "template", template
            ));
        } catch (Exception e) {
            return ApiResponse.of(Map.of("success", false, "message", "템플릿 생성 실패: " + e.getMessage()));
        }
    }
    
    @PutMapping("/templates/script/{templateId}")
    public ApiResponse<Object> updateScriptTemplate(
            @PathVariable Long templateId, 
            @RequestBody Map<String, Object> request) {
        try {
            var templateOpt = scriptTemplateRepo.findById(templateId);
            if (!templateOpt.isPresent()) {
                return ApiResponse.of(Map.of("success", false, "message", "존재하지 않는 템플릿입니다"));
            }
            
            ScriptTemplateEntity template = templateOpt.get();
            template.setName((String) request.get("name"));
            template.setDescription((String) request.get("description"));
            template.setGuidance((String) request.get("guidance"));
            template.setStyle((String) request.get("style"));
            template.setLength((String) request.get("length"));
            template.setTargetAudience((String) request.get("targetAudience"));
            template.setUpdatedAt(java.time.Instant.now());
            
            template = scriptTemplateRepo.save(template);
            
            return ApiResponse.of(Map.of(
                "success", true,
                "message", "스크립트 템플릿 수정 완료",
                "template", template
            ));
        } catch (Exception e) {
            return ApiResponse.of(Map.of("success", false, "message", "템플릿 수정 실패: " + e.getMessage()));
        }
    }
    
    @DeleteMapping("/templates/script/{templateId}")
    public ApiResponse<Object> deleteScriptTemplate(@PathVariable Long templateId) {
        try {
            var templateOpt = scriptTemplateRepo.findById(templateId);
            if (!templateOpt.isPresent()) {
                return ApiResponse.of(Map.of("success", false, "message", "존재하지 않는 템플릿입니다"));
            }
            
            scriptTemplateRepo.deleteById(templateId);
            
            return ApiResponse.of(Map.of(
                "success", true,
                "message", "스크립트 템플릿 삭제 완료"
            ));
        } catch (Exception e) {
            return ApiResponse.of(Map.of("success", false, "message", "템플릿 삭제 실패: " + e.getMessage()));
        }
    }
    
    @GetMapping("/templates/script")
    public ApiResponse<Object> getScriptTemplates() {
        try {
            List<ScriptTemplateEntity> templates = scriptTemplateRepo.findAll();
            return ApiResponse.of(Map.of(
                "success", true,
                "templates", templates
            ));
        } catch (Exception e) {
            return ApiResponse.of(Map.of("success", false, "message", "스크립트 템플릿 조회 실패: " + e.getMessage()));
        }
    }
    
    @GetMapping("/templates/tts")
    public ApiResponse<Object> getTtsTemplates() {
        try {
            List<TtsTemplateEntity> templates = ttsTemplateRepo.findAll();
            return ApiResponse.of(Map.of(
                "success", true,
                "templates", templates
            ));
        } catch (Exception e) {
            return ApiResponse.of(Map.of("success", false, "message", "TTS 템플릿 조회 실패: " + e.getMessage()));
        }
    }
    
    @GetMapping("/templates/video")
    public ApiResponse<Object> getVideoTemplates() {
        try {
            List<VideoTemplateEntity> templates = videoTemplateRepo.findAll();
            
            // 상세 디버깅 로그
            log.info("=== VideoTemplate 디버깅 시작 ===");
            log.info("데이터베이스에서 조회된 VideoTemplate 개수: {}", templates.size());
            
            for (int i = 0; i < templates.size(); i++) {
                VideoTemplateEntity template = templates.get(i);
                log.info("Template[{}]: id={}, name='{}', updatedAt={}", 
                    i, template.getId(), template.getName(), template.getUpdatedAt());
            }
            
            // null name 필터링 및 중복 제거
            List<VideoTemplateEntity> distinctTemplates = templates.stream()
                .filter(template -> {
                    if (template.getName() == null || template.getName().trim().isEmpty()) {
                        log.warn("VideoTemplate에 빈 name 발견: id={}, name='{}'", template.getId(), template.getName());
                        return false; // null이나 빈 name은 제외
                    }
                    return true;
                })
                .collect(java.util.stream.Collectors.toMap(
                    VideoTemplateEntity::getName,
                    template -> template,
                    (existing, replacement) -> {
                        // 중복 발견 시 로그 출력 및 최신 것 선택
                        log.warn("중복된 VideoTemplate 발견: name='{}', existing_id={}, replacement_id={}", 
                                existing.getName(), existing.getId(), replacement.getId());
                        return existing.getUpdatedAt().isAfter(replacement.getUpdatedAt()) ? existing : replacement;
                    }
                ))
                .values()
                .stream()
                .collect(java.util.stream.Collectors.toList());
            
            log.info("중복 제거 후 VideoTemplate 개수: {}", distinctTemplates.size());
            log.info("=== VideoTemplate 디버깅 완료 ===");
            
            return ApiResponse.of(Map.of(
                "success", true,
                "templates", distinctTemplates
            ));
        } catch (Exception e) {
            log.error("비디오 템플릿 조회 실패", e);
            return ApiResponse.of(Map.of("success", false, "message", "비디오 템플릿 조회 실패: " + e.getMessage()));
        }
    }
    
    @GetMapping("/templates/script/{templateId}/prompt")
    public ApiResponse<Object> generateScriptPrompt(
            @PathVariable Long templateId,
            @RequestParam Long postId) {
        try {
            // 템플릿 조회
            var templateOpt = scriptTemplateRepo.findById(templateId);
            if (!templateOpt.isPresent()) {
                return ApiResponse.of(Map.of("success", false, "message", "존재하지 않는 템플릿입니다"));
            }
            
            ScriptTemplateEntity template = templateOpt.get();
            
            // 기본 프롬프트 생성 (실제로는 템플릿의 guidance와 postId의 콘텐츠를 조합)
            String prompt = generatePromptFromTemplate(template, postId);
            
            return ApiResponse.of(Map.of(
                "success", true,
                "templateId", templateId,
                "templateName", template.getName(),
                "prompt", prompt,
                "guidance", template.getGuidance()
            ));
        } catch (Exception e) {
            return ApiResponse.of(Map.of("success", false, "message", "프롬프트 생성 실패: " + e.getMessage()));
        }
    }
    
    // === 관리 및 테스트 API ===
    
    @PostMapping("/test/bookmark-file-operations/{postId}")
    public ApiResponse<Object> testBookmarkFileOperations(
            @PathVariable Long postId,
            @RequestParam String userId,
            @RequestParam String operation) {
        try {
            System.out.println("🧪 테스트 요청: 파일 작업 - postId=" + postId + ", userId=" + userId + ", operation=" + operation);
            
            if (!"move".equals(operation) && !"restore".equals(operation)) {
                return ApiResponse.of(Map.of("success", false, "message", "operation은 'move' 또는 'restore'여야 합니다"));
            }
            
            // 게시물 조회
            var postOpt = postRepo.findById(postId);
            if (!postOpt.isPresent()) {
                return ApiResponse.of(Map.of("success", false, "message", "게시물을 찾을 수 없습니다"));
            }
            
            var post = postOpt.get();
            
            // SimpleBookmarkService를 통해 파일 작업 수행
            Map<String, Object> result;
            if ("move".equals(operation)) {
                System.out.println("🔄 파일 찜하기 폴더로 이동 테스트");
                // moveFilesToBookmarkFolder는 private이므로 addBookmark 과정에서 테스트해야 함
                result = workflowService.addBookmark(userId, postId, "테스트", "Test", 5);
            } else {
                System.out.println("🔄 파일 원래 폴더로 복원 테스트");
                // removeBookmark를 통해 파일 복원 테스트
                result = workflowService.removeBookmark(userId, postId);
            }
            
            return ApiResponse.of(Map.of(
                "success", result.get("success"),
                "message", "파일 작업 테스트 결과: " + result.get("message"),
                "operation", operation,
                "result", result
            ));
            
        } catch (Exception e) {
            log.error("파일 작업 테스트 실패", e);
            return ApiResponse.of(Map.of("success", false, "message", "테스트 실패: " + e.getMessage()));
        }
    }
    
    // === 디버깅 & 관리 API ===
    
    @PostMapping("/debug/session-cleanup/{postId}")
    public ApiResponse<Object> debugSessionCleanup(
            @PathVariable Long postId,
            @RequestParam String userId) {
        try {
            System.out.println("🐛 디버그: 세션 정리 요청 - userId: " + userId + ", postId: " + postId);
            
            // 현재 상태 조회 (getBookmarks로 체크)
            Map<String, Object> bookmarkResult = workflowService.getBookmarks(userId, null);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> bookmarks = (List<Map<String, Object>>) bookmarkResult.getOrDefault("bookmarks", java.util.Collections.emptyList());
            boolean isBookmarked = bookmarks.stream().anyMatch(b -> postId.equals(b.get("postId")));
            var sessions = workflowService.getUserWorkflowSessions(userId);
            
            // 강제 세션 정리 실행
            var cleanupResult = workflowService.debugCleanupSessions(userId, postId);
            
            return ApiResponse.of(Map.of(
                "success", true,
                "message", "디버그 세션 정리 완료",
                "isBookmarked", isBookmarked,
                "cleanupResult", cleanupResult,
                "userSessions", sessions
            ));
            
        } catch (Exception e) {
            log.error("디버그 세션 정리 실패", e);
            return ApiResponse.of(Map.of("success", false, "message", "디버그 실패: " + e.getMessage()));
        }
    }
    
    @GetMapping("/debug/session-status/{postId}")
    public ApiResponse<Object> debugSessionStatus(
            @PathVariable Long postId,
            @RequestParam String userId) {
        try {
            System.out.println("🐛 디버그: 세션 상태 조회 - userId: " + userId + ", postId: " + postId);
            
            // 북마크 상태 확인
            Map<String, Object> bookmarkResult = workflowService.getBookmarks(userId, null);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> bookmarks = (List<Map<String, Object>>) bookmarkResult.getOrDefault("bookmarks", java.util.Collections.emptyList());
            boolean isBookmarked = bookmarks.stream().anyMatch(b -> postId.equals(b.get("postId")));
            
            // 모든 관련 세션 조회
            var debugInfo = workflowService.debugGetSessionInfo(userId, postId);
            
            return ApiResponse.of(Map.of(
                "success", true,
                "userId", userId,
                "postId", postId,
                "isBookmarked", isBookmarked,
                "debugInfo", debugInfo
            ));
            
        } catch (Exception e) {
            log.error("디버그 세션 상태 조회 실패", e);
            return ApiResponse.of(Map.of("success", false, "message", "디버그 조회 실패: " + e.getMessage()));
        }
    }
    
    // === 관리 API ===
    
    @PostMapping("/admin/cleanup-video-templates")
    public ApiResponse<Object> cleanupVideoTemplates() {
        try {
            System.out.println("🔧 관리자 요청: VideoTemplate 중복 정리");
            
            // VideoTemplateService에서 중복 정리 실행
            var videoTemplateService = new com.project.modules.automation.app.services.VideoTemplateService(
                videoTemplateRepo, 
                new com.fasterxml.jackson.databind.ObjectMapper(),
                null // TemplateConfig는 정리 작업에 필요하지 않음
            );
            
            videoTemplateService.cleanupDuplicateTemplates();
            
            return ApiResponse.of(Map.of(
                "success", true,
                "message", "VideoTemplate 중복 정리가 완료되었습니다"
            ));
        } catch (Exception e) {
            log.error("VideoTemplate 중복 정리 실패", e);
            return ApiResponse.of(Map.of("success", false, "message", "중복 정리 실패: " + e.getMessage()));
        }
    }
    
    // === 유틸리티 API ===
    
    @GetMapping("/status/{sessionId}")
    public ApiResponse<Object> getSessionStatus(
            @PathVariable Long sessionId,
            @RequestParam(defaultValue = "default") String userId) {
        Map<String, Object> result = workflowService.getWorkflowSession(userId, sessionId);
        
        if ((Boolean) result.get("success")) {
            @SuppressWarnings("unchecked")
            Map<String, Object> session = (Map<String, Object>) result.get("session");
            return ApiResponse.of(Map.of(
                "success", true,
                "sessionId", sessionId,
                "status", session.get("status"),
                "processingLog", session.get("processingLog"),
                "errorMessage", session.get("errorMessage"),
                "updatedAt", session.get("updatedAt")
            ));
        } else {
            return ApiResponse.of(result);
        }
    }
    
    // === 헬퍼 메서드 ===
    
    private String generatePromptFromTemplate(ScriptTemplateEntity template, Long postId) {
        // 기본 프롬프트 구조 생성
        StringBuilder prompt = new StringBuilder();
        
        prompt.append("=== GPT 프롬프트 ===\n\n");
        
        if (template.getGuidance() != null) {
            prompt.append("### 지침\n");
            prompt.append(template.getGuidance()).append("\n\n");
        }
        
        prompt.append("### 스타일 요구사항\n");
        prompt.append("- 스타일: ").append(template.getStyle() != null ? template.getStyle() : "일반").append("\n");
        prompt.append("- 길이: ").append(template.getLength() != null ? template.getLength() : "중간").append("\n");
        prompt.append("- 타겟 오디언스: ").append(template.getTargetAudience() != null ? template.getTargetAudience() : "일반").append("\n\n");
        
        prompt.append("### 콘텐츠\n");
        prompt.append("위 지침에 따라 다음 Reddit 콘텐츠를 기반으로 대본을 작성해주세요:\n\n");
        prompt.append("[여기에 Reddit 콘텐츠가 자동으로 삽입됩니다]\n\n");
        
        prompt.append("### 출력 형식\n");
        prompt.append("- 시간별 내레이션 형식으로 작성\n");
        prompt.append("- 각 섹션은 [시간] 내용 형태로 구성\n");
        prompt.append("- 자막용으로 적합한 짧은 문장 사용\n");
        
        return prompt.toString();
    }
}
