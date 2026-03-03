package com.project.global.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class RequestLoggingConfig implements WebMvcConfigurer {
    
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new RequestLoggingInterceptor())
                .addPathPatterns("/automation/workflow/**");
    }
    
    public static class RequestLoggingInterceptor implements HandlerInterceptor {
        
        private static final Logger log = LoggerFactory.getLogger(RequestLoggingInterceptor.class);
        
        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
            log.info("=== HTTP 요청 인터셉터 ===");
            log.info("요청 URI: {}", request.getRequestURI());
            log.info("요청 메소드: {}", request.getMethod());
            log.info("Content-Type: {}", request.getContentType());
            log.info("Accept: {}", request.getHeader("Accept"));
            log.info("User-Agent: {}", request.getHeader("User-Agent"));
            log.info("Query String: {}", request.getQueryString());
            log.info("Remote Address: {}", request.getRemoteAddr());
            log.info("Handler: {}", handler);
            log.info("=== HTTP 요청 인터셉터 끝 ===");
            return true;
        }
        
        @Override
        public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
            log.info("=== HTTP 응답 인터셉터 ===");
            log.info("요청 URI: {}", request.getRequestURI());
            log.info("응답 상태: {}", response.getStatus());
            log.info("Content-Type: {}", response.getContentType());
            if (ex != null) {
                log.error("요청 처리 중 예외 발생: {}", ex.getMessage(), ex);
            }
            log.info("=== HTTP 응답 인터셉터 끝 ===");
        }
    }
}