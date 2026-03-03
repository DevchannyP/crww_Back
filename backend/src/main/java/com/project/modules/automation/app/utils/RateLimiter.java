package com.project.modules.automation.app.utils;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * API 호출 속도 제한기 - Token Bucket Algorithm 구현
 */
@Component
public class RateLimiter {
    
    private final ConcurrentHashMap<String, TokenBucket> buckets = new ConcurrentHashMap<>();
    
    /**
     * API 호출 허용 여부 확인
     * @param key 제한 대상 키 (예: "reddit-api", "user-123")
     * @param maxTokens 최대 토큰 수
     * @param refillRate 초당 토큰 충전률
     * @return 호출 허용 여부
     */
    public boolean tryAcquire(String key, int maxTokens, double refillRate) {
        TokenBucket bucket = buckets.computeIfAbsent(key, k -> new TokenBucket(maxTokens, refillRate));
        return bucket.tryConsume();
    }
    
    /**
     * Reddit API 전용 Rate Limiter (60 requests per minute)
     */
    public boolean tryAcquireRedditApi() {
        return tryAcquire("reddit-api", 60, 1.0); // 초당 1개씩 충전, 최대 60개
    }
    
    /**
     * 일반 API 전용 Rate Limiter (100 requests per minute)
     */
    public boolean tryAcquireGeneralApi(String userId) {
        return tryAcquire("user-" + userId, 100, 1.67); // 초당 1.67개씩 충전
    }
    
    /**
     * 파일 처리 전용 Rate Limiter (20 concurrent operations)
     */
    public boolean tryAcquireFileOperation() {
        return tryAcquire("file-ops", 20, 2.0); // 초당 2개씩 충전 (빠른 복구)
    }
    
    /**
     * 북마크 전용 Rate Limiter (사용자별 분리)
     */
    public boolean tryAcquireBookmarkOperation(String userId) {
        return tryAcquire("bookmark-" + userId, 50, 5.0); // 초당 5개씩 충전, 더 관대한 제한
    }
    
    /**
     * Rate Limiter 상태 정리 (메모리 누수 방지)
     */
    public void cleanup() {
        long now = Instant.now().getEpochSecond();
        buckets.entrySet().removeIf(entry -> {
            TokenBucket bucket = entry.getValue();
            // 10분 이상 사용되지 않은 버킷 제거
            return (now - bucket.lastAccessTime.get()) > 600;
        });
    }
    
    /**
     * Token Bucket 내부 클래스
     */
    private static class TokenBucket {
        private final int maxTokens;
        private final double refillRate;
        private final AtomicInteger tokens;
        private final AtomicLong lastRefillTime;
        private final AtomicLong lastAccessTime;
        
        public TokenBucket(int maxTokens, double refillRate) {
            this.maxTokens = maxTokens;
            this.refillRate = refillRate;
            this.tokens = new AtomicInteger(maxTokens);
            this.lastRefillTime = new AtomicLong(Instant.now().getEpochSecond());
            this.lastAccessTime = new AtomicLong(Instant.now().getEpochSecond());
        }
        
        public boolean tryConsume() {
            refill();
            lastAccessTime.set(Instant.now().getEpochSecond());
            
            int currentTokens = tokens.get();
            while (currentTokens > 0) {
                if (tokens.compareAndSet(currentTokens, currentTokens - 1)) {
                    return true;
                }
                currentTokens = tokens.get();
            }
            return false;
        }
        
        private void refill() {
            long now = Instant.now().getEpochSecond();
            long lastRefill = lastRefillTime.get();
            
            if (now > lastRefill) {
                long timePassed = now - lastRefill;
                int tokensToAdd = (int) (timePassed * refillRate);
                
                if (tokensToAdd > 0) {
                    int currentTokens = tokens.get();
                    int newTokens = Math.min(maxTokens, currentTokens + tokensToAdd);
                    
                    if (tokens.compareAndSet(currentTokens, newTokens)) {
                        lastRefillTime.set(now);
                    }
                }
            }
        }
    }
}