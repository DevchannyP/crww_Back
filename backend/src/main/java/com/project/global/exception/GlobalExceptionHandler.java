package com.project.global.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*; 
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {
  
  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
  
  @ExceptionHandler(ApiException.class)
  public ResponseEntity<?> handleApi(ApiException ex) {
    logRequestDetails("ApiException", ex);
    
    HttpStatus st = HttpStatus.BAD_REQUEST;
    if (ex.getCode() == ErrorCode.TIMEOUT) st = HttpStatus.GATEWAY_TIMEOUT;
    return ResponseEntity.status(st).body(Map.of("message", ex.getMessage(), "code", ex.getCode().name(), "details", ex.getDetails()));
  }
  
  @ExceptionHandler(Exception.class)
  public ResponseEntity<?> handleOther(Exception ex) {
    logRequestDetails("일반 Exception", ex);
    
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", ex.getMessage(), "code", ErrorCode.INTERNAL_ERROR.name()));
  }
  
  private void logRequestDetails(String exceptionType, Exception ex) {
    log.error("=== 글로벌 예외 핸들러 - {} ===", exceptionType);
    log.error("예외 타입: {}", ex.getClass().getSimpleName());
    log.error("예외 메시지: {}", ex.getMessage());
    
    try {
      ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
      if (attrs != null) {
        HttpServletRequest request = attrs.getRequest();
        log.error("요청 URI: {}", request.getRequestURI());
        log.error("요청 메소드: {}", request.getMethod());
        log.error("Content-Type: {}", request.getContentType());
        log.error("User-Agent: {}", request.getHeader("User-Agent"));
      }
    } catch (Exception reqEx) {
      log.error("요청 정보 로그 실패: {}", reqEx.getMessage());
    }
    
    log.error("예외 스택 트레이스:", ex);
    log.error("=== 글로벌 예외 핸들러 끝 ===");
  }
}