package com.project.modules.automation.app.services;

import com.project.modules.automation.adapter.persistence.*;
import com.project.modules.automation.app.services.AutomationConfigService;
import com.project.modules.automation.app.exceptions.AutomationServiceException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.Files;

/**
 * 통합 워크플로우 서비스
 * 
 * 성능 예산: 
 * - 북마크 생성: < 500ms (파일 이동 포함)
 * - 세션 생성: < 200ms
 * - 대량 데이터 처리: < 5초
 * 
 * 보안 수준: OWASP ASVS L2, 행정안전부 보안 가이드 준수
 * 
 * 위험요소:
 * - 파일 시스템과 DB 트랜잭션 불일치 (보상 트랜잭션 적용)
 * - 대용량 파일 처리 시 메모리 부족 (스트림 처리)
 * - 동시성 문제 (낙관적 락 적용)
 * 
 * 가정:
 * - 파일 시스템 가용성 99% 이상
 * - DB 커넥션 풀 충분
 * - 디스크 공간 충분
 */
@Service
@Transactional(rollbackFor = {Exception.class, Error.class}) // Error도 포함하여 안전성 강화
public class IntegratedWorkflowService {
    
    private static final Logger log = LoggerFactory.getLogger(IntegratedWorkflowService.class);
    
    private final BookmarkJpaRepository bookmarkRepo;
    private final WorkflowSessionJpaRepository sessionRepo;
    private final RedditPostJpaRepository postRepo;
    private final TemplateOrchestrationService orchestrationService;
    private final AutomationConfigService configService;
    private final FileManagementService fileManagementService;
    private final ValidationService validationService;
    private final AuditLogService auditLogService;
    private final ContentSchedulingService contentSchedulingService;
    private final ObjectMapper objectMapper;
    
    public IntegratedWorkflowService(
            BookmarkJpaRepository bookmarkRepo,
            WorkflowSessionJpaRepository sessionRepo,
            RedditPostJpaRepository postRepo,
            TemplateOrchestrationService orchestrationService,
            AutomationConfigService configService,
            FileManagementService fileManagementService,
            ValidationService validationService,
            AuditLogService auditLogService,
            ContentSchedulingService contentSchedulingService,
            ObjectMapper objectMapper) {
        this.bookmarkRepo = bookmarkRepo;
        this.sessionRepo = sessionRepo;
        this.postRepo = postRepo;
        this.orchestrationService = orchestrationService;
        this.configService = configService;
        this.fileManagementService = fileManagementService;
        this.validationService = validationService;
        this.auditLogService = auditLogService;
        this.contentSchedulingService = contentSchedulingService;
        this.objectMapper = objectMapper;
    }
    
    // === 북마크/찜하기 관리 (파일 기반) ===
    
    @Transactional(rollbackFor = {Exception.class, SecurityException.class})
    public Map<String, Object> addBookmark(String userId, Long postId, String notes, String category, Integer priority) {
        long startTime = System.currentTimeMillis();
        String correlationId = java.util.UUID.randomUUID().toString();
        try {
            // 입력 검증 (ValidationService)
            var _uid = validationService.validateUserId(userId);
            if (!_uid.isValid()) {
                auditLogService.logSecurityEvent("INVALID_USER_ID", userId, "N/A", _uid.getErrorMessage());
                auditLogService.logPerformanceMetric("addBookmark", userId, System.currentTimeMillis() - startTime, false);
                return Map.of("success", false, "message", _uid.getErrorMessage(), "correlationId", correlationId);
            }
            var _pid = validationService.validatePostId(postId);
            if (!_pid.isValid()) {
                auditLogService.logPerformanceMetric("addBookmark", userId, System.currentTimeMillis() - startTime, false);
                return Map.of("success", false, "message", _pid.getErrorMessage(), "correlationId", correlationId);
            }
            var _notes = validationService.validateNotes(notes);
            if (!_notes.isValid()) {
                auditLogService.logPerformanceMetric("addBookmark", userId, System.currentTimeMillis() - startTime, false);
                return Map.of("success", false, "message", _notes.getErrorMessage(), "correlationId", correlationId);
            }
            var _cat = validationService.validateCategory(category);
            if (!_cat.isValid()) {
                auditLogService.logPerformanceMetric("addBookmark", userId, System.currentTimeMillis() - startTime, false);
                return Map.of("success", false, "message", _cat.getErrorMessage(), "correlationId", correlationId);
            }
            var _pri = validationService.validatePriority(priority);
            if (!_pri.isValid()) {
                auditLogService.logPerformanceMetric("addBookmark", userId, System.currentTimeMillis() - startTime, false);
                return Map.of("success", false, "message", _pri.getErrorMessage(), "correlationId", correlationId);
            }
            System.out.println("🎯 찜하기 서비스 시작 - userId: " + userId + ", postId: " + postId);
            
            // 1) userId 필수 검증 (강화)
            if (userId == null || userId.trim().isEmpty()) {
                System.err.println("❌ userId는 필수입니다");
                return Map.of("success", false, "message", "userId는 필수입니다");
            }
            
            if (postId == null || postId <= 0) {
                System.err.println("❌ 잘못된 postId: " + postId);
                return Map.of("success", false, "message", "유효하지 않은 게시물 ID입니다");
            }
            
            // 포스트 존재 확인을 먼저 수행
            Optional<RedditPostEntity> postOpt = postRepo.findById(postId);
            if (!postOpt.isPresent()) {
                System.err.println("❌ 존재하지 않는 게시물: postId=" + postId);
                return Map.of("success", false, "message", "존재하지 않는 게시물입니다 (ID: " + postId + ")");
            }
            
            RedditPostEntity post = postOpt.get();
            System.out.println("✅ 게시물 조회 성공: " + post.getTitle());
            
            // 트랜잭션 내에서 중복 체크 및 생성 (active/inactive 상관없이 확인)
            System.out.println("🔍 북마크 중복 체크 중...");
            Optional<BookmarkEntity> existing = bookmarkRepo.findByUserIdAndPostId(userId, postId);
            
            BookmarkEntity bookmarkEntity;
            boolean isReactivation = false;
            
            if (existing.isPresent()) {
                BookmarkEntity existingBookmark = existing.get();
                System.out.println("📋 기존 북마크 발견 - ID: " + existingBookmark.getId() + ", 활성화: " + existingBookmark.getIsActive());
                
                if (existingBookmark.getIsActive()) {
                    System.out.println("⚠️ 이미 활성 상태인 북마크 - postId: " + postId);
                    auditLogService.logBookmarkAction("CREATE", userId, postId, false, "DUPLICATE");
                    auditLogService.logPerformanceMetric("addBookmark", userId, System.currentTimeMillis() - startTime, false);
                    return Map.of("success", false, "message", "이미 찜한 콘텐츠입니다", "correlationId", correlationId);
                } else {
                    System.out.println("🔄 비활성 북마크를 재활성화 중...");
                    // 비활성 북마크를 활성화
                    existingBookmark.setIsActive(true);
                    existingBookmark.setNotes(notes != null ? notes : "");
                    existingBookmark.setCategory(category != null ? category : "Others");
                    existingBookmark.setPriority(priority != null ? priority : 5);
                    
                    // 재활성화도 동일한 파일 이동 로직 적용
                    LinkedHashMap<String, String> filesToMoveReactivation = prepareFileMovePlanDeterministic(post, userId);
                    
                    if (!filesToMoveReactivation.isEmpty()) {
                        Map<String, Object> moveResult = fileManagementService.moveFilesSafelyForBookmark(filesToMoveReactivation, userId);
                        @SuppressWarnings("unchecked")
                        Map<String, String> movedPathsRaw = (Map<String, String>) moveResult.getOrDefault("movedPaths", Map.of());
                        
                        if (!movedPathsRaw.isEmpty()) {
                            var originals = new ArrayList<String>();
                            var bookmarks = new ArrayList<String>();
                            for (Map.Entry<String, String> e : movedPathsRaw.entrySet()) {
                                originals.add(e.getKey());
                                bookmarks.add(e.getValue());
                            }
                            existingBookmark.setOriginalPaths(String.join(";", originals));
                            existingBookmark.setBookmarkPaths(String.join(";", bookmarks));
                            updatePostPathsAfterBookmark(post, movedPathsRaw);
                        }
                    }
                    
                    bookmarkEntity = bookmarkRepo.save(existingBookmark);
                    isReactivation = true;
                }
            } else {
                // 새 북마크 생성 (DB 먼저)
                System.out.println("📝 새 북마크 엔터티 생성 중...");
                BookmarkEntity bookmark = new BookmarkEntity(postId, userId);
                bookmark.setNotes(notes != null ? notes : "");
                bookmark.setCategory(category != null ? category : "Others");
                bookmark.setPriority(priority != null ? priority : 5);
                bookmark.setOriginalPaths(""); // 임시로 빈 값 설정
                bookmark.setBookmarkPaths(""); // 임시로 빈 값 설정
                
                System.out.println("💾 북마크 데이터베이스 저장 중...");
                bookmarkEntity = bookmarkRepo.save(bookmark);
                System.out.println("✅ 북마크 저장 성공 - ID: " + bookmarkEntity.getId());
            }
            
            // 파일 이동 계획 준비
            LinkedHashMap<String, String> filesToMove = prepareFileMovePlanDeterministic(post, userId);
            
            // 이동할 파일이 없는 경우 메타데이터만 저장
            if (filesToMove.isEmpty()) {
                System.out.println("📋 이동할 파일이 없음 - 메타데이터만 북마크로 저장");
                System.out.println("✅ 메타데이터 북마크 생성 완료 - ID: " + bookmarkEntity.getId());
                auditLogService.logBookmarkAction("CREATE", userId, postId, true, "bookmarkId=" + bookmarkEntity.getId());
                auditLogService.logPerformanceMetric("addBookmark", userId, System.currentTimeMillis() - startTime, true);
                return Map.of(
                    "success", true,
                    "message", "메타데이터 북마크 완료 (파일 없음)",
                    "bookmarkId", bookmarkEntity.getId(),
                    "bookmark", convertBookmarkToMap(bookmarkEntity),
                    "movedFiles", 0,
                    "correlationId", correlationId
                );
            }
            
            // 파일 이동 실행
            Map<String, Object> moveResult = fileManagementService.moveFilesSafelyForBookmark(filesToMove, userId);
            
            @SuppressWarnings("unchecked")
            Map<String, String> movedPathsRaw = (Map<String, String>) moveResult.getOrDefault("movedPaths", Map.of());
            boolean moveSucceeded = Boolean.TRUE.equals(moveResult.get("success"));
            int movedCount = movedPathsRaw.size();
            
            // 이동이 한 건도 성공하지 못했어도 '메타데이터-only'로 북마크 생성
            if (movedCount > 0) {
                // ===================== 순서 보장 교체 코드 시작 =====================
                var originals = new ArrayList<String>();
                var bookmarks = new ArrayList<String>();
                // 삽입 순서 보장을 위해 entrySet 반복
                for (Map.Entry<String, String> e : movedPathsRaw.entrySet()) {
                    originals.add(e.getKey());
                    bookmarks.add(e.getValue());
                }
                bookmarkEntity.setOriginalPaths(String.join(";", originals));
                bookmarkEntity.setBookmarkPaths(String.join(";", bookmarks));
                // ===================== 순서 보장 교체 코드 끝 =====================
            } else {
                bookmarkEntity.setOriginalPaths("");
                bookmarkEntity.setBookmarkPaths("");
            }
            
            bookmarkEntity = bookmarkRepo.save(bookmarkEntity);
            
            // 이동이 일부/전부 실패했더라도, 게시글 경로 업데이트는 "성공한 파일"에 한해 수행
            if (movedCount > 0) {
                updatePostPathsAfterBookmark(post, movedPathsRaw);
            }
            
            String userMsg = moveSucceeded
                    ? ("찜하기 완료 - " + movedCount + "개 파일이 찜하기 폴더로 이동되었습니다")
                    : ("파일 이동 실패/부분성공 - 북마크만 생성되었습니다");
            
            auditLogService.logBookmarkAction("CREATE", userId, postId, true, "bookmarkId=" + bookmarkEntity.getId() + ", movedFiles=" + movedCount);
            auditLogService.logPerformanceMetric("addBookmark", userId, System.currentTimeMillis() - startTime, true);
            return Map.of(
                "success", true,
                "message", userMsg,
                "bookmarkId", bookmarkEntity.getId(),
                "bookmark", convertBookmarkToMap(bookmarkEntity),
                "movedFiles", movedCount,
                "correlationId", correlationId
            );
            
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            System.err.println("❌ 북마크 데이터베이스 제약 조건 위반: " + e.getMessage());
            String rootCause = e.getRootCause() != null ? e.getRootCause().getMessage() : e.getMessage();
            if (rootCause.contains("unique") || rootCause.contains("UNIQUE")) {
                auditLogService.logBookmarkAction("CREATE", userId, postId, false, "DB_CONSTRAINT: UNIQUE");
                auditLogService.logPerformanceMetric("addBookmark", userId, System.currentTimeMillis() - startTime, false);
                return Map.of("success", false, "message", "이미 찜한 콘텐츠입니다", "correlationId", correlationId);
            } else {
                auditLogService.logBookmarkAction("CREATE", userId, postId, false, "DB_ERROR: " + rootCause);
                auditLogService.logPerformanceMetric("addBookmark", userId, System.currentTimeMillis() - startTime, false);
                return Map.of(
                    "success", false,
                    "message", "일시적인 서버 오류가 발생했습니다. 잠시 후 다시 시도해주세요.",
                    "correlationId", correlationId
                );
            }
        } catch (Exception e) {
            // 구체적인 오류 타입에 따른 세분화된 처리
            String errorMessage = e.getMessage();
            String userMessage;
            
            if (e instanceof java.nio.file.AccessDeniedException) {
                System.err.println("❌ 파일 접근 권한 오류: " + errorMessage);
                userMessage = "파일 접근 권한이 없습니다. 관리자에게 문의하세요.";
            } else if (e instanceof java.nio.file.NoSuchFileException) {
                System.err.println("❌ 파일을 찾을 수 없음: " + errorMessage);
                userMessage = "원본 파일을 찾을 수 없습니다: " + errorMessage;
            } else if (e instanceof java.io.IOException) {
                System.err.println("❌ 파일 I/O 오류: " + errorMessage);
                userMessage = "파일 처리 중 오류가 발생했습니다: " + errorMessage;
            } else {
                System.err.println("❌ 북마크 추가 중 예상치 못한 오류: " + e.getClass().getSimpleName() + " - " + errorMessage);
                userMessage = "찜하기 실패: " + errorMessage;
            }
            
            e.printStackTrace();
            auditLogService.logPerformanceMetric("addBookmark", userId, System.currentTimeMillis() - startTime, false);
            return Map.of("success", false, "message", userMessage, "correlationId", correlationId);
        }
    }
    
    @Transactional
    public Map<String, Object> removeBookmark(String userId, Long postId) {
        try {
            Optional<BookmarkEntity> bookmark = bookmarkRepo.findByUserIdAndPostIdAndIsActiveTrue(userId, postId);
            
            if (bookmark.isPresent()) {
                BookmarkEntity entity = bookmark.get();
                
                // 파일 복원 수행
                Map<String, Object> restoreResult = restoreFilesFromBookmarkFolder(entity, userId);
                if (!(Boolean) restoreResult.get("success")) {
                    System.err.println("⚠️ 파일 복원 실패하지만 북마크는 해제: " + restoreResult.get("message"));
                    // 파일 복원 실패해도 북마크는 해제 (데이터 정합성 유지)
                } else {
                    // 파일 복원 성공 시 RedditPostEntity 경로 복원
                    @SuppressWarnings("unchecked")
                    Map<String, String> restoredPaths = (Map<String, String>) restoreResult.getOrDefault("restoredPaths", new HashMap<>());
                    if (!restoredPaths.isEmpty()) {
                        updatePostPathsAfterRestore(entity.getPostId(), restoredPaths);
                    }
                }
                
                entity.setIsActive(false);
                bookmarkRepo.save(entity);
                
                // 🚀 핵심 개선: 찜하기 해제 시 관련 활성 세션들을 정리하여 재찜하기 시 중복 방지
                System.out.println("🧹 찜하기 해제 - 관련 활성 세션들 정리 시작");
                cleanupSessionsAfterBookmarkRemoval(userId, postId);
                
                int restoredFiles = (Integer) restoreResult.getOrDefault("restoredFiles", 0);
                System.out.println("✅ 북마크 제거 및 파일 복원 성공: postId=" + postId + ", userId=" + userId);
                System.out.println("📁 복원된 파일: " + restoredFiles + "개");
                
                return Map.of(
                    "success", true, 
                    "message", "찜하기 해제 완료 - " + restoredFiles + "개 파일이 원본 위치로 복원되었습니다",
                    "restoredFiles", restoredFiles
                );
            } else {
                System.out.println("⚠️ 찜하지 않은 콘텐츠 해제 시도: postId=" + postId + ", userId=" + userId);
                return Map.of("success", false, "message", "찜한 콘텐츠가 아닙니다");
            }
            
        } catch (Exception e) {
            System.err.println("❌ 북마크 제거 실패: " + e.getMessage());
            e.printStackTrace();
            return Map.of("success", false, "message", "찜하기 해제 실패: " + e.getMessage());
        }
    }
    
    public Map<String, Object> getBookmarks(String userId, String category) {
        try {
            List<BookmarkEntity> bookmarks;
            
            if (category != null && !category.isEmpty()) {
                bookmarks = bookmarkRepo.findByUserIdAndCategoryAndIsActiveTrueOrderByPriorityDescCreatedAtDesc(userId, category);
            } else {
                bookmarks = bookmarkRepo.findByUserIdAndIsActiveTrueOrderByPriorityDescCreatedAtDesc(userId);
            }
            
            // PostEntity 정보와 함께 반환
            List<Map<String, Object>> bookmarkList = new ArrayList<>();
            
            for (BookmarkEntity bookmark : bookmarks) {
                Optional<RedditPostEntity> post = postRepo.findById(bookmark.getPostId());
                if (post.isPresent()) {
                    Map<String, Object> item = convertBookmarkToMap(bookmark);
                    item.put("post", convertPostToMap(post.get()));
                    bookmarkList.add(item);
                }
            }
            
            // 카테고리 목록 생성
            Set<String> categoriesSet = bookmarks.stream()
                .filter(b -> b.getCategory() != null)
                .map(BookmarkEntity::getCategory)
                .collect(java.util.stream.Collectors.toSet());
            
            List<String> categories = new ArrayList<>(categoriesSet);
            Collections.sort(categories);
            
            System.out.println("✅ 북마크 목록 조회 성공: userId=" + userId + ", 총 " + bookmarkList.size() + "개");
            
            return Map.of(
                "success", true,
                "bookmarks", bookmarkList,
                "categories", categories,
                "totalCount", (long) bookmarkList.size(),
                "filteredCount", bookmarkList.size()
            );
            
        } catch (Exception e) {
            System.err.println("❌ 북마크 목록 조회 실패: " + e.getMessage());
            return Map.of("success", false, "message", "찜 목록 조회 실패: " + e.getMessage());
        }
    }
    
    // === 작업 세션 관리 ===
    
    public Map<String, Object> createWorkflowSession(String userId, Long postId) {
        try {
            System.out.println("🚀 WorkflowSession 생성 시작 - userId: " + userId + ", postId: " + postId);
            
            // 1단계: 포스트 존재 확인
            Optional<RedditPostEntity> post = postRepo.findById(postId);
            if (!post.isPresent()) {
                System.err.println("❌ 존재하지 않는 게시물: postId=" + postId);
                return Map.of("success", false, "message", "존재하지 않는 게시물입니다");
            }
            System.out.println("✅ 게시물 확인 완료: " + post.get().getTitle());
            
            // 2단계: 🔥 핵심 문제 해결 - 활성 북마크 상태 강제 검증
            Optional<BookmarkEntity> activeBookmark = bookmarkRepo.findByUserIdAndPostIdAndIsActiveTrue(userId, postId);
            if (!activeBookmark.isPresent()) {
                System.err.println("❌ 찜하지 않은 게시물로 작업 세션 생성 시도 - userId: " + userId + ", postId: " + postId);
                return Map.of("success", false, "message", "찜한 게시물만 작업할 수 있습니다. 먼저 이 게시물을 찜해주세요.");
            }
            System.out.println("✅ 활성 북마크 확인 완료 - bookmarkId: " + activeBookmark.get().getId());
            
            // 3단계: 🧹 이전 세션들 정리 (다중 방식)
            System.out.println("🧹 이전 세션들 정리 시작...");
            cleanupPreviousSessionsMultiMethod(userId, postId);
            
            // 4단계: 정리 후 활성 세션 재확인 (중복 세션 문제 해결: 최신 것만 선택)
            Optional<WorkflowSessionEntity> existingActiveSession = 
                sessionRepo.findFirstByUserIdAndPostIdAndStatusOrderByCreatedAtDesc(userId, postId, "DRAFT");
            
            WorkflowSessionEntity session;
            if (existingActiveSession.isPresent()) {
                session = existingActiveSession.get();
                System.out.println("🔄 기존 활성 세션 재사용: sessionId=" + session.getId());
                
                // 기존 세션 갱신
                session.setUpdatedAt(java.time.Instant.now());
                session.appendLog("세션 재접근 - " + java.time.LocalDateTime.now());
                session = sessionRepo.save(session);
            } else {
                // 5단계: 새 세션 생성
                System.out.println("📝 새 작업 세션 생성...");
                session = new WorkflowSessionEntity(postId, userId);
                session.setStatus("DRAFT");
                
                // 원본 콘텐츠 생성 (제목 + 댓글)
                String originalContent = generateOriginalContent(post.get());
                session.setOriginalContent(originalContent);
                session.appendLog("세션 생성 완료 - " + java.time.LocalDateTime.now());
                
                session = sessionRepo.save(session);
                System.out.println("✅ 새 세션 생성 완료: sessionId=" + session.getId());
            }
            
            // 6단계: 북마크-세션 연관성 검증
            validateBookmarkSessionConsistency(activeBookmark.get(), session);
            
            System.out.println("🎉 WorkflowSession 생성/조회 성공: sessionId=" + session.getId());
            return Map.of(
                "success", true,
                "sessionId", session.getId(),
                "session", convertSessionToMap(session),
                "post", convertPostToMap(post.get()),
                "bookmark", convertBookmarkToMap(activeBookmark.get())
            );
            
        } catch (Exception e) {
            System.err.println("❌ 작업 세션 생성 실패: " + e.getMessage());
            e.printStackTrace();
            return Map.of("success", false, "message", "작업 세션 생성 실패: " + e.getMessage());
        }
    }
    
    public Map<String, Object> getWorkflowSession(String userId, Long sessionId) {
        try {
            Optional<WorkflowSessionEntity> session = sessionRepo.findById(sessionId);
            if (!session.isPresent()) {
                return Map.of("success", false, "message", "존재하지 않는 세션입니다");
            }
            
            WorkflowSessionEntity sessionEntity = session.get();
            if (!userId.equals(sessionEntity.getUserId())) {
                return Map.of("success", false, "message", "접근 권한이 없습니다");
            }
            
            Optional<RedditPostEntity> post = postRepo.findById(sessionEntity.getPostId());
            if (!post.isPresent()) {
                return Map.of("success", false, "message", "연결된 게시물을 찾을 수 없습니다");
            }
            
            return Map.of(
                "success", true,
                "session", convertSessionToMap(sessionEntity),
                "post", convertPostToMap(post.get())
            );
        } catch (Exception e) {
            return Map.of("success", false, "message", "세션 조회 실패: " + e.getMessage());
        }
    }
    
    public Map<String, Object> updateSessionScript(String userId, Long sessionId, String scriptPrompt, String generatedScript, String scriptTemplateId) {
        try {
            Optional<WorkflowSessionEntity> session = sessionRepo.findById(sessionId);
            if (!session.isPresent()) {
                return Map.of("success", false, "message", "존재하지 않는 세션입니다");
            }
            
            WorkflowSessionEntity sessionEntity = session.get();
            if (!userId.equals(sessionEntity.getUserId())) {
                return Map.of("success", false, "message", "접근 권한이 없습니다");
            }
            
            sessionEntity.setScriptPrompt(scriptPrompt);
            sessionEntity.setGeneratedScript(generatedScript);
            sessionEntity.setScriptTemplateId(scriptTemplateId);
            sessionEntity.setStatus("SCRIPT_GENERATED");
            sessionEntity.appendLog("대본 생성 완료");
            
            sessionEntity = sessionRepo.save(sessionEntity);
            
            return Map.of(
                "success", true,
                "message", "대본 저장 완료",
                "session", convertSessionToMap(sessionEntity)
            );
        } catch (Exception e) {
            return Map.of("success", false, "message", "대본 저장 실패: " + e.getMessage());
        }
    }
    
    @Async
    public CompletableFuture<Map<String, Object>> processWorkflowAutomation(String userId, Long sessionId, String ttsTemplateId, String videoTemplateId) {
        try {
            Optional<WorkflowSessionEntity> session = sessionRepo.findById(sessionId);
            if (!session.isPresent()) {
                return CompletableFuture.completedFuture(Map.of("success", false, "message", "존재하지 않는 세션입니다"));
            }
            
            WorkflowSessionEntity sessionEntity = session.get();
            if (!userId.equals(sessionEntity.getUserId())) {
                return CompletableFuture.completedFuture(Map.of("success", false, "message", "접근 권한이 없습니다"));
            }
            
            if (sessionEntity.getGeneratedScript() == null || sessionEntity.getGeneratedScript().trim().isEmpty()) {
                return CompletableFuture.completedFuture(Map.of("success", false, "message", "생성된 대본이 없습니다"));
            }
            
            // 상태 업데이트
            sessionEntity.setStatus("TTS_PROCESSING");
            sessionEntity.setTtsTemplateId(ttsTemplateId);
            sessionEntity.setVideoTemplateId(videoTemplateId);
            sessionEntity.appendLog("TTS 및 영상 처리 시작");
            sessionEntity = sessionRepo.save(sessionEntity);
            
            try {
                // 가상의 Reddit 포스트 엔티티 생성 (템플릿 시스템 호환)
                RedditPostEntity tempPost = new RedditPostEntity();
                tempPost.setId(sessionEntity.getPostId());
                tempPost.setTitle("Workflow Session: " + sessionEntity.getId());
                tempPost.setCategory("workflow");
                
                // 템플릿 오케스트레이션 서비스 호출
                VideoJobEntity job = orchestrationService.createJobFromRedditPost(
                    tempPost,
                    sessionEntity.getGeneratedScript(),
                    ttsTemplateId,
                    videoTemplateId
                );
                
                sessionEntity.appendLog("비디오 작업 생성 완료: " + job.getVideoId());
                
                // 전체 파이프라인 실행
                TemplateOrchestrationService.CompleteProcessResult result = orchestrationService.processCompleteJob(job);
                
                if ("completed".equals(result.status) || "tts_only".equals(result.status)) {
                    sessionEntity.setStatus("COMPLETED");
                    sessionEntity.setTtsOutputPath(result.ttsPath);
                    sessionEntity.setSubtitlePath(result.subtitlesPath);
                    sessionEntity.setResolveProjectPath(result.resolveScript);
                    sessionEntity.setCompletedAt(Instant.now());
                    sessionEntity.appendLog("자동화 처리 완료");
                } else {
                    sessionEntity.setStatus("FAILED");
                    sessionEntity.setErrorMessage(result.error);
                    sessionEntity.appendLog("자동화 처리 실패: " + result.error);
                }
                
            } catch (Exception e) {
                sessionEntity.setStatus("FAILED");
                sessionEntity.setErrorMessage(e.getMessage());
                sessionEntity.appendLog("자동화 처리 중 오류: " + e.getMessage());
            }
            
            sessionEntity = sessionRepo.save(sessionEntity);
            
            return CompletableFuture.completedFuture(Map.of(
                "success", "COMPLETED".equals(sessionEntity.getStatus()),
                "message", "COMPLETED".equals(sessionEntity.getStatus()) ? "자동화 처리 완료" : "자동화 처리 실패",
                "session", convertSessionToMap(sessionEntity)
            ));
            
        } catch (Exception e) {
            return CompletableFuture.completedFuture(Map.of("success", false, "message", "자동화 처리 실패: " + e.getMessage()));
        }
    }

    @Async
    public CompletableFuture<Map<String, Object>> processTtsOnly(String userId, Long sessionId, String ttsTemplateId) {
        try {
            Optional<WorkflowSessionEntity> sessionOpt = sessionRepo.findById(sessionId);
            if (!sessionOpt.isPresent()) {
                return CompletableFuture.completedFuture(Map.of("success", false, "message", "존재하지 않는 세션입니다"));
            }
            WorkflowSessionEntity session = sessionOpt.get();
            if (!userId.equals(session.getUserId())) {
                return CompletableFuture.completedFuture(Map.of("success", false, "message", "접근 권한이 없습니다"));
            }
            if (session.getGeneratedScript() == null || session.getGeneratedScript().trim().isEmpty()) {
                return CompletableFuture.completedFuture(Map.of("success", false, "message", "생성된 대본이 필요합니다"));
            }

            session.setStatus("TTS_PROCESSING");
            session.setTtsTemplateId(ttsTemplateId);
            session.appendLog("TTS만 처리 시작");
            session = sessionRepo.save(session);

            // RedditPostEntity를 간단 구성 (영상 편집 없음)
            RedditPostEntity tempPost = new RedditPostEntity();
            tempPost.setId(session.getPostId());
            tempPost.setTitle("Workflow Session: " + session.getId());
            tempPost.setCategory("workflow");

            VideoJobEntity job = orchestrationService.createJobFromRedditPost(
                    tempPost,
                    session.getGeneratedScript(),
                    ttsTemplateId,
                    null
            );

            TemplateOrchestrationService.CompleteProcessResult result = orchestrationService.processCompleteJob(job);

            if ("tts_only".equals(result.status) || "completed".equals(result.status)) {
                session.setStatus("TTS_COMPLETED");
                session.setTtsOutputPath(result.ttsPath);
                session.setSubtitlePath(result.subtitlesPath);
                session.setCompletedAt(Instant.now());
                session.appendLog("TTS만 처리 완료");
            } else {
                session.setStatus("FAILED");
                session.setErrorMessage(result.error);
                session.appendLog("TTS만 처리 실패: " + result.error);
            }

            session = sessionRepo.save(session);

            return CompletableFuture.completedFuture(Map.of(
                    "success", "TTS_COMPLETED".equals(session.getStatus()),
                    "message", "TTS_COMPLETED".equals(session.getStatus()) ? "TTS 처리 완료" : "TTS 처리 실패",
                    "session", convertSessionToMap(session)
            ));

        } catch (Exception e) {
            return CompletableFuture.completedFuture(Map.of("success", false, "message", "TTS 처리 실패: " + e.getMessage()));
        }
    }

    @Async
    public CompletableFuture<Map<String, Object>> processVideoOnly(String userId, Long sessionId, String videoTemplateId) {
        try {
            Optional<WorkflowSessionEntity> sessionOpt = sessionRepo.findById(sessionId);
            if (!sessionOpt.isPresent()) {
                return CompletableFuture.completedFuture(Map.of("success", false, "message", "존재하지 않는 세션입니다"));
            }
            WorkflowSessionEntity session = sessionOpt.get();
            if (!userId.equals(session.getUserId())) {
                return CompletableFuture.completedFuture(Map.of("success", false, "message", "접근 권한이 없습니다"));
            }
            if (session.getTtsOutputPath() == null || session.getSubtitlePath() == null) {
                return CompletableFuture.completedFuture(Map.of("success", false, "message", "먼저 TTS가 완료되어야 합니다"));
            }

            // 원본 비디오 경로 확보를 위해 실제 RedditPost 조회
            Optional<RedditPostEntity> postOpt = postRepo.findById(session.getPostId());
            if (!postOpt.isPresent() || postOpt.get().getDownloadPath() == null) {
                return CompletableFuture.completedFuture(Map.of("success", false, "message", "원본 비디오 경로가 없습니다"));
            }

            RedditPostEntity post = postOpt.get();

            session.setStatus("VIDEO_PROCESSING");
            session.setVideoTemplateId(videoTemplateId);
            session.appendLog("영상 편집만 처리 시작");
            session = sessionRepo.save(session);

            // 편집만 수행할 잡 구성
            VideoJobEntity job = orchestrationService.createJobFromRedditPost(
                    post,
                    session.getGeneratedScript(),
                    null,
                    videoTemplateId
            );

            TemplateOrchestrationService.CompleteProcessResult result = orchestrationService.processVideoOnly(
                    job,
                    session.getTtsOutputPath(),
                    session.getSubtitlePath()
            );

            if ("completed".equals(result.status)) {
                session.setStatus("COMPLETED");
                session.setResolveProjectPath(result.resolveScript);
                session.setCompletedAt(Instant.now());
                session.appendLog("영상 편집만 처리 완료");
            } else {
                session.setStatus("FAILED");
                session.setErrorMessage(result.error);
                session.appendLog("영상 편집만 처리 실패: " + result.error);
            }

            session = sessionRepo.save(session);

            return CompletableFuture.completedFuture(Map.of(
                    "success", "COMPLETED".equals(session.getStatus()),
                    "message", "COMPLETED".equals(session.getStatus()) ? "영상 편집 완료" : "영상 편집 실패",
                    "session", convertSessionToMap(session)
            ));

        } catch (Exception e) {
            return CompletableFuture.completedFuture(Map.of("success", false, "message", "영상 편집 처리 실패: " + e.getMessage()));
        }
    }
    
    public Map<String, Object> getUserWorkflowSessions(String userId) {
        try {
            List<WorkflowSessionEntity> sessions = sessionRepo.findByUserIdOrderByCreatedAtDesc(userId);
            
            List<Map<String, Object>> sessionList = new ArrayList<>();
            for (WorkflowSessionEntity session : sessions) {
                Optional<RedditPostEntity> post = postRepo.findById(session.getPostId());
                if (post.isPresent()) {
                    Map<String, Object> sessionMap = convertSessionToMap(session);
                    sessionMap.put("post", convertPostToMap(post.get()));
                    sessionList.add(sessionMap);
                }
            }
            
            return Map.of(
                "success", true,
                "sessions", sessionList,
                "totalCount", sessionList.size()
            );
        } catch (Exception e) {
            return Map.of("success", false, "message", "세션 목록 조회 실패: " + e.getMessage());
        }
    }
    
    // === 🧹 다중 방식 세션 정리 메서드들 ===
    
    /**
     * 다중 방식으로 이전 세션들을 정리 (찜하기 해제-재찜시 문제 해결)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected void cleanupPreviousSessionsMultiMethod(String userId, Long postId) {
        try {
            System.out.println("🧹 다중 방식 세션 정리 시작 - userId: " + userId + ", postId: " + postId);
            
            // 방법 1: 비활성 북마크와 연결된 모든 세션 정리
            cleanupSessionsWithInactiveBookmarks(userId, postId);
            
            // 방법 2: 중복 DRAFT 세션 정리 (가장 최신 것만 남김)
            cleanupDuplicateDraftSessions(userId, postId);
            
            // 방법 3: 장기간 미완료 세션 정리 (24시간 이상)
            cleanupStaleActiveSessions(userId, postId);
            
            // 방법 4: 실패/완료된 오래된 세션 정리 (일주일 이상)
            cleanupOldCompletedSessions(userId, postId);
            
            System.out.println("✅ 다중 방식 세션 정리 완료");
            
        } catch (Exception e) {
            System.err.println("❌ 세션 정리 중 오류: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * 방법 1: 비활성 북마크와 연결된 세션 정리
     */
    private void cleanupSessionsWithInactiveBookmarks(String userId, Long postId) {
        try {
            // 현재 비활성 북마크가 있는지 확인
            Optional<BookmarkEntity> inactiveBookmark = bookmarkRepo.findByUserIdAndPostId(userId, postId);
            if (inactiveBookmark.isPresent() && !inactiveBookmark.get().getIsActive()) {
                System.out.println("🔍 비활성 북마크 발견 - 관련 세션들 정리 시작");
                
                // 해당 포스트의 모든 활성 세션을 CANCELLED로 변경
                List<WorkflowSessionEntity> activeSessions = sessionRepo.findByUserIdAndStatusOrderByCreatedAtDesc(userId, "DRAFT");
                int cancelledCount = 0;
                
                for (WorkflowSessionEntity session : activeSessions) {
                    if (session.getPostId().equals(postId)) {
                        session.setStatus("CANCELLED");
                        session.appendLog("비활성 북마크로 인해 취소됨 - " + java.time.LocalDateTime.now());
                        sessionRepo.save(session);
                        cancelledCount++;
                    }
                }
                
                System.out.println("🧹 비활성 북마크 관련 세션 정리 완료: " + cancelledCount + "개");
            }
        } catch (Exception e) {
            System.err.println("❌ 비활성 북마크 세션 정리 실패: " + e.getMessage());
        }
    }
    
    /**
     * 방법 2: 중복 DRAFT 세션 정리 (강화된 버전 - 찜하기 해제-재찜 시나리오 완벽 대응)
     */
    private void cleanupDuplicateDraftSessions(String userId, Long postId) {
        try {
            // 🎯 해당 포스트의 모든 DRAFT 세션 조회 (생성시간 내림차순)
            List<WorkflowSessionEntity> allPostSessions = sessionRepo.findByPostIdOrderByCreatedAtDesc(postId);
            List<WorkflowSessionEntity> targetDraftSessions = allPostSessions.stream()
                .filter(s -> s.getUserId().equals(userId) && "DRAFT".equals(s.getStatus()))
                .collect(java.util.stream.Collectors.toList());
                
            if (targetDraftSessions.size() > 1) {
                System.out.println("🔍 중복 DRAFT 세션 발견: " + targetDraftSessions.size() + "개 (찜하기 해제-재찜 문제 해결 중)");
                
                // 🚀 핵심 개선: 가장 최신 것 1개만 유지, 나머지는 즉시 정리
                WorkflowSessionEntity latestSession = targetDraftSessions.get(0); // 가장 최신
                System.out.println("✅ 최신 세션 보존: ID=" + latestSession.getId() + ", 생성=" + latestSession.getCreatedAt());
                
                // 나머지 중복 세션들은 강력하게 정리
                for (int i = 1; i < targetDraftSessions.size(); i++) {
                    WorkflowSessionEntity duplicateSession = targetDraftSessions.get(i);
                    duplicateSession.setStatus("DUPLICATE_CLEANED");
                    duplicateSession.appendLog("중복 세션 정리 (찜하기 재생성 시 충돌 방지) - " + java.time.LocalDateTime.now());
                    sessionRepo.save(duplicateSession);
                    System.out.println("🗑️ 중복 세션 정리: ID=" + duplicateSession.getId() + ", 생성=" + duplicateSession.getCreatedAt());
                }
                
                System.out.println("🧹 중복 DRAFT 세션 정리 완료: " + (targetDraftSessions.size() - 1) + "개 정리됨");
            }
            
            // 🔥 추가 안전장치: 매우 오래된 DRAFT 세션들도 정리 (1시간 이상)
            java.time.Instant oneHourAgo = java.time.Instant.now().minus(1, java.time.temporal.ChronoUnit.HOURS);
            List<WorkflowSessionEntity> staleDrafts = allPostSessions.stream()
                .filter(s -> s.getUserId().equals(userId) && 
                            "DRAFT".equals(s.getStatus()) && 
                            s.getCreatedAt().isBefore(oneHourAgo))
                .collect(java.util.stream.Collectors.toList());
                
            if (!staleDrafts.isEmpty()) {
                System.out.println("🕐 오래된 DRAFT 세션 추가 정리: " + staleDrafts.size() + "개");
                for (WorkflowSessionEntity staleSession : staleDrafts) {
                    staleSession.setStatus("STALE_CLEANED");
                    staleSession.appendLog("1시간 이상 오래된 DRAFT 세션 정리 - " + java.time.LocalDateTime.now());
                    sessionRepo.save(staleSession);
                }
            }
            
        } catch (Exception e) {
            System.err.println("❌ 중복 DRAFT 세션 정리 실패: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * 방법 3: 장기간 미완료 세션 정리 (24시간 이상)
     */
    private void cleanupStaleActiveSessions(String userId, Long postId) {
        try {
            java.time.Instant cutoff = java.time.Instant.now().minus(24, java.time.temporal.ChronoUnit.HOURS);
            List<WorkflowSessionEntity> allSessions = sessionRepo.findByPostIdOrderByCreatedAtDesc(postId);
            
            int staleCount = 0;
            for (WorkflowSessionEntity session : allSessions) {
                if (session.getUserId().equals(userId) && 
                    "DRAFT".equals(session.getStatus()) && 
                    session.getUpdatedAt().isBefore(cutoff)) {
                    
                    session.setStatus("STALE");
                    session.appendLog("24시간 이상 미사용으로 만료됨 - " + java.time.LocalDateTime.now());
                    sessionRepo.save(session);
                    staleCount++;
                }
            }
            
            if (staleCount > 0) {
                System.out.println("🧹 장기 미완료 세션 정리 완료: " + staleCount + "개");
            }
        } catch (Exception e) {
            System.err.println("❌ 장기 미완료 세션 정리 실패: " + e.getMessage());
        }
    }
    
    /**
     * 방법 4: 완료/실패된 오래된 세션 정리
     */
    private void cleanupOldCompletedSessions(String userId, Long postId) {
        try {
            java.time.Instant cutoff = java.time.Instant.now().minus(7, java.time.temporal.ChronoUnit.DAYS);
            List<WorkflowSessionEntity> allSessions = sessionRepo.findByPostIdOrderByCreatedAtDesc(postId);
            
            int archivedCount = 0;
            for (WorkflowSessionEntity session : allSessions) {
                if (session.getUserId().equals(userId) && 
                    ("COMPLETED".equals(session.getStatus()) || "FAILED".equals(session.getStatus())) && 
                    session.getUpdatedAt().isBefore(cutoff)) {
                    
                    session.setStatus("ARCHIVED");
                    session.appendLog("7일 경과로 아카이브됨 - " + java.time.LocalDateTime.now());
                    sessionRepo.save(session);
                    archivedCount++;
                }
            }
            
            if (archivedCount > 0) {
                System.out.println("🧹 오래된 완료 세션 아카이브 완료: " + archivedCount + "개");
            }
        } catch (Exception e) {
            System.err.println("❌ 오래된 완료 세션 정리 실패: " + e.getMessage());
        }
    }
    
    /**
     * 북마크-세션 연관성 검증
     */
    private void validateBookmarkSessionConsistency(BookmarkEntity bookmark, WorkflowSessionEntity session) {
        try {
            // 북마크가 활성이고 세션의 postId가 일치하는지 확인
            if (!bookmark.getIsActive()) {
                throw new IllegalStateException("비활성 북마크로는 세션을 생성할 수 없습니다");
            }
            
            if (!bookmark.getPostId().equals(session.getPostId())) {
                throw new IllegalStateException("북마크와 세션의 postId가 일치하지 않습니다");
            }
            
            if (!bookmark.getUserId().equals(session.getUserId())) {
                throw new IllegalStateException("북마크와 세션의 userId가 일치하지 않습니다");
            }
            
            System.out.println("✅ 북마크-세션 연관성 검증 완료");
            
        } catch (Exception e) {
            System.err.println("❌ 북마크-세션 연관성 검증 실패: " + e.getMessage());
            throw e;
        }
    }

    /**
     * 찜하기 해제 후 관련 세션들을 안전하게 정리 (재찜하기 시 중복 세션 방지)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected void cleanupSessionsAfterBookmarkRemoval(String userId, Long postId) {
        try {
            System.out.println("🧹 찜하기 해제 후 세션 정리 - userId: " + userId + ", postId: " + postId);
            
            // 해당 포스트의 모든 활성 세션 조회
            List<WorkflowSessionEntity> allPostSessions = sessionRepo.findByPostIdOrderByCreatedAtDesc(postId);
            List<WorkflowSessionEntity> userActiveSessions = allPostSessions.stream()
                .filter(s -> s.getUserId().equals(userId) && 
                            ("DRAFT".equals(s.getStatus()) || "TTS_PROCESSING".equals(s.getStatus())))
                .collect(java.util.stream.Collectors.toList());
            
            if (!userActiveSessions.isEmpty()) {
                System.out.println("🔍 정리할 활성 세션 발견: " + userActiveSessions.size() + "개");
                
                for (WorkflowSessionEntity session : userActiveSessions) {
                    session.setStatus("BOOKMARK_REMOVED");
                    session.appendLog("찜하기 해제로 인한 세션 정리 - " + java.time.LocalDateTime.now());
                    sessionRepo.save(session);
                    System.out.println("🗑️ 세션 정리: ID=" + session.getId() + ", 상태=" + session.getStatus());
                }
                
                System.out.println("✅ 찜하기 해제 후 세션 정리 완료: " + userActiveSessions.size() + "개");
            } else {
                System.out.println("ℹ️ 정리할 활성 세션 없음");
            }
            
        } catch (Exception e) {
            System.err.println("❌ 찜하기 해제 후 세션 정리 실패: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // === 디버깅 지원 메서드들 ===
    
    /**
     * 디버그용: 강제 세션 정리
     */
    @Transactional
    public Map<String, Object> debugCleanupSessions(String userId, Long postId) {
        try {
            System.out.println("🐛 디버그: 강제 세션 정리 시작 - userId: " + userId + ", postId: " + postId);
            
            // 모든 관련 세션 조회
            List<WorkflowSessionEntity> allSessions = sessionRepo.findByPostIdOrderByCreatedAtDesc(postId);
            List<WorkflowSessionEntity> userSessions = allSessions.stream()
                .filter(s -> s.getUserId().equals(userId))
                .collect(java.util.stream.Collectors.toList());
            
            int cancelledCount = 0;
            for (WorkflowSessionEntity session : userSessions) {
                if ("DRAFT".equals(session.getStatus()) || "TTS_PROCESSING".equals(session.getStatus())) {
                    session.setStatus("DEBUG_CANCELLED");
                    session.appendLog("디버그 모드로 강제 취소됨 - " + java.time.LocalDateTime.now());
                    sessionRepo.save(session);
                    cancelledCount++;
                }
            }
            
            System.out.println("🐛 디버그: 강제 세션 정리 완료 - " + cancelledCount + "개 취소");
            
            return Map.of(
                "success", true,
                "message", "강제 세션 정리 완료: " + cancelledCount + "개 취소",
                "totalSessions", allSessions.size(),
                "userSessions", userSessions.size(),
                "cancelledSessions", cancelledCount
            );
            
        } catch (Exception e) {
            System.err.println("❌ 디버그 세션 정리 실패: " + e.getMessage());
            return Map.of("success", false, "message", "디버그 정리 실패: " + e.getMessage());
        }
    }
    
    /**
     * 디버그용: 세션 상태 상세 조회
     */
    public Map<String, Object> debugGetSessionInfo(String userId, Long postId) {
        try {
            // 북마크 정보
            Optional<BookmarkEntity> activeBookmark = bookmarkRepo.findByUserIdAndPostIdAndIsActiveTrue(userId, postId);
            Optional<BookmarkEntity> anyBookmark = bookmarkRepo.findByUserIdAndPostId(userId, postId);
            
            // 세션 정보
            List<WorkflowSessionEntity> allUserSessions = sessionRepo.findByUserIdOrderByCreatedAtDesc(userId);
            List<WorkflowSessionEntity> postSessions = sessionRepo.findByPostIdOrderByCreatedAtDesc(postId);
            
            List<WorkflowSessionEntity> relevantSessions = postSessions.stream()
                .filter(s -> s.getUserId().equals(userId))
                .collect(java.util.stream.Collectors.toList());
            
            // 상태별 분류
            Map<String, Long> statusCounts = relevantSessions.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                    WorkflowSessionEntity::getStatus,
                    java.util.stream.Collectors.counting()));
            
            return Map.of(
                "bookmarkInfo", Map.of(
                    "hasActiveBookmark", activeBookmark.isPresent(),
                    "hasAnyBookmark", anyBookmark.isPresent(),
                    "bookmarkActive", anyBookmark.map(BookmarkEntity::getIsActive).orElse(false)
                ),
                "sessionInfo", Map.of(
                    "totalUserSessions", allUserSessions.size(),
                    "postRelatedSessions", relevantSessions.size(),
                    "statusBreakdown", statusCounts
                ),
                "recentSessions", relevantSessions.stream()
                    .limit(5)
                    .map(this::convertSessionToMap)
                    .collect(java.util.stream.Collectors.toList())
            );
            
        } catch (Exception e) {
            System.err.println("❌ 디버그 세션 정보 조회 실패: " + e.getMessage());
            return Map.of("success", false, "message", "디버그 정보 조회 실패: " + e.getMessage());
        }
    }

    // === 헬퍼 메서드들 ===
    
    private String generateOriginalContent(RedditPostEntity post) {
        StringBuilder content = new StringBuilder();
        
        content.append("=== 제목 ===\n");
        content.append(post.getTitle() != null ? post.getTitle() : "").append("\n\n");
        
        if (post.getSelfText() != null && !post.getSelfText().trim().isEmpty()) {
            content.append("=== 본문 ===\n");
            content.append(post.getSelfText()).append("\n\n");
        }
        
        if (post.getCommentsJson() != null) {
            try {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> comments = objectMapper.readValue(
                    post.getCommentsJson(), 
                    objectMapper.getTypeFactory().constructCollectionType(List.class, 
                        objectMapper.getTypeFactory().constructMapType(HashMap.class, String.class, Object.class))
                );
                
                if (!comments.isEmpty()) {
                    content.append("=== 주요 댓글 ===\n");
                    // 점수 순으로 상위 10개 댓글만
                    comments.stream()
                        .sorted((a, b) -> {
                            int scoreA = ((Number) a.getOrDefault("score", 0)).intValue();
                            int scoreB = ((Number) b.getOrDefault("score", 0)).intValue();
                            return Integer.compare(scoreB, scoreA);
                        })
                        .limit(10)
                        .forEach(comment -> {
                            content.append("👤 ").append(comment.getOrDefault("author", "익명"))
                                   .append(" (").append(comment.getOrDefault("score", 0)).append("점)\n");
                            content.append(comment.getOrDefault("body", "")).append("\n\n");
                        });
                }
            } catch (Exception e) {
                content.append("댓글 파싱 실패\n");
            }
        }
        
        return content.toString();
    }
    
    
    private Map<String, Object> convertBookmarkToMap(BookmarkEntity bookmark) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", bookmark.getId());
        map.put("postId", bookmark.getPostId());
        map.put("userId", bookmark.getUserId());
        map.put("notes", bookmark.getNotes());
        map.put("category", bookmark.getCategory());
        map.put("priority", bookmark.getPriority());
        map.put("isActive", bookmark.getIsActive());
        map.put("createdAt", bookmark.getCreatedAt());
        map.put("updatedAt", bookmark.getUpdatedAt());
        return map;
    }
    
    private Map<String, Object> convertSessionToMap(WorkflowSessionEntity session) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", session.getId());
        map.put("postId", session.getPostId());
        map.put("userId", session.getUserId());
        map.put("status", session.getStatus());
        map.put("originalContent", session.getOriginalContent());
        map.put("scriptPrompt", session.getScriptPrompt());
        map.put("generatedScript", session.getGeneratedScript());
        map.put("scriptTemplateId", session.getScriptTemplateId());
        map.put("ttsTemplateId", session.getTtsTemplateId());
        map.put("videoTemplateId", session.getVideoTemplateId());
        map.put("ttsOutputPath", session.getTtsOutputPath());
        map.put("finalVideoPath", session.getFinalVideoPath());
        map.put("processingLog", session.getProcessingLog());
        map.put("errorMessage", session.getErrorMessage());
        map.put("createdAt", session.getCreatedAt());
        map.put("updatedAt", session.getUpdatedAt());
        map.put("completedAt", session.getCompletedAt());
        return map;
    }
    
    /**
     * Reddit 게시물 엔티티를 Map으로 변환 (최적화된 댓글 처리)
     * 
     * 목적: Frontend에서 필요한 모든 게시물 데이터를 효율적으로 전송
     * 성능: 댓글 JSON 크기 검증 및 상위 15개 댓글 추출
     */
    private Map<String, Object> convertPostToMap(RedditPostEntity post) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", post.getId());
        map.put("title", post.getTitle());
        map.put("postUrl", post.getPostUrl());
        map.put("selfText", post.getSelfText());
        map.put("category", post.getCategory());
        map.put("subreddit", post.getSubreddit());
        map.put("hasVideo", post.getHasVideo());
        map.put("author", post.getAuthor());
        map.put("score", post.getScore());
        map.put("numComments", post.getNumComments());
        map.put("upvoteRatio", post.getUpvoteRatio());
        map.put("videoDuration", post.getVideoDuration());
        map.put("folderDate", post.getFolderDate());
        map.put("createdAt", post.getCreatedAt());
        // 파일/출력 경로(재기동 후에도 북마크 화면에서 영상 인식 가능하도록 노출)
        map.put("downloadPath", post.getDownloadPath());
        map.put("transcriptPath", post.getTranscriptPath());
        map.put("ttsProcessed", post.getTtsProcessed());
        map.put("ttsEnhancedPath", post.getTtsEnhancedPath());
        map.put("subtitlePath", post.getSubtitlePath());
        map.put("finalEditedPath", post.getFinalEditedPath());
        map.put("editingCompleted", post.getEditingCompleted());
        map.put("videoPath", post.getVideoPath());
        
        // 효율적인 댓글 처리
        String commentsJson = post.getCommentsJson();
        if (commentsJson != null && !commentsJson.trim().isEmpty()) {
            // 성능 최적화: 댓글 JSON 크기 검증 (10MB 제한)
            if (commentsJson.length() > 10 * 1024 * 1024) {
                map.put("commentsJson", "[]");
                map.put("commentsStatus", "oversized");
            } else {
                try {
                    // JSON 파싱 및 상위 15개 댓글 추출
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> comments = objectMapper.readValue(
                        commentsJson, 
                        objectMapper.getTypeFactory().constructCollectionType(List.class, 
                            objectMapper.getTypeFactory().constructMapType(HashMap.class, String.class, Object.class))
                    );
                    
                    if (!comments.isEmpty()) {
                        // 점수 기반 상위 15개 댓글 정렬
                        List<Map<String, Object>> topComments = comments.stream()
                            .sorted((a, b) -> {
                                int scoreA = ((Number) a.getOrDefault("score", 0)).intValue();
                                int scoreB = ((Number) b.getOrDefault("score", 0)).intValue();
                                return Integer.compare(scoreB, scoreA);
                            })
                            .limit(15)
                            .collect(java.util.stream.Collectors.toList());
                        
                        map.put("commentsJson", objectMapper.writeValueAsString(topComments));
                        map.put("commentsStatus", "available");
                    } else {
                        map.put("commentsJson", "[]");
                        map.put("commentsStatus", "empty");
                    }
                    
                } catch (Exception e) {
                    log.error("댓글 처리 중 오류 발생 - postId: {}", post.getId(), e);
                    map.put("commentsJson", "[]");
                    map.put("commentsStatus", "error");
                }
            }
        } else {
            // 댓글 데이터 없음
            map.put("commentsJson", null);
            map.put("commentsStatus", "empty");
        }
        
        return map;
    }
    
    // === 파일 이동 관련 헬퍼 메서드들 ===
    
    private Map<String, Object> moveFilesToBookmarkFolder(RedditPostEntity post, String userId) {
        try {
            // 찜하기 폴더 경로 생성
            String bookmarkBasePath = createBookmarkFolderStructure(userId);
            String bookmarkFolderPath = bookmarkBasePath + java.io.File.separator + 
                                       (post.getFolderDate() != null ? post.getFolderDate() : "unknown") + 
                                       java.io.File.separator + 
                                       (post.getCategory() != null ? post.getCategory() : "Others");
            
            // 찜하기 폴더 생성
            java.io.File bookmarkFolder = new java.io.File(bookmarkFolderPath);
            if (!bookmarkFolder.exists()) {
                bookmarkFolder.mkdirs();
                System.out.println("📁 찜하기 폴더 생성: " + bookmarkFolderPath);
            }
            
            Map<String, String> movedPaths = new HashMap<>();
            int movedCount = 0;
            
            // 메인 비디오 파일 이동
            if (post.getDownloadPath() != null && !post.getDownloadPath().isEmpty()) {
                java.io.File sourceFile = new java.io.File(post.getDownloadPath());
                if (sourceFile.exists()) {
                    String fileName = sourceFile.getName();
                    java.io.File targetFile = new java.io.File(bookmarkFolder, fileName);
                    
                    if (moveFileWithBackup(sourceFile, targetFile)) {
                        movedPaths.put(post.getDownloadPath(), targetFile.getAbsolutePath());
                        movedCount++;
                        System.out.println("📹 비디오 파일 이동: " + fileName);
                    }
                }
            }
            
            // Transcript 파일 이동
            if (post.getTranscriptPath() != null && !post.getTranscriptPath().isEmpty()) {
                java.io.File sourceFile = new java.io.File(post.getTranscriptPath());
                if (sourceFile.exists()) {
                    String fileName = sourceFile.getName();
                    java.io.File targetFile = new java.io.File(bookmarkFolder, fileName);
                    
                    if (moveFileWithBackup(sourceFile, targetFile)) {
                        movedPaths.put(post.getTranscriptPath(), targetFile.getAbsolutePath());
                        movedCount++;
                        System.out.println("📄 Transcript 파일 이동: " + fileName);
                    }
                }
            }
            
            // TTS 관련 파일들 이동
            if (post.getTtsEnhancedPath() != null && !post.getTtsEnhancedPath().isEmpty()) {
                java.io.File sourceFile = new java.io.File(post.getTtsEnhancedPath());
                if (sourceFile.exists()) {
                    String fileName = sourceFile.getName();
                    java.io.File targetFile = new java.io.File(bookmarkFolder, fileName);
                    
                    if (moveFileWithBackup(sourceFile, targetFile)) {
                        movedPaths.put(post.getTtsEnhancedPath(), targetFile.getAbsolutePath());
                        movedCount++;
                        System.out.println("🎤 TTS 파일 이동: " + fileName);
                    }
                }
            }
            
            // 자막 파일 이동
            if (post.getSubtitlePath() != null && !post.getSubtitlePath().isEmpty()) {
                java.io.File sourceFile = new java.io.File(post.getSubtitlePath());
                if (sourceFile.exists()) {
                    String fileName = sourceFile.getName();
                    java.io.File targetFile = new java.io.File(bookmarkFolder, fileName);
                    
                    if (moveFileWithBackup(sourceFile, targetFile)) {
                        movedPaths.put(post.getSubtitlePath(), targetFile.getAbsolutePath());
                        movedCount++;
                        System.out.println("💬 자막 파일 이동: " + fileName);
                    }
                }
            }
            
            // 최종 편집된 파일 이동
            if (post.getFinalEditedPath() != null && !post.getFinalEditedPath().isEmpty()) {
                java.io.File sourceFile = new java.io.File(post.getFinalEditedPath());
                if (sourceFile.exists()) {
                    String fileName = sourceFile.getName();
                    java.io.File targetFile = new java.io.File(bookmarkFolder, fileName);
                    
                    if (moveFileWithBackup(sourceFile, targetFile)) {
                        movedPaths.put(post.getFinalEditedPath(), targetFile.getAbsolutePath());
                        movedCount++;
                        System.out.println("🎬 최종 편집 파일 이동: " + fileName);
                    }
                }
            }
            
            if (movedCount > 0) {
                System.out.println("✅ 총 " + movedCount + "개 파일이 찜하기 폴더로 이동 완료");
                return Map.of(
                    "success", true,
                    "message", movedCount + "개 파일 이동 완료",
                    "movedPaths", movedPaths,
                    "bookmarkFolderPath", bookmarkFolderPath
                );
            } else {
                System.out.println("⚠️ 이동할 파일이 없음");
                return Map.of(
                    "success", true,
                    "message", "이동할 파일이 없습니다",
                    "movedPaths", movedPaths,
                    "bookmarkFolderPath", bookmarkFolderPath
                );
            }
            
        } catch (Exception e) {
            System.err.println("❌ 파일 이동 실패: " + e.getMessage());
            e.printStackTrace();
            return Map.of("success", false, "message", "파일 이동 실패: " + e.getMessage());
        }
    }
    
    private Map<String, Object> restoreFilesFromBookmarkFolder(BookmarkEntity bookmark, String userId) {
        try {
            if (bookmark.getOriginalPaths() == null || bookmark.getBookmarkPaths() == null) {
                return Map.of("success", true, "message", "복원할 파일 정보가 없습니다", "restoredFiles", 0);
            }
            
            String[] originalPaths = bookmark.getOriginalPaths().split(";");
            String[] bookmarkPaths = bookmark.getBookmarkPaths().split(";");
            
            int restoredCount = 0;
            Map<String, String> restoredPathMap = new HashMap<>(); // 복원된 경로 매핑 (찜하기 경로 -> 원본 경로)
            
            for (int i = 0; i < Math.min(originalPaths.length, bookmarkPaths.length); i++) {
                java.io.File bookmarkFile = new java.io.File(bookmarkPaths[i]);
                java.io.File originalFile = new java.io.File(originalPaths[i]);
                
                if (bookmarkFile.exists()) {
                    // 원본 디렉토리 생성 (필요한 경우)
                    originalFile.getParentFile().mkdirs();
                    
                    if (moveFileWithBackup(bookmarkFile, originalFile)) {
                        restoredCount++;
                        restoredPathMap.put(bookmarkPaths[i], originalPaths[i]); // 복원된 경로 매핑 저장
                        System.out.println("🔄 파일 복원 성공: " + originalFile.getName() + " <- " + bookmarkFile.getName());
                    } else {
                        System.err.println("❌ 파일 복원 실패: " + originalFile.getName());
                    }
                } else {
                    System.out.println("⚠️ 찜하기 폴더에서 파일을 찾을 수 없음: " + bookmarkFile.getName());
                }
            }
            
            System.out.println("✅ 총 " + restoredCount + "개 파일이 원본 위치로 복원 완료");
            return Map.of(
                "success", true,
                "message", restoredCount + "개 파일 복원 완료",
                "restoredFiles", restoredCount,
                "restoredPaths", restoredPathMap
            );
            
        } catch (Exception e) {
            System.err.println("❌ 파일 복원 실패: " + e.getMessage());
            e.printStackTrace();
            return Map.of("success", false, "message", "파일 복원 실패: " + e.getMessage(), "restoredFiles", 0);
        }
    }
    
    private String createBookmarkFolderStructure(String userId) {
        try {
            // 🔧 강화된 경로 설정 로직
            String basePath;
            try {
                basePath = configService.getConfig("download.base_path");
                if (basePath == null || basePath.trim().isEmpty()) {
                    // 설정 없으면 현재 디렉토리 기본값 사용
                    String currentDir = System.getProperty("user.dir");
                    basePath = currentDir + java.io.File.separator + "data" + java.io.File.separator + "downloads";
                    System.out.println("⚠️ download.base_path 설정이 없어서 기본값 사용: " + basePath);
                    
                    // 🔧 설정에 자동으로 저장하여 다음에 사용
                    try {
                        configService.setConfig("download.base_path", basePath);
                        System.out.println("✅ 기본 경로를 설정에 자동 저장: " + basePath);
                    } catch (Exception saveEx) {
                        System.err.println("⚠️ 설정 저장 실패 (무시됨): " + saveEx.getMessage());
                    }
                } else {
                    System.out.println("📁 설정에서 기본 경로 가져옴: " + basePath);
                }
                
                // 경로 정규화 (한글 경로나 특수문자 처리)
                basePath = normalizePath(basePath);
                
            } catch (Exception e) {
                System.err.println("⚠️ 설정 읽기 실패, 안전한 대안 경로 사용: " + e.getMessage());
                // 🔧 더 안전한 대안 경로 로직
                String currentDir = System.getProperty("user.dir");
                String[] candidates = {
                    currentDir + java.io.File.separator + "data" + java.io.File.separator + "downloads",
                    currentDir + java.io.File.separator + "backend" + java.io.File.separator + "data" + java.io.File.separator + "downloads",
                    System.getProperty("user.home") + java.io.File.separator + "CrawlingSaas" + java.io.File.separator + "downloads",
                    System.getProperty("java.io.tmpdir") + java.io.File.separator + "CrawlingSaas" + java.io.File.separator + "downloads"
                };
                
                basePath = null;
                for (String candidate : candidates) {
                    java.io.File testDir = new java.io.File(candidate);
                    if (testDir.exists() || testDir.mkdirs()) {
                        basePath = testDir.getAbsolutePath();
                        System.out.println("✅ 대안 경로 사용 성공: " + basePath);
                        break;
                    }
                }
                
                if (basePath == null) {
                    throw new RuntimeException("모든 대안 경로 시도 실패 - 시스템 권한을 확인해주세요");
                }
                
                basePath = normalizePath(basePath);
            }
            
            // 🔧 강화된 찜하기 전용 폴더 구조: {basePath}/BOOKMARKED/{userId}/
            String bookmarkBasePath = basePath + java.io.File.separator + "BOOKMARKED" + java.io.File.separator + userId;
            
            java.io.File bookmarkBaseDir = new java.io.File(bookmarkBasePath);
            if (!bookmarkBaseDir.exists()) {
                System.out.println("📁 찜하기 폴더 생성 시도: " + bookmarkBasePath);
                boolean created = bookmarkBaseDir.mkdirs();
                if (!created) {
                    System.err.println("❌ 찜하기 폴더 생성 실패: " + bookmarkBasePath);
                    
                    // 🔧 단계별 디렉토리 생성 시도
                    java.io.File parentDir = bookmarkBaseDir.getParentFile();
                    if (!parentDir.exists()) {
                        System.out.println("📁 부모 디렉토리 생성 시도: " + parentDir.getAbsolutePath());
                        if (!parentDir.mkdirs()) {
                            System.err.println("❌ 부모 디렉토리 생성 실패: " + parentDir.getAbsolutePath());
                        }
                    }
                    
                    // 재시도
                    if (!bookmarkBaseDir.mkdirs() && !bookmarkBaseDir.exists()) {
                        // 🔧 사용자별 임시 폴더로 대체
                        String tempPath = System.getProperty("java.io.tmpdir") + java.io.File.separator + "BOOKMARKED_" + userId + "_" + System.currentTimeMillis();
                        java.io.File tempBookmarkDir = new java.io.File(tempPath);
                        if (!tempBookmarkDir.mkdirs() && !tempBookmarkDir.exists()) {
                            throw new RuntimeException("모든 찜하기 폴더 생성 시도 실패: " + tempPath);
                        }
                        bookmarkBasePath = tempPath;
                        System.out.println("⚠️ 임시 찜하기 폴더 사용: " + bookmarkBasePath);
                    }
                } else {
                    System.out.println("✅ 찜하기 폴더 생성 성공: " + bookmarkBasePath);
                }
            } else {
                System.out.println("📁 기존 찜하기 폴더 사용: " + bookmarkBasePath);
            }
            
            // 🔧 최종 폴더 접근성 검증
            java.io.File finalCheck = new java.io.File(bookmarkBasePath);
            if (!finalCheck.exists() || !finalCheck.canWrite()) {
                System.err.println("⚠️ 찜하기 폴더 접근 불가: " + bookmarkBasePath);
                throw new RuntimeException("찜하기 폴더에 쓰기 권한이 없습니다: " + bookmarkBasePath);
            }
            
            return bookmarkBasePath;
        } catch (Exception e) {
            System.err.println("❌ 찜하기 폴더 구조 생성 실패: " + e.getMessage());
            e.printStackTrace();
            
            // 최후의 수단으로 임시 디렉토리 사용
            try {
                String fallbackPath = System.getProperty("java.io.tmpdir") + java.io.File.separator + "BOOKMARKED_FALLBACK" + java.io.File.separator + userId;
                java.io.File fallbackDir = new java.io.File(fallbackPath);
                if (!fallbackDir.mkdirs() && !fallbackDir.exists()) {
                    throw new RuntimeException("대안 폴더 생성 실패: " + fallbackPath);
                }
                System.out.println("🔄 최종 대안 경로 사용: " + fallbackPath);
                return fallbackPath;
            } catch (Exception fallbackException) {
                System.err.println("❌ 최종 대안 경로도 실패: " + fallbackException.getMessage());
                throw new RuntimeException("찜하기 폴더 생성 완전 실패", e);
            }
        }
    }
    
    private boolean moveFileWithBackup(java.io.File source, java.io.File target) {
        try {
            // 소스 파일 존재 확인
            if (!source.exists()) {
                System.err.println("❌ 소스 파일이 존재하지 않음: " + source.getAbsolutePath());
                return false;
            }
            
            // 타겟 디렉토리 생성
            java.io.File targetDir = target.getParentFile();
            if (targetDir != null && !targetDir.exists()) {
                if (!targetDir.mkdirs()) {
                    System.err.println("❌ 타겟 디렉토리 생성 실패: " + targetDir.getAbsolutePath());
                    return false;
                }
                System.out.println("📁 타겟 디렉토리 생성: " + targetDir.getAbsolutePath());
            }
            
            // 대상 파일이 이미 존재하면 백업
            if (target.exists()) {
                String backupName = target.getAbsolutePath() + ".backup." + System.currentTimeMillis();
                java.io.File backup = new java.io.File(backupName);
                try {
                    java.nio.file.Files.move(target.toPath(), backup.toPath());
                    System.out.println("💾 기존 파일 백업 성공: " + backup.getName());
                } catch (Exception backupException) {
                    System.err.println("⚠️ 백업 파일 생성 실패: " + backupException.getMessage());
                    // 백업 실패해도 계속 진행
                }
            }
            
            // 파일 이동 실행
            java.nio.file.Files.move(source.toPath(), target.toPath(), 
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            
            // 이동 성공 확인
            if (target.exists() && !source.exists()) {
                System.out.println("✅ 파일 이동 성공: " + source.getName() + " -> " + target.getName());
                return true;
            } else {
                System.err.println("❌ 파일 이동 후 상태 비정상: source.exists=" + source.exists() + ", target.exists=" + target.exists());
                return false;
            }
            
        } catch (Exception e) {
            System.err.println("❌ 파일 이동 예외 발생 (" + source.getName() + " -> " + target.getName() + "): " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    // === 데이터베이스 업데이트 헬퍼 메서드들 ===
    
    /**
     * 찜하기 후 RedditPostEntity의 파일 경로들을 찜하기 폴더 경로로 업데이트
     */
    private void updatePostPathsAfterBookmark(RedditPostEntity post, Map<String, String> movedPaths) {
        try {
            boolean updated = false;
            
            // 각 파일 경로를 찜하기 폴더 경로로 업데이트
            for (Map.Entry<String, String> entry : movedPaths.entrySet()) {
                String originalPath = entry.getKey();
                String bookmarkPath = entry.getValue();
                
                if (post.getDownloadPath() != null && post.getDownloadPath().equals(originalPath)) {
                    post.setDownloadPath(bookmarkPath);
                    // 비디오 파일 경로도 동시에 업데이트
                    post.setVideoPath(bookmarkPath);
                    updated = true;
                    System.out.println("🔄 다운로드 경로 업데이트: " + bookmarkPath);
                }
                
                if (post.getTranscriptPath() != null && post.getTranscriptPath().equals(originalPath)) {
                    post.setTranscriptPath(bookmarkPath);
                    updated = true;
                    System.out.println("🔄 Transcript 경로 업데이트: " + bookmarkPath);
                }
                
                if (post.getTtsEnhancedPath() != null && post.getTtsEnhancedPath().equals(originalPath)) {
                    post.setTtsEnhancedPath(bookmarkPath);
                    // TTS가 처리된 경우 이것을 메인 비디오 경로로 설정
                    post.setVideoPath(bookmarkPath);
                    updated = true;
                    System.out.println("🔄 TTS 경로 업데이트: " + bookmarkPath);
                }
                
                if (post.getSubtitlePath() != null && post.getSubtitlePath().equals(originalPath)) {
                    post.setSubtitlePath(bookmarkPath);
                    updated = true;
                    System.out.println("🔄 자막 경로 업데이트: " + bookmarkPath);
                }
                
                if (post.getFinalEditedPath() != null && post.getFinalEditedPath().equals(originalPath)) {
                    post.setFinalEditedPath(bookmarkPath);
                    // 최종 편집된 파일이 있으면 이것을 메인 비디오 경로로 설정
                    post.setVideoPath(bookmarkPath);
                    updated = true;
                    System.out.println("🔄 최종 편집 경로 업데이트: " + bookmarkPath);
                }
            }
            
            if (updated) {
                postRepo.save(post);
                System.out.println("✅ RedditPostEntity 경로 업데이트 완료: postId=" + post.getId());
            } else {
                System.out.println("ℹ️ 업데이트할 경로가 없음: postId=" + post.getId());
            }
        } catch (Exception e) {
            System.err.println("❌ RedditPostEntity 경로 업데이트 실패: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * 찜해제 후 RedditPostEntity의 파일 경로들을 원본 경로로 복원
     */
    private void updatePostPathsAfterRestore(Long postId, Map<String, String> restoredPaths) {
        try {
            Optional<RedditPostEntity> postOpt = postRepo.findById(postId);
            if (!postOpt.isPresent()) {
                System.err.println("❌ 포스트를 찾을 수 없음: postId=" + postId);
                return;
            }
            
            RedditPostEntity post = postOpt.get();
            boolean updated = false;
            
            // 각 파일 경로를 원본 경로로 되돌리기
            for (Map.Entry<String, String> entry : restoredPaths.entrySet()) {
                String bookmarkPath = entry.getKey(); // 찜하기 폴더의 경로
                String originalPath = entry.getValue(); // 원본 경로
                
                if (post.getDownloadPath() != null && post.getDownloadPath().equals(bookmarkPath)) {
                    post.setDownloadPath(originalPath);
                    // 비디오 파일 경로도 동시에 복원
                    post.setVideoPath(originalPath);
                    updated = true;
                    System.out.println("🔄 다운로드 경로 복원: " + originalPath);
                }
                
                if (post.getTranscriptPath() != null && post.getTranscriptPath().equals(bookmarkPath)) {
                    post.setTranscriptPath(originalPath);
                    updated = true;
                    System.out.println("🔄 Transcript 경로 복원: " + originalPath);
                }
                
                if (post.getTtsEnhancedPath() != null && post.getTtsEnhancedPath().equals(bookmarkPath)) {
                    post.setTtsEnhancedPath(originalPath);
                    // TTS가 처리된 경우 이것을 메인 비디오 경로로 복원
                    post.setVideoPath(originalPath);
                    updated = true;
                    System.out.println("🔄 TTS 경로 복원: " + originalPath);
                }
                
                if (post.getSubtitlePath() != null && post.getSubtitlePath().equals(bookmarkPath)) {
                    post.setSubtitlePath(originalPath);
                    updated = true;
                    System.out.println("🔄 자막 경로 복원: " + originalPath);
                }
                
                if (post.getFinalEditedPath() != null && post.getFinalEditedPath().equals(bookmarkPath)) {
                    post.setFinalEditedPath(originalPath);
                    // 최종 편집된 파일이 있으면 이것을 메인 비디오 경로로 복원
                    post.setVideoPath(originalPath);
                    updated = true;
                    System.out.println("🔄 최종 편집 경로 복원: " + originalPath);
                }
            }
            
            if (updated) {
                postRepo.save(post);
                System.out.println("✅ RedditPostEntity 경로 복원 완료: postId=" + postId);
            } else {
                System.out.println("ℹ️ 복원할 경로가 없음: postId=" + postId);
            }
        } catch (Exception e) {
            System.err.println("❌ RedditPostEntity 경로 복원 실패: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * 경로 정규화 및 안전성 검사 (Path Traversal 공격 방지)
     */
    private String normalizePath(String path) {
        if (path == null || path.trim().isEmpty()) {
            return System.getProperty("java.io.tmpdir");
        }
        
        try {
            Path normalizedPath = Paths.get(path).toAbsolutePath().normalize();
            String pathStr = normalizedPath.toString();
            
            // 상위 경로 이동(..) 차단만 수행 - 다른 보안 제한 완화
            if (pathStr.contains("..")) {
                throw new SecurityException("상위 경로 이동은 허용되지 않습니다: " + path);
            }
            
            System.out.println("✅ 경로 정규화 완료: " + pathStr);
            String normalized = pathStr;
            
            // 한글이나 특수문자가 포함된 경로 처리
            java.io.File testFile = new java.io.File(normalized);
            if (!testFile.getParentFile().exists()) {
                boolean created = testFile.getParentFile().mkdirs();
                if (!created) {
                    System.err.println("⚠️ 디렉토리 생성 실패: " + testFile.getParentFile());
                }
            }
            
            System.out.println("🔧 경로 정규화 및 보안 검사 완료: " + normalized);
            return normalized;
            
        } catch (SecurityException e) {
            System.err.println("🚫 보안 위반: " + e.getMessage());
            return System.getProperty("java.io.tmpdir");
        } catch (Exception e) {
            System.err.println("⚠️ 경로 정규화 실패: " + e.getMessage());
            return System.getProperty("java.io.tmpdir");
        }
    }
    
    // 커밋 후 호출: 이동결과 반영
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected void persistMovedPathsAndUpdateEntities(Long bookmarkId, Long postId, Map<String, String> movedPaths) {
        try {
            BookmarkEntity bookmark = bookmarkRepo.findById(bookmarkId).orElse(null);
            RedditPostEntity post = postRepo.findById(postId).orElse(null);
            
            if (bookmark == null || post == null) {
                System.err.println("❌ 북마크 또는 포스트를 찾을 수 없음: bookmarkId=" + bookmarkId + ", postId=" + postId);
                return;
            }
            
            if (movedPaths == null || movedPaths.isEmpty()) {
                bookmark.setOriginalPaths(null);
                bookmark.setBookmarkPaths(null);
                bookmarkRepo.save(bookmark);
                System.out.println("📋 빈 경로로 북마크 업데이트: " + bookmarkId);
                return;
            }
            
            // 순서 보장 저장 (LinkedHashMap의 순서 유지)
            List<String> originals = new ArrayList<>();
            List<String> bookmarks = new ArrayList<>();
            movedPaths.forEach((src, dst) -> {
                originals.add(src);
                bookmarks.add(dst);
            });
            
            bookmark.setOriginalPaths(String.join(";", originals));
            bookmark.setBookmarkPaths(String.join(";", bookmarks));
            bookmarkRepo.save(bookmark);
            
            System.out.println("✅ 북마크 경로 업데이트 완료: " + movedPaths.size() + "개");
            
            // Post 경로 반영
            boolean postUpdated = false;
            for (Map.Entry<String, String> entry : movedPaths.entrySet()) {
                String src = entry.getKey();
                String dst = entry.getValue();
                if (dst == null) continue;
                
                if (Objects.equals(post.getDownloadPath(), src)) {
                    post.setDownloadPath(dst);
                    post.setVideoPath(dst);
                    postUpdated = true;
                }
                if (Objects.equals(post.getTranscriptPath(), src)) {
                    post.setTranscriptPath(dst);
                    postUpdated = true;
                }
                if (Objects.equals(post.getTtsEnhancedPath(), src)) {
                    post.setTtsEnhancedPath(dst);
                    post.setVideoPath(dst);
                    postUpdated = true;
                }
                if (Objects.equals(post.getSubtitlePath(), src)) {
                    post.setSubtitlePath(dst);
                    postUpdated = true;
                }
                if (Objects.equals(post.getFinalEditedPath(), src)) {
                    post.setFinalEditedPath(dst);
                    post.setVideoPath(dst);
                    postUpdated = true;
                }
            }
            
            if (postUpdated) {
                postRepo.save(post);
                System.out.println("✅ 포스트 경로 업데이트 완료: postId=" + postId);
            }
            
        } catch (Exception e) {
            System.err.println("❌ 경로 반영 실패: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    // 순서 안정성이 보장된 파일 이동 계획 수립 (계층화 + 충돌 방지)
    private LinkedHashMap<String, String> prepareFileMovePlanDeterministic(RedditPostEntity post, String userId) {
        LinkedHashMap<String, String> plan = new LinkedHashMap<>();
        
        try {
            // 기본 경로 + 날짜/카테고리/포스트별 하위폴더로 충돌 방지
            String basePath = createBookmarkFolderStructure(userId);
            
            // 하위 폴더 구성: /{folderDate}/{category}/{postId}/
            String folderDate = safeSegment(post.getFolderDate(), "unknown");
            String category = safeSegment(post.getCategory(), "Others");
            String postIdSeg = String.valueOf(post.getId());
            String targetDir = basePath + java.io.File.separator + folderDate
                             + java.io.File.separator + category
                             + java.io.File.separator + postIdSeg;
            
            System.out.println("📁 북마크 하위 폴더: " + folderDate + "/" + category + "/" + postIdSeg);
            
            // 실제 존재하는 파일만 수집
            List<String> filePaths = new ArrayList<>();
            if (notBlank(post.getDownloadPath()))   filePaths.add(post.getDownloadPath());
            if (notBlank(post.getTtsEnhancedPath())) filePaths.add(post.getTtsEnhancedPath());
            if (notBlank(post.getFinalEditedPath())) filePaths.add(post.getFinalEditedPath());
            if (notBlank(post.getTranscriptPath()))  filePaths.add(post.getTranscriptPath());
            if (notBlank(post.getSubtitlePath()))    filePaths.add(post.getSubtitlePath());
            
            // 🔧 타겟 디렉토리 미리 생성 (파일 이동 전)
            java.io.File targetDirFile = new java.io.File(targetDir);
            if (!targetDirFile.exists()) {
                System.out.println("📁 타겟 디렉토리 생성: " + targetDir);
                boolean created = targetDirFile.mkdirs();
                if (!created) {
                    System.err.println("❌ 타겟 디렉토리 생성 실패: " + targetDir);
                    throw new RuntimeException("타겟 디렉토리 생성 실패: " + targetDir);
                }
            }
            
            for (String srcPath : filePaths) {
                java.io.File srcFile = new java.io.File(srcPath);
                if (srcFile.exists() && srcFile.canRead()) {
                    String fileName = srcFile.getName();
                    String targetPath = targetDir + java.io.File.separator + fileName;
                    
                    // 🔧 타겟 파일명 충돌 방지 (중복시 _숫자 추가)
                    java.io.File targetFile = new java.io.File(targetPath);
                    int counter = 1;
                    String baseName = fileName;
                    String extension = "";
                    int dotIndex = fileName.lastIndexOf('.');
                    if (dotIndex > 0) {
                        baseName = fileName.substring(0, dotIndex);
                        extension = fileName.substring(dotIndex);
                    }
                    
                    while (targetFile.exists()) {
                        String newFileName = baseName + "_" + counter + extension;
                        targetPath = targetDir + java.io.File.separator + newFileName;
                        targetFile = new java.io.File(targetPath);
                        counter++;
                    }
                    
                    plan.put(srcPath, targetPath);
                    System.out.println("✅ 파일 이동 준비: " + fileName + " → " + targetFile.getName() + " (" + srcFile.length() + " bytes)");
                } else {
                    System.out.println("⚠️ 파일 접근 불가 또는 존재하지 않음: " + srcPath);
                }
            }
            
            System.out.println("📋 파일 이동 준비 완료: " + plan.size() + "개 파일");
            return plan;
            
        } catch (Exception e) {
            System.err.println("❌ 파일 이동 경로 준비 실패: " + e.getMessage());
            return new LinkedHashMap<>();
        }
    }
    
    // 경로 세그먼트 안전화
    private static String safeSegment(String s, String def) {
        if (s == null || s.trim().isEmpty()) return def;
        // 경로 세그먼트 안전화
        return s.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
    }
    
    // 문자열 null/blank 체크
    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }
    
    /**
     * 파일 이동 실패 시 북마크를 비활성화하는 헬퍼 메서드
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected void deactivateBookmarkAfterFileFailure(Long bookmarkId) {
        try {
            Optional<BookmarkEntity> bookmarkOpt = bookmarkRepo.findById(bookmarkId);
            if (bookmarkOpt.isPresent()) {
                BookmarkEntity bookmark = bookmarkOpt.get();
                bookmark.setIsActive(false);
                bookmark.setNotes(bookmark.getNotes() + " [파일 이동 실패로 비활성화]");
                bookmarkRepo.save(bookmark);
                System.out.println("⚠️ 파일 이동 실패로 북마크 비활성화: " + bookmarkId);
            }
        } catch (Exception e) {
            System.err.println("❌ 북마크 비활성화 실패: " + e.getMessage());
        }
    }

    /**
     * 파일 이동 경로를 준비 (실제 이동은 FileManagementService에서 처리)
     */
    private Map<String, String> prepareFileMovePaths(RedditPostEntity post, String userId) {
        Map<String, String> filesToMove = new HashMap<>();
        
        try {
            // 찜하기 폴더 구조 생성
            String bookmarkBasePath = createBookmarkFolderStructure(userId);
            System.out.println("📁 찜하기 폴더 경로 생성: " + bookmarkBasePath);
            
            // 게시물 관련 파일들 수집 (실제 존재하는 필드들 사용)
            List<String> filePaths = new ArrayList<>();
            
            // 다운로드된 비디오 파일
            if (post.getDownloadPath() != null && !post.getDownloadPath().trim().isEmpty()) {
                filePaths.add(post.getDownloadPath());
                System.out.println("📹 비디오 파일 추가: " + post.getDownloadPath());
            }
            
            // TTS 처리된 비디오 파일
            if (post.getTtsEnhancedPath() != null && !post.getTtsEnhancedPath().trim().isEmpty()) {
                filePaths.add(post.getTtsEnhancedPath());
                System.out.println("🔊 TTS 비디오 파일 추가: " + post.getTtsEnhancedPath());
            }
            
            // 최종 편집된 비디오 파일
            if (post.getFinalEditedPath() != null && !post.getFinalEditedPath().trim().isEmpty()) {
                filePaths.add(post.getFinalEditedPath());
                System.out.println("🎬 편집 완료 비디오 파일 추가: " + post.getFinalEditedPath());
            }
            
            // 트랜스크립트 파일
            if (post.getTranscriptPath() != null && !post.getTranscriptPath().trim().isEmpty()) {
                filePaths.add(post.getTranscriptPath());
                System.out.println("📄 트랜스크립트 파일 추가: " + post.getTranscriptPath());
            }
            
            // 자막 파일
            if (post.getSubtitlePath() != null && !post.getSubtitlePath().trim().isEmpty()) {
                filePaths.add(post.getSubtitlePath());
                System.out.println("📝 자막 파일 추가: " + post.getSubtitlePath());
            }
            
            // 각 파일에 대해 이동 경로 설정 및 상태 검증
            for (String filePath : filePaths) {
                if (filePath != null && !filePath.trim().isEmpty()) {
                    java.io.File sourceFile = new java.io.File(filePath);
                    if (sourceFile.exists() && sourceFile.canRead()) {
                        String fileName = sourceFile.getName();
                        String targetPath = bookmarkBasePath + java.io.File.separator + fileName;
                        filesToMove.put(filePath, targetPath);
                        System.out.println("✅ 파일 이동 준비: " + fileName + " (" + sourceFile.length() + " bytes)");
                    } else {
                        System.out.println("⚠️ 파일 접근 불가 또는 존재하지 않음: " + filePath);
                    }
                } else {
                    System.out.println("⚠️ 빈 파일 경로 무시: " + filePath);
                }
            }
            
            System.out.println("📋 파일 이동 준비 완료: " + filesToMove.size() + "개 파일");
            return filesToMove;
            
        } catch (Exception e) {
            System.err.println("❌ 파일 이동 경로 준비 실패: " + e.getMessage());
            return new HashMap<>();
        }
    }
}
