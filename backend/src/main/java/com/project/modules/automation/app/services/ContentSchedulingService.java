package com.project.modules.automation.app.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 🕐 지능형 콘텐츠 스케줄링 서비스
 * 
 * 기능:
 * - AI 기반 최적 업로드 시간 예측
 * - 타겟 오디언스 활동 패턴 분석
 * - 요일/시간대별 성과 데이터 활용
 * - 경쟁 콘텐츠 회피 스케줄링
 * - 다중 플랫폼 최적화 지원
 */
@Service
public class ContentSchedulingService {
    
    private static final Logger log = LoggerFactory.getLogger(ContentSchedulingService.class);
    
    private final RestTemplate restTemplate;
    private final AutomationConfigService configService;
    
    // 플랫폼별 최적 시간대 (기본값)
    private static final Map<String, List<LocalTime>> PLATFORM_OPTIMAL_TIMES = Map.of(
        "YOUTUBE", Arrays.asList(
            LocalTime.of(19, 0), LocalTime.of(20, 0), LocalTime.of(21, 0), // 저녁 시간대
            LocalTime.of(12, 0), LocalTime.of(13, 0), LocalTime.of(14, 0)  // 점심 시간대
        ),
        "TIKTOK", Arrays.asList(
            LocalTime.of(6, 0), LocalTime.of(10, 0), LocalTime.of(19, 0), LocalTime.of(21, 0)
        ),
        "INSTAGRAM", Arrays.asList(
            LocalTime.of(11, 0), LocalTime.of(14, 0), LocalTime.of(17, 0), LocalTime.of(20, 0)
        ),
        "REDDIT", Arrays.asList(
            LocalTime.of(7, 0), LocalTime.of(9, 0), LocalTime.of(12, 0), LocalTime.of(18, 0), LocalTime.of(20, 0)
        )
    );
    
    // 요일별 가중치 (1.0 = 평균, 1.2 = 20% 더 좋음)
    private static final Map<DayOfWeek, Double> WEEKDAY_WEIGHTS = Map.of(
        DayOfWeek.MONDAY, 0.9,
        DayOfWeek.TUESDAY, 1.1,
        DayOfWeek.WEDNESDAY, 1.2,
        DayOfWeek.THURSDAY, 1.1,
        DayOfWeek.FRIDAY, 1.0,
        DayOfWeek.SATURDAY, 1.3,
        DayOfWeek.SUNDAY, 1.4
    );
    
    // 콘텐츠 카테고리별 최적 시간대
    private static final Map<String, List<LocalTime>> CATEGORY_OPTIMAL_TIMES = Map.of(
        "ENTERTAINMENT", Arrays.asList(LocalTime.of(19, 0), LocalTime.of(20, 0), LocalTime.of(21, 0)),
        "EDUCATIONAL", Arrays.asList(LocalTime.of(10, 0), LocalTime.of(14, 0), LocalTime.of(16, 0)),
        "NEWS", Arrays.asList(LocalTime.of(7, 0), LocalTime.of(12, 0), LocalTime.of(18, 0)),
        "GAMING", Arrays.asList(LocalTime.of(15, 0), LocalTime.of(19, 0), LocalTime.of(21, 0)),
        "LIFESTYLE", Arrays.asList(LocalTime.of(11, 0), LocalTime.of(14, 0), LocalTime.of(17, 0))
    );
    
    @Autowired
    public ContentSchedulingService(RestTemplate restTemplate, AutomationConfigService configService) {
        this.restTemplate = restTemplate;
        this.configService = configService;
    }
    
    /**
     * AI 기반 최적 업로드 시간 예측
     */
    public Map<String, Object> predictOptimalSchedule(Map<String, Object> contentData) {
        
        long startTime = System.currentTimeMillis();
        
        try {
            // 콘텐츠 메타데이터 분석
            String category = String.valueOf(contentData.getOrDefault("category", "ENTERTAINMENT"));
            String platform = String.valueOf(contentData.getOrDefault("targetPlatform", "YOUTUBE"));
            Map<String, Object> sentimentData = (Map<String, Object>) contentData.get("sentimentInsights");
            Map<String, Object> viralData = (Map<String, Object>) contentData.get("viralPrediction");
            
            // 1단계: 기본 최적 시간대 계산
            List<LocalDateTime> baseOptimalTimes = calculateBaseOptimalTimes(category, platform);
            
            // 2단계: AI 기반 콘텐츠 특성 분석
            Map<String, Object> contentAnalysis = analyzeContentCharacteristics(contentData, sentimentData, viralData);
            
            // 3단계: 경쟁 콘텐츠 및 시장 상황 분석
            Map<String, Object> marketAnalysis = analyzeMarketConditions(category, platform);
            
            // 4단계: 최종 최적화된 스케줄 생성
            List<Map<String, Object>> optimizedSchedule = generateOptimizedSchedule(
                baseOptimalTimes, contentAnalysis, marketAnalysis, platform
            );
            
            // 5단계: 리스크 분석 및 대안 제시
            Map<String, Object> riskAnalysis = performScheduleRiskAnalysis(optimizedSchedule, contentAnalysis);
            
            long processingTime = System.currentTimeMillis() - startTime;
            
            
            return Map.of(
                "success", true,
                "optimizedSchedule", optimizedSchedule,
                "contentAnalysis", contentAnalysis,
                "marketAnalysis", marketAnalysis,
                "riskAnalysis", riskAnalysis,
                "recommendations", generateSchedulingRecommendations(optimizedSchedule, contentAnalysis),
                "processingStats", Map.of(
                    "processingTimeMs", processingTime,
                    "platform", platform,
                    "category", category,
                    "analysisMethod", "AI_MultiFactorial"
                )
            );
            
        } catch (Exception e) {
            log.error("❌ 스케줄링 분석 실패 - 콘텐츠: {}", contentData.get("title"), e);
            return Map.of(
                "success", false,
                "message", "스케줄링 분석 중 오류 발생: " + e.getMessage(),
                "optimizedSchedule", generateFallbackSchedule()
            );
        }
    }
    
    /**
     * 기본 최적 시간대 계산
     */
    private List<LocalDateTime> calculateBaseOptimalTimes(String category, String platform) {
        LocalDateTime now = LocalDateTime.now();
        List<LocalDateTime> optimalTimes = new ArrayList<>();
        
        // 플랫폼별 최적 시간대 가져오기
        List<LocalTime> platformTimes = PLATFORM_OPTIMAL_TIMES.getOrDefault(platform, 
            PLATFORM_OPTIMAL_TIMES.get("YOUTUBE"));
        
        // 카테고리별 최적 시간대와 결합
        List<LocalTime> categoryTimes = CATEGORY_OPTIMAL_TIMES.getOrDefault(category,
            CATEGORY_OPTIMAL_TIMES.get("ENTERTAINMENT"));
        
        // 다음 7일간의 최적 시간대 생성
        for (int day = 1; day <= 7; day++) {
            LocalDate targetDate = now.toLocalDate().plusDays(day);
            DayOfWeek dayOfWeek = targetDate.getDayOfWeek();
            double weekdayWeight = WEEKDAY_WEIGHTS.get(dayOfWeek);
            
            // 플랫폼 시간대와 카테고리 시간대의 교집합 계산
            Set<LocalTime> combinedTimes = new HashSet<>(platformTimes);
            combinedTimes.retainAll(categoryTimes);
            
            // 교집합이 없으면 플랫폼 시간대 사용
            if (combinedTimes.isEmpty()) {
                combinedTimes = new HashSet<>(platformTimes);
            }
            
            for (LocalTime time : combinedTimes) {
                LocalDateTime candidate = targetDate.atTime(time);
                if (candidate.isAfter(now.plusHours(2))) { // 최소 2시간 후
                    optimalTimes.add(candidate);
                }
            }
        }
        
        // 요일 가중치로 정렬
        return optimalTimes.stream()
            .sorted((a, b) -> {
                double weightA = WEEKDAY_WEIGHTS.get(a.getDayOfWeek());
                double weightB = WEEKDAY_WEIGHTS.get(b.getDayOfWeek());
                return Double.compare(weightB, weightA);
            })
            .limit(10) // 상위 10개
            .collect(Collectors.toList());
    }
    
    /**
     * AI 기반 콘텐츠 특성 분석
     */
    private Map<String, Object> analyzeContentCharacteristics(
            Map<String, Object> contentData,
            Map<String, Object> sentimentData,
            Map<String, Object> viralData) {
        
        Map<String, Object> analysis = new HashMap<>();
        
        // 바이럴 가능성에 따른 스케줄링 전략
        String viralPotential = "LOW";
        double viralScore = 0.0;
        if (viralData != null) {
            viralPotential = String.valueOf(viralData.getOrDefault("viralPotential", "LOW"));
            viralScore = ((Number) viralData.getOrDefault("viralScore", 0.0)).doubleValue();
        }
        
        analysis.put("viralPotential", viralPotential);
        analysis.put("viralScore", viralScore);
        
        // 감정 분석에 따른 최적 타이밍
        String contentMood = "neutral";
        if (sentimentData != null) {
            contentMood = String.valueOf(sentimentData.getOrDefault("overallMood", "neutral"));
        }
        
        analysis.put("contentMood", contentMood);
        analysis.put("urgencyLevel", determineUrgencyLevel(viralPotential, contentMood));
        analysis.put("audienceType", determineAudienceType(contentData, sentimentData));
        analysis.put("optimalStrategy", determineSchedulingStrategy(viralPotential, contentMood));
        
        return analysis;
    }
    
    /**
     * 시장 상황 분석 (시뮬레이션)
     */
    private Map<String, Object> analyzeMarketConditions(String category, String platform) {
        Map<String, Object> analysis = new HashMap<>();
        
        // 현재 시간 기준 시장 상황 시뮬레이션
        LocalDateTime now = LocalDateTime.now();
        int hour = now.getHour();
        DayOfWeek dayOfWeek = now.getDayOfWeek();
        
        // 경쟁 밀도 계산 (시뮬레이션)
        double competitionDensity = calculateCompetitionDensity(hour, dayOfWeek, category);
        
        // 플랫폼 트래픽 패턴
        double platformTraffic = calculatePlatformTraffic(hour, dayOfWeek, platform);
        
        // 시장 포화도
        double marketSaturation = calculateMarketSaturation(category, platform);
        
        analysis.put("competitionDensity", Math.round(competitionDensity * 100.0) / 100.0);
        analysis.put("platformTraffic", Math.round(platformTraffic * 100.0) / 100.0);
        analysis.put("marketSaturation", Math.round(marketSaturation * 100.0) / 100.0);
        analysis.put("marketRecommendation", generateMarketRecommendation(competitionDensity, marketSaturation));
        
        return analysis;
    }
    
    /**
     * 최종 최적화된 스케줄 생성
     */
    private List<Map<String, Object>> generateOptimizedSchedule(
            List<LocalDateTime> baseTimes,
            Map<String, Object> contentAnalysis,
            Map<String, Object> marketAnalysis,
            String platform) {
        
        String urgencyLevel = (String) contentAnalysis.get("urgencyLevel");
        String viralPotential = (String) contentAnalysis.get("viralPotential");
        double competitionDensity = (Double) marketAnalysis.get("competitionDensity");
        
        return baseTimes.stream()
            .limit(5) // 상위 5개 시간대
            .map(dateTime -> {
                Map<String, Object> slot = new HashMap<>();
                slot.put("scheduledTime", dateTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
                slot.put("displayTime", dateTime.format(DateTimeFormatter.ofPattern("yyyy년 MM월 dd일 HH:mm")));
                slot.put("dayOfWeek", dateTime.getDayOfWeek().toString());
                slot.put("weekdayWeight", WEEKDAY_WEIGHTS.get(dateTime.getDayOfWeek()));
                
                // 시간대별 예상 성과 계산
                double expectedPerformance = calculateExpectedPerformance(
                    dateTime, contentAnalysis, marketAnalysis
                );
                slot.put("expectedPerformance", Math.round(expectedPerformance * 100.0) / 100.0);
                
                // 리스크 레벨 계산
                String riskLevel = calculateTimeSlotRisk(dateTime, competitionDensity, viralPotential);
                slot.put("riskLevel", riskLevel);
                
                // 추천 이유
                slot.put("recommendationReason", generateTimeSlotReason(dateTime, contentAnalysis, marketAnalysis));
                
                return slot;
            })
            .sorted((a, b) -> Double.compare(
                (Double) b.get("expectedPerformance"), 
                (Double) a.get("expectedPerformance")
            ))
            .collect(Collectors.toList());
    }
    
    /**
     * 스케줄 리스크 분석
     */
    private Map<String, Object> performScheduleRiskAnalysis(
            List<Map<String, Object>> schedule,
            Map<String, Object> contentAnalysis) {
        
        Map<String, Object> risks = new HashMap<>();
        
        // 전체 리스크 레벨 계산
        Map<String, Long> riskDistribution = schedule.stream()
            .collect(Collectors.groupingBy(
                slot -> (String) slot.get("riskLevel"),
                Collectors.counting()
            ));
        
        risks.put("riskDistribution", riskDistribution);
        
        // 주요 리스크 요소
        List<String> riskFactors = new ArrayList<>();
        if (riskDistribution.getOrDefault("HIGH", 0L) > 2) {
            riskFactors.add("높은 경쟁 밀도 시간대 다수");
        }
        if ("HIGH".equals(contentAnalysis.get("viralPotential"))) {
            riskFactors.add("높은 바이럴 가능성으로 타이밍 민감");
        }
        
        risks.put("riskFactors", riskFactors);
        risks.put("overallRiskLevel", determineOverallRisk(riskDistribution));
        risks.put("mitigation", generateRiskMitigation(riskDistribution, contentAnalysis));
        
        return risks;
    }
    
    // === 헬퍼 메서드들 ===
    
    private String determineUrgencyLevel(String viralPotential, String contentMood) {
        if ("HIGH".equals(viralPotential)) return "URGENT";
        if ("enthusiastic".equals(contentMood) || "positive".equals(contentMood)) return "HIGH";
        return "NORMAL";
    }
    
    private String determineAudienceType(Map<String, Object> contentData, Map<String, Object> sentimentData) {
        String category = String.valueOf(contentData.getOrDefault("category", "ENTERTAINMENT"));
        switch (category.toUpperCase()) {
            case "GAMING": return "YOUNG_ADULTS";
            case "EDUCATIONAL": return "STUDENTS_PROFESSIONALS";
            case "NEWS": return "GENERAL_ADULTS";
            case "ENTERTAINMENT": return "BROAD_AUDIENCE";
            default: return "GENERAL";
        }
    }
    
    private String determineSchedulingStrategy(String viralPotential, String contentMood) {
        if ("HIGH".equals(viralPotential)) return "PRIME_TIME_AGGRESSIVE";
        if ("enthusiastic".equals(contentMood)) return "PEAK_ENGAGEMENT";
        if ("negative".equals(contentMood)) return "OFF_PEAK_CAUTIOUS";
        return "BALANCED_DISTRIBUTION";
    }
    
    private double calculateCompetitionDensity(int hour, DayOfWeek dayOfWeek, String category) {
        // 시뮬레이션: 실제로는 데이터베이스나 외부 API에서 가져와야 함
        double baseCompetition = 0.5;
        
        // 저녁 시간대(19-22시)는 경쟁이 높음
        if (hour >= 19 && hour <= 22) baseCompetition += 0.3;
        
        // 주말은 경쟁이 높음
        if (dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY) {
            baseCompetition += 0.2;
        }
        
        // 엔터테인먼트 카테고리는 경쟁이 높음
        if ("ENTERTAINMENT".equals(category)) baseCompetition += 0.1;
        
        return Math.min(1.0, baseCompetition);
    }
    
    private double calculatePlatformTraffic(int hour, DayOfWeek dayOfWeek, String platform) {
        double baseTraffic = 0.5;
        
        // YouTube는 저녁 시간대에 트래픽 집중
        if ("YOUTUBE".equals(platform) && hour >= 19 && hour <= 23) {
            baseTraffic += 0.4;
        }
        
        // 점심 시간대 트래픽
        if (hour >= 12 && hour <= 14) baseTraffic += 0.2;
        
        // 주말 트래픽 증가
        if (dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY) {
            baseTraffic += 0.3;
        }
        
        return Math.min(1.0, baseTraffic);
    }
    
    private double calculateMarketSaturation(String category, String platform) {
        // 시뮬레이션 값
        Map<String, Double> categoryBase = Map.of(
            "ENTERTAINMENT", 0.8,
            "GAMING", 0.9,
            "EDUCATIONAL", 0.6,
            "NEWS", 0.7,
            "LIFESTYLE", 0.7
        );
        
        return categoryBase.getOrDefault(category, 0.7);
    }
    
    private String generateMarketRecommendation(double competition, double saturation) {
        if (competition > 0.7 && saturation > 0.8) {
            return "경쟁이 매우 치열합니다. 차별화된 시간대를 고려하세요";
        } else if (competition > 0.6) {
            return "경쟁이 높은 시장입니다. 프리미엄 시간대 활용을 권장합니다";
        } else {
            return "적당한 경쟁 수준으로 일반적인 최적 시간대 활용 가능합니다";
        }
    }
    
    private double calculateExpectedPerformance(
            LocalDateTime dateTime,
            Map<String, Object> contentAnalysis,
            Map<String, Object> marketAnalysis) {
        
        double baseScore = WEEKDAY_WEIGHTS.get(dateTime.getDayOfWeek()); // 0.9-1.4
        
        // 바이럴 가능성 보너스
        String viralPotential = (String) contentAnalysis.get("viralPotential");
        if ("HIGH".equals(viralPotential)) baseScore *= 1.3;
        else if ("MEDIUM".equals(viralPotential)) baseScore *= 1.1;
        
        // 시장 조건 조정
        double platformTraffic = (Double) marketAnalysis.get("platformTraffic");
        double competitionDensity = (Double) marketAnalysis.get("competitionDensity");
        
        baseScore *= (platformTraffic * 0.7 + (1.0 - competitionDensity) * 0.3);
        
        return Math.min(1.0, Math.max(0.0, baseScore));
    }
    
    private String calculateTimeSlotRisk(LocalDateTime dateTime, double competition, String viralPotential) {
        double riskScore = competition;
        
        // 바이럴 콘텐츠는 타이밍이 중요하므로 리스크 증가
        if ("HIGH".equals(viralPotential)) riskScore += 0.2;
        
        // 주말 저녁은 경쟁이 치열
        if ((dateTime.getDayOfWeek() == DayOfWeek.SATURDAY || dateTime.getDayOfWeek() == DayOfWeek.SUNDAY)
            && dateTime.getHour() >= 19 && dateTime.getHour() <= 21) {
            riskScore += 0.1;
        }
        
        if (riskScore > 0.7) return "HIGH";
        if (riskScore > 0.4) return "MEDIUM";
        return "LOW";
    }
    
    private String generateTimeSlotReason(
            LocalDateTime dateTime,
            Map<String, Object> contentAnalysis,
            Map<String, Object> marketAnalysis) {
        
        List<String> reasons = new ArrayList<>();
        
        DayOfWeek day = dateTime.getDayOfWeek();
        if (WEEKDAY_WEIGHTS.get(day) > 1.2) {
            reasons.add("높은 참여도 요일");
        }
        
        int hour = dateTime.getHour();
        if (hour >= 19 && hour <= 21) {
            reasons.add("프라임 시간대");
        } else if (hour >= 12 && hour <= 14) {
            reasons.add("점심시간 트래픽");
        }
        
        String viralPotential = (String) contentAnalysis.get("viralPotential");
        if ("HIGH".equals(viralPotential)) {
            reasons.add("바이럴 최적화");
        }
        
        return reasons.isEmpty() ? "기본 최적 시간대" : String.join(", ", reasons);
    }
    
    private String determineOverallRisk(Map<String, Long> riskDistribution) {
        long highRisk = riskDistribution.getOrDefault("HIGH", 0L);
        long totalSlots = riskDistribution.values().stream().mapToLong(Long::longValue).sum();
        
        if (highRisk > totalSlots / 2) return "HIGH";
        if (highRisk > 0) return "MEDIUM";
        return "LOW";
    }
    
    private List<String> generateRiskMitigation(Map<String, Long> riskDistribution, Map<String, Object> contentAnalysis) {
        List<String> mitigation = new ArrayList<>();
        
        if (riskDistribution.getOrDefault("HIGH", 0L) > 2) {
            mitigation.add("저경쟁 시간대 추가 고려");
            mitigation.add("사전 홍보로 초기 동력 확보");
        }
        
        if ("HIGH".equals(contentAnalysis.get("viralPotential"))) {
            mitigation.add("소셜 미디어 동시 홍보 준비");
            mitigation.add("커뮤니티 사전 예고");
        }
        
        if (mitigation.isEmpty()) {
            mitigation.add("현재 스케줄은 안정적입니다");
        }
        
        return mitigation;
    }
    
    private List<String> generateSchedulingRecommendations(
            List<Map<String, Object>> schedule,
            Map<String, Object> contentAnalysis) {
        
        List<String> recommendations = new ArrayList<>();
        
        if (schedule.isEmpty()) {
            recommendations.add("적절한 스케줄을 찾지 못했습니다. 다른 날짜를 고려해보세요");
            return recommendations;
        }
        
        Map<String, Object> topSlot = schedule.get(0);
        double topPerformance = (Double) topSlot.get("expectedPerformance");
        
        if (topPerformance > 0.8) {
            recommendations.add("📈 최적 시간대를 찾았습니다. 1순위 시간을 강력 추천합니다");
        } else if (topPerformance > 0.6) {
            recommendations.add("📊 좋은 시간대입니다. 상위 2-3개 옵션을 고려해보세요");
        } else {
            recommendations.add("⚠️ 현재 시점에서는 최적 시간대가 제한적입니다");
        }
        
        String viralPotential = (String) contentAnalysis.get("viralPotential");
        if ("HIGH".equals(viralPotential)) {
            recommendations.add("🚀 바이럴 가능성이 높으므로 최적 시간 준수가 중요합니다");
        }
        
        // 요일 분석
        Map<String, Long> dayDistribution = schedule.stream()
            .collect(Collectors.groupingBy(
                slot -> (String) slot.get("dayOfWeek"),
                Collectors.counting()
            ));
        
        if (dayDistribution.getOrDefault("SATURDAY", 0L) > 0 || dayDistribution.getOrDefault("SUNDAY", 0L) > 0) {
            recommendations.add("🏖️ 주말 시간대가 포함되어 있어 높은 참여도가 예상됩니다");
        }
        
        return recommendations;
    }
    
    private List<Map<String, Object>> generateFallbackSchedule() {
        LocalDateTime now = LocalDateTime.now();
        List<Map<String, Object>> fallback = new ArrayList<>();
        
        // 기본적인 3개 시간대 제공
        LocalDateTime[] times = {
            now.plusDays(1).withHour(20).withMinute(0).withSecond(0),
            now.plusDays(2).withHour(14).withMinute(0).withSecond(0),
            now.plusDays(3).withHour(19).withMinute(0).withSecond(0)
        };
        
        for (int i = 0; i < times.length; i++) {
            Map<String, Object> slot = new HashMap<>();
            slot.put("scheduledTime", times[i].format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
            slot.put("displayTime", times[i].format(DateTimeFormatter.ofPattern("yyyy년 MM월 dd일 HH:mm")));
            slot.put("expectedPerformance", 0.6 - i * 0.1);
            slot.put("riskLevel", "MEDIUM");
            slot.put("recommendationReason", "기본 권장 시간대");
            fallback.add(slot);
        }
        
        return fallback;
    }
}