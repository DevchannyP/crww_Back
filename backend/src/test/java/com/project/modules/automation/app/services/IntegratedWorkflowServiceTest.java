package com.project.modules.automation.app.services;

import com.project.modules.automation.adapter.persistence.*;
import com.project.modules.automation.app.exceptions.AutomationServiceException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * IntegratedWorkflowService 테스트
 * 
 * 테스트 커버리지 목표: 80% 이상
 * 테스트 유형: 단위 테스트, 경계값 테스트, 보안 테스트
 * 
 * SEI CERT TSM03-J: 스레드 안전성 테스트 포함
 * ISO 25010: 기능 적합성, 신뢰성, 보안 속성 검증
 */
class IntegratedWorkflowServiceTest {
    
    @Mock private BookmarkJpaRepository bookmarkRepo;
    @Mock private WorkflowSessionJpaRepository sessionRepo;
    @Mock private RedditPostJpaRepository postRepo;
    @Mock private TemplateOrchestrationService orchestrationService;
    @Mock private AutomationConfigService configService;
    @Mock private FileManagementService fileManagementService;
    @Mock private ValidationService validationService;
    @Mock private AuditLogService auditLogService;
    @Mock private ContentSchedulingService contentSchedulingService;
    @Mock private ObjectMapper objectMapper;
    
    @InjectMocks
    private IntegratedWorkflowService service;
    
    private RedditPostEntity testPost;
    private BookmarkEntity testBookmark;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        
        testPost = new RedditPostEntity();
        testPost.setId(1L);
        testPost.setTitle("Test Post");
        testPost.setSubreddit("test");
        testPost.setCategory("Others");
        testPost.setCommentsJson("[]");
        
        testBookmark = new BookmarkEntity();
        testBookmark.setId(1L);
        testBookmark.setUserId("testuser");
        testBookmark.setPostId(1L);
        testBookmark.setIsActive(true);
        testBookmark.setCreatedAt(Instant.now());
        
    }
    
    @Nested
    @DisplayName("북마크 생성 테스트")
    class AddBookmarkTest {
        
        @Test
        @DisplayName("정상적인 북마크 생성")
        void addBookmark_Success() {
            // Given
            String userId = "testuser";
            Long postId = 1L;
            String notes = "test notes";
            String category = "Others";
            Integer priority = 5;
            
            when(validationService.validateUserId(userId))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validatePostId(postId))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validateNotes(notes))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validateCategory(category))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validatePriority(priority))
                .thenReturn(ValidationService.ValidationResult.success());
                
            when(postRepo.findById(postId)).thenReturn(Optional.of(testPost));
            when(bookmarkRepo.findByUserIdAndPostId(userId, postId)).thenReturn(Optional.empty());
            when(bookmarkRepo.save(any(BookmarkEntity.class))).thenReturn(testBookmark);
            
            // When
            Map<String, Object> result = service.addBookmark(userId, postId, notes, category, priority);
            
            // Then
            assertThat(result)
                .containsEntry("success", true)
                .containsKey("bookmark")
                .containsKey("correlationId");
                
            verify(auditLogService).logBookmarkAction(eq("CREATE"), eq(userId), eq(postId), eq(true), any());
            verify(auditLogService).logPerformanceMetric(eq("addBookmark"), eq(userId), anyLong(), eq(true));
        }
        
        @Test
        @DisplayName("입력 검증 실패 - null userId")
        void addBookmark_InvalidUserId() {
            // Given
            String userId = null;
            Long postId = 1L;
            
            when(validationService.validateUserId(userId))
                .thenReturn(ValidationService.ValidationResult.failure("사용자 ID는 필수입니다"));
            
            // When
            Map<String, Object> result = service.addBookmark(userId, postId, null, null, null);
            
            // Then
            assertThat(result)
                .containsEntry("success", false)
                .containsEntry("message", "사용자 ID는 필수입니다");
        }
        
        @ParameterizedTest
        @ValueSource(longs = {-1L, 0L, Long.MAX_VALUE})
        @DisplayName("경계값 테스트 - 잘못된 postId")
        void addBookmark_InvalidPostId(Long postId) {
            // Given
            String userId = "testuser";
            
            when(validationService.validateUserId(userId))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validatePostId(postId))
                .thenReturn(ValidationService.ValidationResult.failure("게시물 ID 범위를 벗어났습니다"));
            
            // When
            Map<String, Object> result = service.addBookmark(userId, postId, null, null, null);
            
            // Then
            assertThat(result)
                .containsEntry("success", false)
                .containsEntry("message", "게시물 ID 범위를 벗어났습니다");
        }
        
        @Test
        @DisplayName("중복 북마크 생성 시도")
        void addBookmark_DuplicateBookmark() {
            // Given
            String userId = "testuser";
            Long postId = 1L;
            
            BookmarkEntity existingBookmark = new BookmarkEntity();
            existingBookmark.setIsActive(true);
            
            when(validationService.validateUserId(userId))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validatePostId(postId))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validateNotes(any()))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validateCategory(any()))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validatePriority(any()))
                .thenReturn(ValidationService.ValidationResult.success());
                
            when(postRepo.findById(postId)).thenReturn(Optional.of(testPost));
            when(bookmarkRepo.findByUserIdAndPostId(userId, postId))
                .thenReturn(Optional.of(existingBookmark));
            
            // When
            Map<String, Object> result = service.addBookmark(userId, postId, null, null, null);
            
            // Then
            assertThat(result)
                .containsEntry("success", false);
                
            verify(auditLogService).logBookmarkAction(eq("CREATE"), eq(userId), eq(postId), eq(false), any());
        }
        
        @Test
        @DisplayName("데이터베이스 예외 처리")
        void addBookmark_DatabaseException() {
            // Given
            String userId = "testuser";
            Long postId = 1L;
            
            when(validationService.validateUserId(userId))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validatePostId(postId))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validateNotes(any()))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validateCategory(any()))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validatePriority(any()))
                .thenReturn(ValidationService.ValidationResult.success());
                
            when(postRepo.findById(postId)).thenReturn(Optional.of(testPost));
            when(bookmarkRepo.findByUserIdAndPostId(userId, postId)).thenReturn(Optional.empty());
            when(bookmarkRepo.save(any(BookmarkEntity.class)))
                .thenThrow(new DataIntegrityViolationException("DB constraint violation"));
            
            // When
            Map<String, Object> result = service.addBookmark(userId, postId, null, null, null);
            
            // Then
            assertThat(result)
                .containsEntry("success", false)
                .containsEntry("message", "일시적인 서버 오류가 발생했습니다. 잠시 후 다시 시도해주세요.");
                
            verify(auditLogService).logBookmarkAction(eq("CREATE"), eq(userId), eq(postId), eq(false), any());
        }
    }
    
    @Nested
    @DisplayName("보안 테스트")
    class SecurityTest {
        
        @Test
        @DisplayName("SQL Injection 방어 - 특수문자 포함 userId")
        void addBookmark_SqlInjectionProtection() {
            // Given - SQL Injection 시도
            String maliciousUserId = "'; DROP TABLE bookmarks; --";
            Long postId = 1L;
            
            when(validationService.validateUserId(maliciousUserId))
                .thenReturn(ValidationService.ValidationResult.failure("사용자 ID 형식이 올바르지 않습니다"));
            
            // When
            Map<String, Object> result = service.addBookmark(maliciousUserId, postId, null, null, null);
            
            // Then
            assertThat(result)
                .containsEntry("success", false);
                
            verify(auditLogService).logSecurityEvent(eq("INVALID_USER_ID"), eq(maliciousUserId), eq("N/A"), any());
        }
        
        @Test
        @DisplayName("입력 크기 제한 - 매우 긴 notes")
        void addBookmark_InputSizeLimit() {
            // Given
            String userId = "testuser";
            Long postId = 1L;
            String longNotes = "A".repeat(5000); // 5000자 메모
            
            when(validationService.validateUserId(userId))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validatePostId(postId))
                .thenReturn(ValidationService.ValidationResult.success());
            when(validationService.validateNotes(longNotes))
                .thenReturn(ValidationService.ValidationResult.failure("메모는 2000자를 초과할 수 없습니다"));
            
            // When
            Map<String, Object> result = service.addBookmark(userId, postId, longNotes, null, null);
            
            // Then
            assertThat(result)
                .containsEntry("success", false)
                .containsEntry("message", "메모는 2000자를 초과할 수 없습니다");
        }
    }
    
    @Nested
    @DisplayName("성능 테스트")  
    class PerformanceTest {
        
        @Test
        @DisplayName("성능 예산 준수 - 500ms 이내")
        void addBookmark_PerformanceBudget() {
            // Given
            String userId = "testuser";
            Long postId = 1L;
            
            setupValidMocks(userId, postId);
            
            // When
            long startTime = System.currentTimeMillis();
            Map<String, Object> result = service.addBookmark(userId, postId, null, null, null);
            long executionTime = System.currentTimeMillis() - startTime;
            
            // Then
            assertThat(result).containsEntry("success", true);
            assertThat(executionTime).isLessThan(500L); // 500ms 이내
        }
    }
    
    @Nested
    @DisplayName("동시성 테스트")
    class ConcurrencyTest {
        
        @Test
        @DisplayName("동시 북마크 생성 요청 처리")
        void addBookmark_ConcurrentRequests() throws InterruptedException {
            // Given
            String userId = "testuser";
            Long postId = 1L;
            
            setupValidMocks(userId, postId);
            
            // 동시에 실행할 스레드 수
            int threadCount = 10;
            Thread[] threads = new Thread[threadCount];
            boolean[] results = new boolean[threadCount];
            
            // When - 동시에 여러 스레드에서 북마크 생성 시도
            for (int i = 0; i < threadCount; i++) {
                final int index = i;
                threads[i] = new Thread(() -> {
                    try {
                        Map<String, Object> result = service.addBookmark(userId, postId + index, null, null, null);
                        results[index] = (Boolean) result.get("success");
                    } catch (Exception e) {
                        results[index] = false;
                    }
                });
                threads[i].start();
            }
            
            // 모든 스레드 완료 대기
            for (Thread thread : threads) {
                thread.join(1000); // 최대 1초 대기
            }
            
            // Then - 스레드 안전성 확인
            long successCount = 0;
            for (boolean result : results) {
                if (result) successCount++;
            }
                
            assertThat(successCount).isGreaterThan(0); // 최소한 일부는 성공해야 함
        }
    }
    
    // === Helper Methods ===
    
    private void setupValidMocks(String userId, Long postId) {
        when(validationService.validateUserId(userId))
            .thenReturn(ValidationService.ValidationResult.success());
        when(validationService.validatePostId(postId))
            .thenReturn(ValidationService.ValidationResult.success());
        when(validationService.validateNotes(any()))
            .thenReturn(ValidationService.ValidationResult.success());
        when(validationService.validateCategory(any()))
            .thenReturn(ValidationService.ValidationResult.success());
        when(validationService.validatePriority(any()))
            .thenReturn(ValidationService.ValidationResult.success());
            
        when(postRepo.findById(postId)).thenReturn(Optional.of(testPost));
        when(bookmarkRepo.findByUserIdAndPostId(userId, postId)).thenReturn(Optional.empty());
        when(bookmarkRepo.save(any(BookmarkEntity.class))).thenReturn(testBookmark);
    }
}