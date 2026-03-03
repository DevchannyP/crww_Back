package com.project.modules.automation.app.services;

import com.project.modules.automation.adapter.persistence.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.nio.file.Paths;

/**
 * 간단하고 안정적인 찜하기 서비스 (DB 저장 + 파일 이동)
 */
@Service
@Transactional
public class SimpleBookmarkService {
    
    private static final Logger log = LoggerFactory.getLogger(SimpleBookmarkService.class);
    
    private final BookmarkJpaRepository bookmarkRepo;
    private final RedditPostJpaRepository postRepo;
    private final FileManagementService fileManagementService;
    private final AutomationConfigService configService;
    
    public SimpleBookmarkService(
            BookmarkJpaRepository bookmarkRepo,
            RedditPostJpaRepository postRepo,
            FileManagementService fileManagementService,
            AutomationConfigService configService) {
        this.bookmarkRepo = bookmarkRepo;
        this.postRepo = postRepo;
        this.fileManagementService = fileManagementService;
        this.configService = configService;
        log.info("SimpleBookmarkService 초기화 완료 (파일 이동 지원)");
    }
    
    /**
     * 찜하기 추가 (단순 DB 저장)
     */
    @Transactional
    public Map<String, Object> addBookmark(String userId, Long postId, String notes, String category, Integer priority) {
        log.info("=== SimpleBookmarkService.addBookmark 시작 ===");
        log.info("입력 파라미터 - userId: {}, postId: {}, notes: {}, category: {}, priority: {}", 
                userId, postId, notes, category, priority);
        
        try {
            log.info("입력 검증 시작");
            
            // 입력 검증
            if (userId == null || userId.trim().isEmpty()) {
                log.warn("userId 검증 실패: userId가 null이거나 빈 문자열");
                return createErrorResponse("userId는 필수입니다");
            }
            log.info("userId 검증 성공: {}", userId);
            
            if (postId == null || postId <= 0) {
                log.warn("postId 검증 실패: postId={}", postId);
                return createErrorResponse("유효하지 않은 게시물 ID입니다");
            }
            log.info("postId 검증 성공: {}", postId);
            
            // 게시물 존재 확인
            log.info("게시물 존재 확인 시작 - postId: {}", postId);
            Optional<RedditPostEntity> postOpt = postRepo.findById(postId);
            log.info("게시물 조회 결과: {}", postOpt.isPresent() ? "존재함" : "존재하지 않음");
            
            if (!postOpt.isPresent()) {
                log.warn("게시물 존재하지 않음 - postId: {}", postId);
                return createErrorResponse("존재하지 않는 게시물입니다 (ID: " + postId + ")");
            }
            
            RedditPostEntity post = postOpt.get();
            log.info("게시물 정보: id={}, title={}, subreddit={}", post.getId(), post.getTitle(), post.getSubreddit());
            
            // 중복 확인 (active 북마크만)
            log.info("활성 북마크 중복 확인 시작 - userId: {}, postId: {}", userId, postId);
            Optional<BookmarkEntity> existing = bookmarkRepo.findByUserIdAndPostIdAndIsActiveTrue(userId, postId);
            log.info("활성 북마크 조회 결과: {}", existing.isPresent() ? "이미 존재함" : "존재하지 않음");
            
            if (existing.isPresent()) {
                log.warn("이미 활성 북마크 존재 - userId: {}, postId: {}", userId, postId);
                return createErrorResponse("이미 찜한 콘텐츠입니다");
            }
            
            // 비활성화된 북마크가 있으면 재활성화
            log.info("비활성 북마크 확인 시작 - userId: {}, postId: {}", userId, postId);
            Optional<BookmarkEntity> inactiveBookmark = bookmarkRepo.findByUserIdAndPostId(userId, postId);
            log.info("비활성 북마크 조회 결과: {}", inactiveBookmark.isPresent() ? "존재함" : "존재하지 않음");
            
            BookmarkEntity bookmark;
            
            if (inactiveBookmark.isPresent() && !inactiveBookmark.get().getIsActive()) {
                log.info("기존 비활성 북마크 재활성화 - bookmarkId: {}", inactiveBookmark.get().getId());
                // 기존 비활성 북마크 재활성화
                bookmark = inactiveBookmark.get();
                bookmark.setIsActive(true);
                bookmark.setNotes(notes != null ? notes : "");
                bookmark.setCategory(category != null ? category : "Others");
                bookmark.setPriority(priority != null ? priority : 5);
                bookmark.setUpdatedAt(Instant.now());
                log.info("비활성 북마크 재활성화 설정 완료");
            } else {
                log.info("새 북마크 생성 시작");
                // 새 북마크 생성
                bookmark = new BookmarkEntity(postId, userId);
                bookmark.setNotes(notes != null ? notes : "");
                bookmark.setCategory(category != null ? category : "Others");
                bookmark.setPriority(priority != null ? priority : 5);
                bookmark.setIsActive(true);
                bookmark.setCreatedAt(Instant.now());
                log.info("새 북마크 생성 완료");
            }
            
            log.info("북마크 저장 시작 - bookmark: userId={}, postId={}, isActive={}", 
                    bookmark.getUserId(), bookmark.getPostId(), bookmark.getIsActive());
            bookmark = bookmarkRepo.save(bookmark);
            log.info("북마크 저장 완료 - bookmarkId: {}", bookmark.getId());
            
            // 파일 이동 시도 (비동기적으로 처리하여 북마크 저장 성공을 방해하지 않음)
            String fileOperationMessage = "";
            try {
                log.info("찜하기 파일 이동 시작 - postId: {}", postId);
                Map<String, Object> fileResult = moveFilesToBookmarkFolder(post, userId, bookmark);
                if (fileResult != null && Boolean.TRUE.equals(fileResult.get("success"))) {
                    int movedCount = (Integer) fileResult.getOrDefault("movedCount", 0);
                    fileOperationMessage = movedCount > 0 ? 
                        String.format(" (파일 %d개 찜하기 폴더로 이동됨)", movedCount) : "";
                    log.info("찜하기 파일 이동 성공: {}", fileResult.get("message"));
                } else {
                    log.warn("찜하기 파일 이동 실패: {}", fileResult != null ? fileResult.get("message") : "null 결과");
                    fileOperationMessage = " (파일 이동 실패 - 북마크는 정상 저장됨)";
                }
            } catch (Exception fileEx) {
                log.warn("찜하기 파일 이동 중 예외 발생 (북마크 저장은 성공): {}", fileEx.getMessage());
                fileOperationMessage = " (파일 이동 실패 - 북마크는 정상 저장됨)";
            }
            
            log.info("응답 생성 시작");
            Map<String, Object> bookmarkMap = convertBookmarkToMap(bookmark, post);
            log.info("북마크 맵 변환 완료: {}", bookmarkMap);
            
            Map<String, Object> result = Map.of(
                "success", true,
                "message", "찜하기 완료" + fileOperationMessage,
                "bookmarkId", bookmark.getId(),
                "bookmark", bookmarkMap
            );
            log.info("응답 생성 완료: {}", result);
            log.info("=== SimpleBookmarkService.addBookmark 성공 완료 ===");
            
            return result;
            
        } catch (Exception e) {
            log.error("SimpleBookmarkService.addBookmark 실패", e);
            log.error("Exception 타입: {}", e.getClass().getSimpleName());
            log.error("Exception 메시지: {}", e.getMessage());
            log.error("Exception 스택 트레이스:", e);
            e.printStackTrace();
            Map<String, Object> errorResponse = createErrorResponse("찜하기 저장 실패: " + e.getMessage());
            log.error("에러 응답: {}", errorResponse);
            log.error("=== SimpleBookmarkService.addBookmark 오류 완료 ===");
            return errorResponse;
        }
    }
    
    /**
     * 찜하기 해제 (비활성화 + 파일 복원)
     */
    @Transactional
    public Map<String, Object> removeBookmark(String userId, Long postId) {
        log.info("=== SimpleBookmarkService.removeBookmark 시작 ===");
        log.info("입력 파라미터 - userId: {}, postId: {}", userId, postId);
        
        try {
            log.info("입력 검증 시작");
            if (userId == null || userId.trim().isEmpty()) {
                log.warn("userId 검증 실패: userId가 null이거나 빈 문자열");
                return createErrorResponse("userId는 필수입니다");
            }
            log.info("userId 검증 성공: {}", userId);
            
            log.info("활성 북마크 확인 시작 - userId: {}, postId: {}", userId, postId);
            Optional<BookmarkEntity> bookmark = bookmarkRepo.findByUserIdAndPostIdAndIsActiveTrue(userId, postId);
            log.info("활성 북마크 조회 결과: {}", bookmark.isPresent() ? "존재함" : "존재하지 않음");
            
            if (!bookmark.isPresent()) {
                log.warn("찜하지 않은 콘텐츠입니다 - userId: {}, postId: {}", userId, postId);
                return createErrorResponse("찜하지 않은 콘텐츠입니다");
            }
            
            BookmarkEntity entity = bookmark.get();
            log.info("북마크 정보: id={}, userId={}, postId={}", entity.getId(), entity.getUserId(), entity.getPostId());
            
            // 게시물 정보 조회 (파일 복원을 위해)
            log.info("게시물 정보 조회 시작 - postId: {}", postId);
            Optional<RedditPostEntity> postOpt = postRepo.findById(postId);
            if (!postOpt.isPresent()) {
                log.warn("게시물을 찾을 수 없음 - postId: {}", postId);
                return createErrorResponse("게시물을 찾을 수 없습니다");
            }
            
            RedditPostEntity post = postOpt.get();
            log.info("게시물 정보: id={}, title={}, subreddit={}", post.getId(), post.getTitle(), post.getSubreddit());
            
            // 북마크 비활성화
            log.info("북마크 비활성화 시작");
            entity.setIsActive(false);
            entity.setUpdatedAt(Instant.now());
            bookmarkRepo.save(entity);
            log.info("북마크 비활성화 완료 - bookmarkId: {}", entity.getId());
            
            // 파일 복원 시도 (비동기적으로 처리하여 북마크 해제 성공을 방해하지 않음)
            String fileOperationMessage = "";
            try {
                log.info("찜하기 해제 파일 복원 시작 - postId: {}", postId);
                Map<String, Object> fileResult = restoreFilesFromBookmarkFolder(entity, userId);
                if (fileResult != null && Boolean.TRUE.equals(fileResult.get("success"))) {
                    int restoredCount = (Integer) fileResult.getOrDefault("restoredCount", 0);
                    fileOperationMessage = restoredCount > 0 ? 
                        String.format(" (파일 %d개 원래 폴더로 복원됨)", restoredCount) : "";
                    log.info("찜하기 해제 파일 복원 성공: {}", fileResult.get("message"));
                } else {
                    log.warn("찜하기 해제 파일 복원 실패: {}", fileResult != null ? fileResult.get("message") : "null 결과");
                    fileOperationMessage = " (파일 복원 실패 - 북마크 해제는 정상 처리됨)";
                }
            } catch (Exception fileEx) {
                log.warn("찜하기 해제 파일 복원 중 예외 발생 (북마크 해제는 성공): {}", fileEx.getMessage());
                fileOperationMessage = " (파일 복원 실패 - 북마크 해제는 정상 처리됨)";
            }
            
            log.info("응답 생성 시작");
            Map<String, Object> result = Map.of(
                "success", true,
                "message", "찜하기 해제 완료" + fileOperationMessage,
                "bookmarkId", entity.getId()
            );
            log.info("응답 생성 완료: {}", result);
            log.info("=== SimpleBookmarkService.removeBookmark 성공 완료 ===");
            
            return result;
            
        } catch (Exception e) {
            log.error("SimpleBookmarkService.removeBookmark 실패", e);
            log.error("Exception 타입: {}", e.getClass().getSimpleName());
            log.error("Exception 메시지: {}", e.getMessage());
            log.error("Exception 스택 트레이스:", e);
            e.printStackTrace();
            Map<String, Object> errorResponse = createErrorResponse("찜하기 해제 실패: " + e.getMessage());
            log.error("에러 응답: {}", errorResponse);
            log.error("=== SimpleBookmarkService.removeBookmark 오류 완료 ===");
            return errorResponse;
        }
    }
    
    /**
     * 찜하기 목록 조회
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getBookmarks(String userId, String category) {
        try {
            if (userId == null || userId.trim().isEmpty()) {
                return createErrorResponse("userId는 필수입니다");
            }
            
            List<BookmarkEntity> bookmarks;
            
            if (category != null && !category.trim().isEmpty()) {
                bookmarks = bookmarkRepo.findByUserIdAndCategoryAndIsActiveTrueOrderByPriorityDescCreatedAtDesc(userId, category);
            } else {
                bookmarks = bookmarkRepo.findByUserIdAndIsActiveTrueOrderByPriorityDescCreatedAtDesc(userId);
            }
            
            List<Map<String, Object>> bookmarkList = new ArrayList<>();
            
            for (BookmarkEntity bookmark : bookmarks) {
                Optional<RedditPostEntity> post = postRepo.findById(bookmark.getPostId());
                if (post.isPresent()) {
                    bookmarkList.add(convertBookmarkToMap(bookmark, post.get()));
                }
            }
            
            // 사용 가능한 카테고리 목록
            Set<String> categoriesSet = bookmarks.stream()
                .filter(b -> b.getCategory() != null && !b.getCategory().trim().isEmpty())
                .map(BookmarkEntity::getCategory)
                .collect(java.util.stream.Collectors.toSet());
            
            List<String> categories = new ArrayList<>(categoriesSet);
            Collections.sort(categories);
            
            return Map.of(
                "success", true,
                "bookmarks", bookmarkList,
                "categories", categories,
                "total", bookmarkList.size()
            );
            
        } catch (Exception e) {
            e.printStackTrace();
            return createErrorResponse("찜하기 목록 조회 실패: " + e.getMessage());
        }
    }
    
    /**
     * 찜하기 상태 확인
     */
    @Transactional(readOnly = true)
    public boolean isBookmarked(String userId, Long postId) {
        if (userId == null || postId == null) {
            return false;
        }
        return bookmarkRepo.findByUserIdAndPostIdAndIsActiveTrue(userId, postId).isPresent();
    }
    
    // === 유틸리티 메서드 ===
    
    private Map<String, Object> createErrorResponse(String message) {
        return Map.of(
            "success", false,
            "message", message
        );
    }
    
    private Map<String, Object> convertBookmarkToMap(BookmarkEntity bookmark, RedditPostEntity post) {
        Map<String, Object> result = new HashMap<>();
        
        // 북마크 정보
        result.put("id", bookmark.getId());
        result.put("userId", bookmark.getUserId());
        result.put("postId", bookmark.getPostId());
        result.put("notes", bookmark.getNotes());
        result.put("category", bookmark.getCategory());
        result.put("priority", bookmark.getPriority());
        result.put("isActive", bookmark.getIsActive());
        result.put("createdAt", bookmark.getCreatedAt());
        result.put("updatedAt", bookmark.getUpdatedAt());
        
        // 게시물 정보
        Map<String, Object> postInfo = new HashMap<>();
        postInfo.put("id", post.getId());
        postInfo.put("title", post.getTitle());
        postInfo.put("subreddit", post.getSubreddit());
        postInfo.put("category", post.getCategory());
        postInfo.put("score", post.getScore());
        postInfo.put("numComments", post.getNumComments());
        postInfo.put("postUrl", post.getPostUrl());
        postInfo.put("hasVideo", post.getVideoUrl() != null || post.getDownloadPath() != null);
        postInfo.put("createdAt", post.getCreatedAt());
        
        result.put("post", postInfo);
        
        return result;
    }
    
    /**
     * 찜하기 해제 시 파일들을 원래 위치로 복원 (북마크 엔티티의 경로 정보 활용)
     */
    private Map<String, Object> restoreFilesFromBookmarkFolder(BookmarkEntity bookmark, String userId) {
        try {
            log.info("파일 복원 대상 북마크 확인 - bookmarkId: {}, originalPaths: {}, bookmarkPaths: {}", 
                    bookmark.getId(), bookmark.getOriginalPaths(), bookmark.getBookmarkPaths());
            
            Map<String, String> filesToRestore = new LinkedHashMap<>();
            
            // 북마크 엔티티에 저장된 경로 정보 활용 (더 정확함)
            if (bookmark.getOriginalPaths() != null && bookmark.getBookmarkPaths() != null) {
                String[] originalPaths = bookmark.getOriginalPaths().split(";");
                String[] bookmarkPaths = bookmark.getBookmarkPaths().split(";");
                
                if (originalPaths.length == bookmarkPaths.length) {
                    for (int i = 0; i < originalPaths.length; i++) {
                        if (!originalPaths[i].trim().isEmpty() && !bookmarkPaths[i].trim().isEmpty()) {
                            filesToRestore.put(bookmarkPaths[i].trim(), originalPaths[i].trim());
                            log.info("파일 복원 예정 (저장된 경로): {} -> {}", bookmarkPaths[i].trim(), originalPaths[i].trim());
                        }
                    }
                } else {
                    log.warn("원본 경로와 찜하기 경로 개수 불일치 - original: {}, bookmark: {}", 
                            originalPaths.length, bookmarkPaths.length);
                }
            }
            
            // 저장된 경로 정보가 없으면 게시물 정보를 기반으로 추론 시도 (fallback)
            if (filesToRestore.isEmpty()) {
                log.info("저장된 경로 정보 없음, 게시물 정보 기반 추론 시도 - postId: {}", bookmark.getPostId());
                Optional<RedditPostEntity> postOpt = postRepo.findById(bookmark.getPostId());
                
                if (postOpt.isPresent()) {
                    RedditPostEntity post = postOpt.get();
                    String bookmarkBaseDir = configService.getBookmarkBaseDir();
                    String postFolderName = String.format("post_%d_%s", post.getId(), 
                            post.getTitle().replaceAll("[^a-zA-Z0-9가-힣]", "_").substring(0, Math.min(30, post.getTitle().length())));
                    
                    // 추론 기반 복원
                    if (post.getDownloadPath() != null && !post.getDownloadPath().trim().isEmpty()) {
                        String originalPath = post.getDownloadPath().trim();
                        String fileName = originalPath.substring(Math.max(originalPath.lastIndexOf("/"), originalPath.lastIndexOf("\\")) + 1);
                        String bookmarkPath = bookmarkBaseDir + "/" + userId + "/bookmarks/" + postFolderName + "/" + fileName;
                        filesToRestore.put(bookmarkPath, originalPath);
                        log.info("비디오 파일 복원 예정 (추론): {} -> {}", bookmarkPath, originalPath);
                    }
                    
                    if (post.getTranscriptPath() != null && !post.getTranscriptPath().trim().isEmpty()) {
                        String originalPath = post.getTranscriptPath().trim();
                        String fileName = originalPath.substring(Math.max(originalPath.lastIndexOf("/"), originalPath.lastIndexOf("\\")) + 1);
                        String bookmarkPath = bookmarkBaseDir + "/" + userId + "/bookmarks/" + postFolderName + "/" + fileName;
                        filesToRestore.put(bookmarkPath, originalPath);
                        log.info("트랜스크립트 파일 복원 예정 (추론): {} -> {}", bookmarkPath, originalPath);
                    }
                    
                    if (post.getGptGeneratedScript() != null && !post.getGptGeneratedScript().trim().isEmpty()) {
                        String originalPath = post.getGptGeneratedScript().trim();
                        String fileName = originalPath.substring(Math.max(originalPath.lastIndexOf("/"), originalPath.lastIndexOf("\\")) + 1);
                        String bookmarkPath = bookmarkBaseDir + "/" + userId + "/bookmarks/" + postFolderName + "/" + fileName;
                        filesToRestore.put(bookmarkPath, originalPath);
                        log.info("GPT 스크립트 파일 복원 예정 (추론): {} -> {}", bookmarkPath, originalPath);
                    }
                }
            }
            
            if (filesToRestore.isEmpty()) {
                log.info("복원할 파일이 없음 - bookmarkId: {}", bookmark.getId());
                return Map.of(
                    "success", true,
                    "message", "복원할 파일이 없습니다",
                    "restoredCount", 0
                );
            }
            
            log.info("파일 복원 서비스 호출 - 총 {}개 파일", filesToRestore.size());
            Map<String, Object> restoreResult = fileManagementService.restoreFilesFromBookmarkFolder(filesToRestore, userId);
            log.info("파일 복원 서비스 결과: {}", restoreResult);
            
            // 파일 복원 성공 시 북마크 엔티티의 경로 정보 정리
            if (Boolean.TRUE.equals(restoreResult.get("success"))) {
                try {
                    bookmark.setOriginalPaths(null);
                    bookmark.setBookmarkPaths(null);
                    bookmarkRepo.save(bookmark);
                    log.info("북마크 경로 정보 정리 완료 - bookmarkId: {}", bookmark.getId());
                } catch (Exception cleanupEx) {
                    log.warn("북마크 경로 정보 정리 중 예외 (무시됨): {}", cleanupEx.getMessage());
                }
            }
            
            return restoreResult;
            
        } catch (Exception e) {
            log.error("파일 복원 중 예외 발생: {}", e.getMessage(), e);
            return Map.of(
                "success", false,
                "message", "파일 복원 중 오류 발생: " + e.getMessage(),
                "restoredCount", 0
            );
        }
    }
    
    /**
     * 게시물 관련 파일들을 찜하기 폴더로 이동 (경로 정보를 북마크에 저장)
     */
    private Map<String, Object> moveFilesToBookmarkFolder(RedditPostEntity post, String userId, BookmarkEntity bookmark) {
        try {
            log.info("파일 이동 대상 게시물 확인 - postId: {}, downloadPath: {}, transcriptPath: {}", 
                    post.getId(), post.getDownloadPath(), post.getTranscriptPath());
            
            Map<String, String> filesToMove = new LinkedHashMap<>();
            String bookmarkBaseDir = configService.getBookmarkBaseDir();
            String postFolderName = String.format("post_%d_%s", post.getId(), 
                    post.getTitle().replaceAll("[^a-zA-Z0-9가-힣]", "_").substring(0, Math.min(30, post.getTitle().length())));
            
            // 비디오 파일 이동 경로 설정
            if (post.getDownloadPath() != null && !post.getDownloadPath().trim().isEmpty()) {
                String sourcePath = post.getDownloadPath().trim();
                String fileName = sourcePath.substring(sourcePath.lastIndexOf("/") + 1);
                if (fileName.isEmpty()) fileName = sourcePath.substring(sourcePath.lastIndexOf("\\") + 1);
                String targetPath = bookmarkBaseDir + "/" + userId + "/bookmarks/" + postFolderName + "/" + fileName;
                filesToMove.put(sourcePath, targetPath);
                log.info("비디오 파일 이동 예정: {} -> {}", sourcePath, targetPath);
            }
            
            // 트랜스크립트 파일 이동 경로 설정
            if (post.getTranscriptPath() != null && !post.getTranscriptPath().trim().isEmpty()) {
                String sourcePath = post.getTranscriptPath().trim();
                String fileName = sourcePath.substring(sourcePath.lastIndexOf("/") + 1);
                if (fileName.isEmpty()) fileName = sourcePath.substring(sourcePath.lastIndexOf("\\") + 1);
                String targetPath = bookmarkBaseDir + "/" + userId + "/bookmarks/" + postFolderName + "/" + fileName;
                filesToMove.put(sourcePath, targetPath);
                log.info("트랜스크립트 파일 이동 예정: {} -> {}", sourcePath, targetPath);
            }
            
            // GPT 생성 스크립트 파일 이동 경로 설정
            if (post.getGptGeneratedScript() != null && !post.getGptGeneratedScript().trim().isEmpty()) {
                String sourcePath = post.getGptGeneratedScript().trim();
                String fileName = sourcePath.substring(sourcePath.lastIndexOf("/") + 1);
                if (fileName.isEmpty()) fileName = sourcePath.substring(sourcePath.lastIndexOf("\\") + 1);
                String targetPath = bookmarkBaseDir + "/" + userId + "/bookmarks/" + postFolderName + "/" + fileName;
                filesToMove.put(sourcePath, targetPath);
                log.info("GPT 스크립트 파일 이동 예정: {} -> {}", sourcePath, targetPath);
            }
            
            if (filesToMove.isEmpty()) {
                log.info("이동할 파일이 없음 - postId: {}", post.getId());
                return Map.of(
                    "success", true,
                    "message", "이동할 파일이 없습니다",
                    "movedCount", 0
                );
            }
            
            log.info("파일 이동 서비스 호출 - 총 {}개 파일", filesToMove.size());
            Map<String, Object> moveResult = fileManagementService.moveFilesSafelyForBookmark(filesToMove, userId);
            log.info("파일 이동 서비스 결과: {}", moveResult);
            
            // 파일 이동 성공 시 북마크 엔티티에 경로 정보 저장
            if (Boolean.TRUE.equals(moveResult.get("success")) && !filesToMove.isEmpty()) {
                try {
                    List<String> originalPathList = new ArrayList<>();
                    List<String> bookmarkPathList = new ArrayList<>();
                    
                    // 성공적으로 이동된 파일 경로만 저장
                    @SuppressWarnings("unchecked")
                    Map<String, String> movedPaths = (Map<String, String>) moveResult.get("movedPaths");
                    if (movedPaths != null) {
                        for (Map.Entry<String, String> entry : movedPaths.entrySet()) {
                            originalPathList.add(entry.getKey());      // 원본 경로
                            bookmarkPathList.add(entry.getValue());   // 이동된 경로
                        }
                    }
                    
                    if (!originalPathList.isEmpty()) {
                        bookmark.setOriginalPaths(String.join(";", originalPathList));
                        bookmark.setBookmarkPaths(String.join(";", bookmarkPathList));
                        bookmarkRepo.save(bookmark);
                        log.info("북마크 경로 정보 저장 완료 - bookmarkId: {}, 파일 개수: {}", 
                                bookmark.getId(), originalPathList.size());
                    }
                    
                } catch (Exception saveEx) {
                    log.warn("북마크 경로 정보 저장 중 예외 (무시됨): {}", saveEx.getMessage());
                }
            }
            
            return moveResult;
            
        } catch (Exception e) {
            log.error("파일 이동 중 예외 발생: {}", e.getMessage(), e);
            return Map.of(
                "success", false,
                "message", "파일 이동 중 오류 발생: " + e.getMessage(),
                "movedCount", 0
            );
        }
    }
}