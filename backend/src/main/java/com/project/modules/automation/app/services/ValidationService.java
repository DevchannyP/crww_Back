package com.project.modules.automation.app.services;

import org.springframework.stereotype.Service;
import java.util.regex.Pattern;

/**
 * 입력 검증 서비스
 * 
 * 성능 예산: 검증당 < 1ms
 * 보안 수준: OWASP ASVS L2 준수
 * 
 * 위험요소:
 * - ReDoS 공격 가능성 (정규식 복잡도 제한)
 * - 메모리 사용량 (큰 문자열 검증 시)
 * 
 * 가정:
 * - UTF-8 인코딩 환경
 * - 최대 입력 크기 제한 적용
 */
@Service
public class ValidationService {
    
    // SEI CERT IDS03-J: 정규식 복잡도 제한으로 ReDoS 방지
    private static final Pattern USER_ID_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{1,50}$");
    private static final Pattern CATEGORY_PATTERN = Pattern.compile("^[a-zA-Z0-9가-힣\\s_-]{0,100}$");
    
    // 범위 상수 (Magic Number 제거)
    private static final long MIN_POST_ID = 1L;
    private static final long MAX_POST_ID = Long.MAX_VALUE - 1000L; // 안전 마진
    private static final int MAX_NOTES_LENGTH = 2000;
    private static final int MIN_PRIORITY = 0;
    private static final int MAX_PRIORITY = 10;
    
    /**
     * 사용자 ID 검증
     * @param userId 검증할 사용자 ID
     * @return ValidationResult 검증 결과
     */
    public ValidationResult validateUserId(String userId) {
        if (userId == null || userId.trim().isEmpty()) {
            return ValidationResult.failure("사용자 ID는 필수입니다");
        }
        
        if (!USER_ID_PATTERN.matcher(userId.trim()).matches()) {
            return ValidationResult.failure("사용자 ID 형식이 올바르지 않습니다 (영문, 숫자, -, _ 만 허용, 1-50자)");
        }
        
        return ValidationResult.success();
    }
    
    /**
     * 게시물 ID 검증 (OWASP ASVS 5.1.3 준수)
     * @param postId 검증할 게시물 ID
     * @return ValidationResult 검증 결과
     */
    public ValidationResult validatePostId(Long postId) {
        if (postId == null) {
            return ValidationResult.failure("게시물 ID는 필수입니다");
        }
        
        if (postId < MIN_POST_ID || postId > MAX_POST_ID) {
            return ValidationResult.failure("게시물 ID 범위를 벗어났습니다");
        }
        
        return ValidationResult.success();
    }
    
    /**
     * 카테고리 검증
     * @param category 검증할 카테고리
     * @return ValidationResult 검증 결과
     */
    public ValidationResult validateCategory(String category) {
        // null/empty는 허용 (기본값 설정됨)
        if (category == null || category.isEmpty()) {
            return ValidationResult.success();
        }
        
        if (!CATEGORY_PATTERN.matcher(category).matches()) {
            return ValidationResult.failure("카테고리 형식이 올바르지 않습니다");
        }
        
        return ValidationResult.success();
    }
    
    /**
     * 메모 검증
     * @param notes 검증할 메모
     * @return ValidationResult 검증 결과  
     */
    public ValidationResult validateNotes(String notes) {
        if (notes == null) {
            return ValidationResult.success();
        }
        
        if (notes.length() > MAX_NOTES_LENGTH) {
            return ValidationResult.failure("메모는 " + MAX_NOTES_LENGTH + "자를 초과할 수 없습니다");
        }
        
        return ValidationResult.success();
    }
    
    /**
     * 우선순위 검증
     * @param priority 검증할 우선순위
     * @return ValidationResult 검증 결과
     */
    public ValidationResult validatePriority(Integer priority) {
        if (priority == null) {
            return ValidationResult.success(); // 기본값 적용
        }
        
        if (priority < MIN_PRIORITY || priority > MAX_PRIORITY) {
            return ValidationResult.failure("우선순위는 " + MIN_PRIORITY + "-" + MAX_PRIORITY + " 범위여야 합니다");
        }
        
        return ValidationResult.success();
    }
    
    /**
     * 검증 결과 클래스
     */
    public static class ValidationResult {
        private final boolean valid;
        private final String errorMessage;
        
        private ValidationResult(boolean valid, String errorMessage) {
            this.valid = valid;
            this.errorMessage = errorMessage;
        }
        
        public static ValidationResult success() {
            return new ValidationResult(true, null);
        }
        
        public static ValidationResult failure(String errorMessage) {
            return new ValidationResult(false, errorMessage);
        }
        
        public boolean isValid() {
            return valid;
        }
        
        public String getErrorMessage() {
            return errorMessage;
        }
    }
}