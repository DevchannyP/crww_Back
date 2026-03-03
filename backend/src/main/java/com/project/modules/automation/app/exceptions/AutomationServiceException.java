package com.project.modules.automation.app.exceptions;

/**
 * 자동화 서비스 예외 클래스
 * 
 * 설계 원칙:
 * - 비즈니스 예외와 시스템 예외 구분
 * - 사용자 친화적 메시지와 기술적 상세정보 분리
 * - 보안 정보 노출 방지
 * 
 * SEI CERT ERR07-J 준수: 예외 정보 노출 최소화
 */
public class AutomationServiceException extends Exception {
    
    /**
     * 예외 유형 분류 (ISO/IEC 25010 오류 처리)
     */
    public enum ErrorType {
        // 비즈니스 로직 오류 (4xx 레벨)
        VALIDATION_ERROR("입력 값이 올바르지 않습니다"),
        DUPLICATE_RESOURCE("이미 존재하는 리소스입니다"), 
        RESOURCE_NOT_FOUND("요청한 리소스를 찾을 수 없습니다"),
        BUSINESS_RULE_VIOLATION("비즈니스 규칙에 위배됩니다"),
        
        // 시스템 오류 (5xx 레벨)
        DATABASE_ERROR("일시적인 데이터베이스 오류가 발생했습니다"),
        EXTERNAL_SERVICE_ERROR("외부 서비스 연동 중 오류가 발생했습니다"),
        FILE_SYSTEM_ERROR("파일 처리 중 오류가 발생했습니다"),
        CONFIGURATION_ERROR("시스템 설정 오류가 발생했습니다"),
        
        // 보안 관련 오류
        SECURITY_VIOLATION("접근 권한이 없습니다"),
        RATE_LIMIT_EXCEEDED("요청 한도를 초과했습니다");
        
        private final String userMessage;
        
        ErrorType(String userMessage) {
            this.userMessage = userMessage;
        }
        
        public String getUserMessage() {
            return userMessage;
        }
    }
    
    private final ErrorType errorType;
    private final String userMessage;
    private final String technicalDetail;
    private final String correlationId;
    
    /**
     * 생성자 - 사용자 메시지와 기술적 상세정보 분리
     */
    public AutomationServiceException(ErrorType errorType, String technicalDetail, String correlationId) {
        super(errorType.getUserMessage() + " [" + correlationId + "]");
        this.errorType = errorType;
        this.userMessage = errorType.getUserMessage();
        this.technicalDetail = technicalDetail;
        this.correlationId = correlationId;
    }
    
    public AutomationServiceException(ErrorType errorType, String technicalDetail, String correlationId, Throwable cause) {
        super(errorType.getUserMessage() + " [" + correlationId + "]", cause);
        this.errorType = errorType;
        this.userMessage = errorType.getUserMessage();
        this.technicalDetail = technicalDetail;
        this.correlationId = correlationId;
    }
    
    // === Getters ===
    
    public ErrorType getErrorType() {
        return errorType;
    }
    
    public String getUserMessage() {
        return userMessage;
    }
    
    public String getTechnicalDetail() {
        return technicalDetail;
    }
    
    public String getCorrelationId() {
        return correlationId;
    }
    
    /**
     * HTTP 상태 코드 매핑
     */
    public int getHttpStatusCode() {
        switch (errorType) {
            case VALIDATION_ERROR:
            case BUSINESS_RULE_VIOLATION:
                return 400; // Bad Request
                
            case SECURITY_VIOLATION:
                return 403; // Forbidden
                
            case RESOURCE_NOT_FOUND:
                return 404; // Not Found
                
            case DUPLICATE_RESOURCE:
                return 409; // Conflict
                
            case RATE_LIMIT_EXCEEDED:
                return 429; // Too Many Requests
                
            case DATABASE_ERROR:
            case EXTERNAL_SERVICE_ERROR:
            case FILE_SYSTEM_ERROR:
            case CONFIGURATION_ERROR:
            default:
                return 500; // Internal Server Error
        }
    }
    
    /**
     * 재시도 가능 여부 판단 (Circuit Breaker 패턴 지원)
     */
    public boolean isRetryable() {
        switch (errorType) {
            case DATABASE_ERROR:
            case EXTERNAL_SERVICE_ERROR:
                return true;
                
            case VALIDATION_ERROR:
            case DUPLICATE_RESOURCE:
            case RESOURCE_NOT_FOUND:
            case BUSINESS_RULE_VIOLATION:
            case SECURITY_VIOLATION:
            case FILE_SYSTEM_ERROR:
            case CONFIGURATION_ERROR:
            case RATE_LIMIT_EXCEEDED:
            default:
                return false;
        }
    }
}