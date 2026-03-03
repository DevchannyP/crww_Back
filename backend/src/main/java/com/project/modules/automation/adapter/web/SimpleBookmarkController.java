package com.project.modules.automation.adapter.web;

import com.project.modules.automation.app.services.IntegratedWorkflowService;
import com.project.modules.automation.adapter.persistence.BookmarkJpaRepository;
import com.project.shared.dto.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * 강화된 찜하기 API 컨트롤러 - IntegratedWorkflowService 기반
 * 
 * 개선사항:
 * - 완벽한 파일 이동/복원 기능
 * - 트랜잭션 기반 원자성 보장
 * - 강력한 에러 처리 및 롤백
 */
@RestController
@RequestMapping("/api/bookmarks")
public class SimpleBookmarkController {
    
    private static final Logger log = LoggerFactory.getLogger(SimpleBookmarkController.class);
    
    private final IntegratedWorkflowService workflowService;
    private final BookmarkJpaRepository bookmarkRepo;
    
    public SimpleBookmarkController(IntegratedWorkflowService workflowService, BookmarkJpaRepository bookmarkRepo) {
        this.workflowService = workflowService;
        this.bookmarkRepo = bookmarkRepo;
    }
    
    /**
     * 찜하기 추가
     */
    @PostMapping
    public ApiResponse<Map<String, Object>> addBookmark(@RequestBody Map<String, Object> request, HttpServletRequest httpRequest) {
        log.info("=== 찜하기 추가 요청 시작 ===");
        log.info("HTTP Method: {}", httpRequest.getMethod());
        log.info("Request URI: {}", httpRequest.getRequestURI());
        log.info("Content-Type: {}", httpRequest.getContentType());
        log.info("Accept: {}", httpRequest.getHeader("Accept"));
        log.info("User-Agent: {}", httpRequest.getHeader("User-Agent"));
        log.info("Request Body: {}", request);
        
        try {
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
            
            log.info("서비스 호출 시작 - userId: {}, postId: {}, notes: {}, category: {}, priority: {}", 
                    userId, postId, notes, category, priority);
            
            Map<String, Object> result = workflowService.addBookmark(userId, postId, notes, category, priority);
            log.info("서비스 호출 완료 - 결과: {}", result);
            
            ApiResponse<Map<String, Object>> response = ApiResponse.of(result);
            log.info("응답 생성 완료: {}", response);
            log.info("=== 찜하기 추가 요청 성공 완료 ===");
            
            return response;
            
        } catch (NumberFormatException e) {
            log.error("NumberFormatException 발생: {}", e.getMessage(), e);
            ApiResponse<Map<String, Object>> errorResponse = ApiResponse.of(Map.of("success", false, "message", "잘못된 게시물 ID 형식입니다"));
            log.error("NumberFormatException 응답: {}", errorResponse);
            return errorResponse;
        } catch (Exception e) {
            log.error("일반 Exception 발생: {}", e.getMessage(), e);
            log.error("Exception 타입: {}", e.getClass().getSimpleName());
            log.error("Exception 스택 트레이스:", e);
            ApiResponse<Map<String, Object>> errorResponse = ApiResponse.of(Map.of("success", false, "message", "찜하기 처리 중 오류가 발생했습니다: " + e.getMessage()));
            log.error("Exception 응답: {}", errorResponse);
            log.error("=== 찜하기 추가 요청 오류 완료 ===");
            return errorResponse;
        }
    }
    
    /**
     * 찜하기 해제
     */
    @DeleteMapping("/{postId}")
    public ApiResponse<Map<String, Object>> removeBookmark(
            @PathVariable Long postId,
            @RequestParam String userId) {
        try {
            Map<String, Object> result = workflowService.removeBookmark(userId, postId);
            return ApiResponse.of(result);
            
        } catch (Exception e) {
            return ApiResponse.of(Map.of("success", false, "message", "찜하기 해제 중 오류가 발생했습니다: " + e.getMessage()));
        }
    }
    
    /**
     * 찜하기 목록 조회
     */
    @GetMapping
    public ApiResponse<Map<String, Object>> getBookmarks(
            @RequestParam String userId,
            @RequestParam(required = false) String category) {
        try {
            Map<String, Object> result = workflowService.getBookmarks(userId, category);
            return ApiResponse.of(result);
            
        } catch (Exception e) {
            return ApiResponse.of(Map.of("success", false, "message", "찜하기 목록 조회 중 오류가 발생했습니다: " + e.getMessage()));
        }
    }
    
    /**
     * 찜하기 상태 확인
     */
    @GetMapping("/status")
    public ApiResponse<Map<String, Object>> checkBookmarkStatus(
            @RequestParam String userId,
            @RequestParam Long postId) {
        try {
            boolean isBookmarked = bookmarkRepo.findByUserIdAndPostIdAndIsActiveTrue(userId, postId).isPresent();
            
            return ApiResponse.of(Map.of(
                "success", true,
                "isBookmarked", isBookmarked,
                "userId", userId,
                "postId", postId
            ));
            
        } catch (Exception e) {
            return ApiResponse.of(Map.of("success", false, "message", "찜하기 상태 확인 중 오류가 발생했습니다: " + e.getMessage()));
        }
    }
}