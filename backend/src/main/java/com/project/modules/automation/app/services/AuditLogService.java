package com.project.modules.automation.app.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

/**
 * 감사 로그 서비스
 * 
 * 성능 예산: 로그당 < 0.5ms 
 * 보안 수준: 민감정보 마스킹, 행정안전부 로그 보관 가이드 준수
 * 
 * 위험요소:
 * - 로그 파일 크기 급증 (로테이션 정책 필요)
 * - 민감정보 노출 (마스킹 필수)
 * - 성능 영향 (비동기 로깅 권장)
 * 
 * 가정:
 * - SLF4J + Logback 구성
 * - 로그 레벨 INFO 이상만 파일 저장
 */
@Service
public class AuditLogService {
    
    private static final Logger log = LoggerFactory.getLogger(AuditLogService.class);
    private static final Logger auditLog = LoggerFactory.getLogger("AUDIT");
    private static final Logger securityLog = LoggerFactory.getLogger("SECURITY");

    // --- Backward-compat generic logger used by orchestrator integration ---
    public void logEvent(String event, java.util.Map<String, Object> data) {
        try {
            String safe = sanitizeDetails(String.valueOf(data));
            auditLog.info("EVENT - type={}, payload={}", event, safe);
        } catch (Exception e) {
            log.error("Audit logEvent failed", e);
        }
    }

    /**
     * 북마크 작업 로그 (OWASP 로깅 가이드 준수)
     */
    public void logBookmarkAction(String action, String userId, Long postId, boolean success, String details) {
        String correlationId = generateCorrelationId();
        
        try {
            MDC.put("correlationId", correlationId);
            MDC.put("userId", maskUserId(userId));
            MDC.put("action", action);
            
            if (success) {
                auditLog.info("BOOKMARK_ACTION_SUCCESS - action={}, userId={}, postId={}, details={}", 
                    action, maskUserId(userId), postId, sanitizeDetails(details));
            } else {
                auditLog.warn("BOOKMARK_ACTION_FAILURE - action={}, userId={}, postId={}, details={}", 
                    action, maskUserId(userId), postId, sanitizeDetails(details));
            }
            
        } catch (Exception e) {
            // 로깅 실패는 비즈니스 로직에 영향 주지 않음 (SEI CERT ERR00-J)
            log.error("Audit logging failed", e);
        } finally {
            MDC.clear();
        }
    }
    
    /**
     * 보안 이벤트 로그 
     */
    public void logSecurityEvent(String event, String userId, String sourceIp, String details) {
        String correlationId = generateCorrelationId();
        
        try {
            MDC.put("correlationId", correlationId);
            MDC.put("sourceIp", sourceIp);
            
            securityLog.warn("SECURITY_EVENT - event={}, userId={}, sourceIp={}, timestamp={}, details={}", 
                event, maskUserId(userId), sourceIp, Instant.now(), sanitizeDetails(details));
                
        } catch (Exception e) {
            log.error("Security logging failed", e);
        } finally {
            MDC.clear();
        }
    }
    
    /**
     * 성능 메트릭 로그
     */
    public void logPerformanceMetric(String operation, String userId, long executionTimeMs, boolean success) {
        try {
            if (executionTimeMs > 1000) { // 1초 초과시만 로깅
                log.warn("SLOW_OPERATION - operation={}, userId={}, executionTime={}ms, success={}", 
                    operation, maskUserId(userId), executionTimeMs, success);
            } else {
                log.debug("OPERATION_METRIC - operation={}, userId={}, executionTime={}ms, success={}", 
                    operation, maskUserId(userId), executionTimeMs, success);
            }
        } catch (Exception e) {
            // 성능 로깅 실패는 무시
        }
    }
    
    /**
     * 데이터 접근 로그 (개인정보보호법 준수)
     */
    public void logDataAccess(String dataType, String userId, String operation, int recordCount) {
        try {
            auditLog.info("DATA_ACCESS - dataType={}, userId={}, operation={}, recordCount={}, timestamp={}", 
                dataType, maskUserId(userId), operation, recordCount, Instant.now());
        } catch (Exception e) {
            log.error("Data access logging failed", e);
        }
    }
    
    // === Private Methods ===
    
    private String generateCorrelationId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
    
    /**
     * 사용자 ID 마스킹 (개인정보보호)
     */
    private String maskUserId(String userId) {
        if (userId == null || userId.length() <= 2) {
            return "***";
        }
        
        if (userId.length() <= 4) {
            return userId.charAt(0) + "***";
        }
        
        return userId.substring(0, 2) + "***" + userId.substring(userId.length() - 1);
    }
    
    /**
     * 로그 내용 정제 (XSS, 로그 인젝션 방지)
     */
    private String sanitizeDetails(String details) {
        if (details == null) {
            return "";
        }
        
        // 로그 인젝션 방지: 개행문자 제거/치환
        String sanitized = details.replaceAll("[\r\n]", "_")
                                 .replaceAll("\t", " ");
        
        // 길이 제한 (로그 파일 크기 제어)
        if (sanitized.length() > 500) {
            sanitized = sanitized.substring(0, 500) + "...[TRUNCATED]";
        }
        
        return sanitized;
    }
}
