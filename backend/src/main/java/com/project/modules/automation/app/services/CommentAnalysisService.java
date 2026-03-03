package com.project.modules.automation.app.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class CommentAnalysisService {
    private final ObjectMapper objectMapper = new ObjectMapper();

    // 댓글 요약 생성 (상위 15개 댓글 기반)
    public Map<String, Object> analyzeComments(List<Map<String, Object>> comments) {
        Map<String, Object> analysis = new HashMap<>();
        
        if (comments == null || comments.isEmpty()) {
            analysis.put("summary", "댓글이 없습니다.");
            analysis.put("topComments", new ArrayList<>());
            analysis.put("sentimentAnalysis", Map.of("positive", 0, "neutral", 0, "negative", 0));
            analysis.put("keywords", new ArrayList<>());
            analysis.put("timecodes", new ArrayList<>());
            return analysis;
        }

        // 1. 상위 15개 댓글 추출 (점수 순)
        List<Map<String, Object>> topComments = comments.stream()
                .sorted((a, b) -> {
                    int scoreA = ((Number) a.getOrDefault("score", 0)).intValue();
                    int scoreB = ((Number) b.getOrDefault("score", 0)).intValue();
                    return Integer.compare(scoreB, scoreA);
                })
                .limit(15)
                .collect(Collectors.toList());

        // 2. 댓글 요약 생성 (주요 키워드 기반)
        String commentSummary = generateCommentSummary(topComments);
        
        // 3. 감정 분석
        Map<String, Integer> sentimentAnalysis = analyzeSentiment(topComments);
        
        // 4. 키워드 추출
        List<Map<String, Object>> keywords = extractKeywords(topComments);
        
        // 5. 타임코드 기반 반응 정리
        List<Map<String, Object>> timecodes = extractTimecodes(topComments);

        analysis.put("summary", commentSummary);
        analysis.put("topComments", enhanceCommentsWithRating(topComments));
        analysis.put("sentimentAnalysis", sentimentAnalysis);
        analysis.put("keywords", keywords);
        analysis.put("timecodes", timecodes);
        
        return analysis;
    }

    // 댓글 요약 생성
    private String generateCommentSummary(List<Map<String, Object>> comments) {
        if (comments.isEmpty()) {
            return "댓글이 없습니다.";
        }

        List<String> themes = new ArrayList<>();
        Map<String, Integer> keywordCount = new HashMap<>();
        
        // 키워드 빈도 분석
        for (Map<String, Object> comment : comments) {
            String body = (String) comment.getOrDefault("body", "");
            if (body.isEmpty()) continue;
            
            // 자주 언급되는 키워드들 추출
            extractThemeKeywords(body, keywordCount);
        }
        
        // 상위 3개 주제 선정
        List<Map.Entry<String, Integer>> topKeywords = keywordCount.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(3)
                .collect(Collectors.toList());
        
        if (topKeywords.isEmpty()) {
            return "시청자들의 다양한 반응이 있었습니다.";
        }
        
        StringBuilder summary = new StringBuilder();
        summary.append("영상에서 사람들이 가장 많이 언급한 주제:\n\n");
        
        for (int i = 0; i < topKeywords.size(); i++) {
            String keyword = topKeywords.get(i).getKey();
            int count = topKeywords.get(i).getValue();
            
            // 해당 키워드가 포함된 대표 댓글 찾기
            String representativeComment = findRepresentativeComment(comments, keyword);
            
            summary.append(String.format("%d. %s (언급 %d회)\n", i + 1, keyword, count));
            if (representativeComment != null) {
                summary.append("   \"").append(representativeComment).append("\"\n\n");
            }
        }
        
        return summary.toString().trim();
    }
    
    // 테마별 키워드 추출
    private void extractThemeKeywords(String text, Map<String, Integer> keywordCount) {
        text = text.toLowerCase();
        
        // 감정 표현
        if (text.contains("웃") || text.contains("ㅋㅋ") || text.contains("ㅎㅎ") || text.contains("funny") || text.contains("hilarious")) {
            keywordCount.put("웃긴/재미있다는 반응", keywordCount.getOrDefault("웃긴/재미있다는 반응", 0) + 1);
        }
        if (text.contains("공감") || text.contains("맞다") || text.contains("그러네") || text.contains("relate") || text.contains("same")) {
            keywordCount.put("공감하는 반응", keywordCount.getOrDefault("공감하는 반응", 0) + 1);
        }
        if (text.contains("편집") || text.contains("영상") || text.contains("화질") || text.contains("editing") || text.contains("quality")) {
            keywordCount.put("편집/영상 품질 칭찬", keywordCount.getOrDefault("편집/영상 품질 칭찬", 0) + 1);
        }
        if (text.contains("몰입") || text.contains("집중") || text.contains("흥미") || text.contains("engaging") || text.contains("captivating")) {
            keywordCount.put("몰입감/흥미로움", keywordCount.getOrDefault("몰입감/흥미로움", 0) + 1);
        }
        if (text.contains("현실") || text.contains("실제") || text.contains("진짜") || text.contains("realistic") || text.contains("real")) {
            keywordCount.put("현실감/진정성", keywordCount.getOrDefault("현실감/진정성", 0) + 1);
        }
        if (text.contains("감동") || text.contains("울") || text.contains("눈물") || text.contains("touching") || text.contains("emotional")) {
            keywordCount.put("감동적인 반응", keywordCount.getOrDefault("감동적인 반응", 0) + 1);
        }
        if (text.contains("빠르다") || text.contains("느리다") || text.contains("속도") || text.contains("fast") || text.contains("slow")) {
            keywordCount.put("속도/템포 관련", keywordCount.getOrDefault("속도/템포 관련", 0) + 1);
        }
        if (text.contains("음악") || text.contains("bgm") || text.contains("사운드") || text.contains("music") || text.contains("sound")) {
            keywordCount.put("음악/사운드", keywordCount.getOrDefault("음악/사운드", 0) + 1);
        }
    }
    
    // 대표 댓글 찾기
    private String findRepresentativeComment(List<Map<String, Object>> comments, String keyword) {
        for (Map<String, Object> comment : comments) {
            String body = (String) comment.getOrDefault("body", "");
            if (body.toLowerCase().contains(keyword.toLowerCase().split("/")[0])) {
                // 댓글이 너무 길면 줄임
                if (body.length() > 80) {
                    return body.substring(0, 77) + "...";
                }
                return body;
            }
        }
        return null;
    }

    // 감정 분석
    private Map<String, Integer> analyzeSentiment(List<Map<String, Object>> comments) {
        int positive = 0, neutral = 0, negative = 0;
        
        for (Map<String, Object> comment : comments) {
            String body = (String) comment.getOrDefault("body", "");
            if (body.isEmpty()) continue;
            
            String sentiment = analyzeSingleCommentSentiment(body);
            switch (sentiment) {
                case "positive":
                    positive++;
                    break;
                case "negative":
                    negative++;
                    break;
                default:
                    neutral++;
                    break;
            }
        }
        
        Map<String, Integer> result = new HashMap<>();
        result.put("positive", positive);
        result.put("neutral", neutral);
        result.put("negative", negative);
        return result;
    }
    
    // 단일 댓글 감정 분석
    private String analyzeSingleCommentSentiment(String text) {
        text = text.toLowerCase();
        
        // 긍정적 단어들
        String[] positiveWords = {
            "좋", "최고", "대박", "짱", "완벽", "훌륭", "멋져", "사랑", "감사", "행복",
            "ㅋㅋ", "ㅎㅎ", "웃", "재미", "흥미", "놀라", "신기", "amazing", "awesome", 
            "great", "love", "perfect", "wonderful", "excellent", "fantastic", "lol", "haha"
        };
        
        // 부정적 단어들
        String[] negativeWords = {
            "싫", "별로", "그냥", "뻔해", "지루", "아쉽", "실망", "짜증", "화", "문제",
            "boring", "bad", "terrible", "awful", "disappointing", "annoying", "hate", "stupid"
        };
        
        int positiveCount = 0, negativeCount = 0;
        
        for (String word : positiveWords) {
            if (text.contains(word)) {
                positiveCount++;
            }
        }
        
        for (String word : negativeWords) {
            if (text.contains(word)) {
                negativeCount++;
            }
        }
        
        if (positiveCount > negativeCount) {
            return "positive";
        } else if (negativeCount > positiveCount) {
            return "negative";
        }
        return "neutral";
    }

    // 키워드 추출 및 해시태그 생성
    private List<Map<String, Object>> extractKeywords(List<Map<String, Object>> comments) {
        Map<String, Integer> keywordFreq = new HashMap<>();
        
        for (Map<String, Object> comment : comments) {
            String body = (String) comment.getOrDefault("body", "");
            if (body.isEmpty()) continue;
            
            // 한국어 키워드 추출
            extractKoreanKeywords(body, keywordFreq);
            // 영어 키워드 추출
            extractEnglishKeywords(body, keywordFreq);
        }
        
        // 빈도 순으로 정렬하고 상위 10개 선택
        return keywordFreq.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(10)
                .map(entry -> {
                    Map<String, Object> keyword = new HashMap<>();
                    keyword.put("text", entry.getKey());
                    keyword.put("count", entry.getValue());
                    keyword.put("hashtag", "#" + entry.getKey().replaceAll("\\s+", ""));
                    return keyword;
                })
                .collect(Collectors.toList());
    }
    
    // 한국어 키워드 추출
    private void extractKoreanKeywords(String text, Map<String, Integer> keywordFreq) {
        String[] commonKeywords = {
            "편집", "영상", "재미", "웃김", "공감", "현실", "몰입", "감동", "완벽",
            "최고", "대박", "짱", "개웃", "ㅋㅋ", "ㅎㅎ", "사랑", "좋아", "멋져"
        };
        
        for (String keyword : commonKeywords) {
            if (text.contains(keyword)) {
                keywordFreq.put(keyword, keywordFreq.getOrDefault(keyword, 0) + 1);
            }
        }
    }
    
    // 영어 키워드 추출
    private void extractEnglishKeywords(String text, Map<String, Integer> keywordFreq) {
        String[] commonKeywords = {
            "funny", "amazing", "awesome", "great", "love", "perfect", "editing",
            "quality", "realistic", "engaging", "emotional", "hilarious", "impressive"
        };
        
        text = text.toLowerCase();
        for (String keyword : commonKeywords) {
            if (text.contains(keyword)) {
                keywordFreq.put(keyword, keywordFreq.getOrDefault(keyword, 0) + 1);
            }
        }
    }

    // 타임코드 기반 반응 추출
    private List<Map<String, Object>> extractTimecodes(List<Map<String, Object>> comments) {
        List<Map<String, Object>> timecodes = new ArrayList<>();
        Pattern timecodePattern = Pattern.compile("(\\d+):(\\d{1,2})|(\\d+)분\\s*(\\d+)?초?");
        
        for (Map<String, Object> comment : comments) {
            String body = (String) comment.getOrDefault("body", "");
            if (body.isEmpty()) continue;
            
            Matcher matcher = timecodePattern.matcher(body);
            while (matcher.find()) {
                Map<String, Object> timecode = new HashMap<>();
                
                if (matcher.group(1) != null && matcher.group(2) != null) {
                    // MM:SS 형태
                    int minutes = Integer.parseInt(matcher.group(1));
                    int seconds = Integer.parseInt(matcher.group(2));
                    timecode.put("timestamp", String.format("%d:%02d", minutes, seconds));
                    timecode.put("totalSeconds", minutes * 60 + seconds);
                } else if (matcher.group(3) != null) {
                    // X분Y초 형태
                    int minutes = Integer.parseInt(matcher.group(3));
                    int seconds = matcher.group(4) != null ? Integer.parseInt(matcher.group(4)) : 0;
                    timecode.put("timestamp", String.format("%d:%02d", minutes, seconds));
                    timecode.put("totalSeconds", minutes * 60 + seconds);
                } else {
                    continue;
                }
                
                timecode.put("comment", body.length() > 100 ? body.substring(0, 97) + "..." : body);
                timecode.put("author", comment.getOrDefault("author", "unknown"));
                timecode.put("score", comment.getOrDefault("score", 0));
                timecodes.add(timecode);
                break; // 댓글당 하나의 타임코드만 추출
            }
        }
        
        // 타임스탬프 순으로 정렬
        timecodes.sort(Comparator.comparing(tc -> (Integer) tc.get("totalSeconds")));
        
        return timecodes.stream().limit(10).collect(Collectors.toList());
    }

    // 댓글에 별점 추가
    private List<Map<String, Object>> enhanceCommentsWithRating(List<Map<String, Object>> comments) {
        return comments.stream().map(comment -> {
            Map<String, Object> enhanced = new HashMap<>(comment);
            int score = ((Number) comment.getOrDefault("score", 0)).intValue();
            
            // 점수에 따른 별점 계산 (1~5점)
            int rating;
            if (score >= 100) rating = 5;
            else if (score >= 50) rating = 4;
            else if (score >= 20) rating = 3;
            else if (score >= 5) rating = 2;
            else rating = 1;
            
            enhanced.put("rating", rating);
            enhanced.put("stars", "★".repeat(rating) + "☆".repeat(5 - rating));
            
            // 감정 분석
            String body = (String) comment.getOrDefault("body", "");
            String sentiment = analyzeSingleCommentSentiment(body);
            String sentimentEmoji;
            switch (sentiment) {
                case "positive": sentimentEmoji = "😊"; break;
                case "negative": sentimentEmoji = "😡"; break;
                default: sentimentEmoji = "😐"; break;
            }
            enhanced.put("sentiment", sentiment);
            enhanced.put("sentimentEmoji", sentimentEmoji);
            
            return enhanced;
        }).collect(Collectors.toList());
    }

    // GPT 기반 전체 반응 요약 생성
    public String generateOverallSummary(Map<String, Object> analysis) {
        StringBuilder summary = new StringBuilder();
        
        @SuppressWarnings("unchecked")
        Map<String, Integer> sentiment = (Map<String, Integer>) analysis.get("sentimentAnalysis");
        int total = sentiment.get("positive") + sentiment.get("neutral") + sentiment.get("negative");
        
        if (total == 0) {
            return "댓글이 없어 반응을 분석할 수 없습니다.";
        }
        
        // 전체적인 반응 톤 분석
        double positiveRatio = (double) sentiment.get("positive") / total;
        double negativeRatio = (double) sentiment.get("negative") / total;
        
        if (positiveRatio > 0.6) {
            summary.append("시청자들은 전반적으로 이 영상을 매우 긍정적으로 받아들였습니다.");
        } else if (negativeRatio > 0.4) {
            summary.append("시청자들의 반응이 다소 엇갈렸으며, 일부 부정적인 의견도 있었습니다.");
        } else {
            summary.append("시청자들의 반응은 대체로 균형잡힌 편이었습니다.");
        }
        
        // 주요 키워드 언급
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> keywords = (List<Map<String, Object>>) analysis.get("keywords");
        if (!keywords.isEmpty()) {
            summary.append(" 특히 ");
            for (int i = 0; i < Math.min(3, keywords.size()); i++) {
                if (i > 0) summary.append(", ");
                summary.append("'").append(keywords.get(i).get("text")).append("'");
            }
            summary.append(" 관련 언급이 많았습니다.");
        }
        
        return summary.toString();
    }
}