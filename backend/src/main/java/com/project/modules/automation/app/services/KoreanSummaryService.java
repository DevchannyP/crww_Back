package com.project.modules.automation.app.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

@Service
public class KoreanSummaryService {
  private final AutomationConfigService configService;
  private final HttpClient client = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(30))
      .build();
  private final ObjectMapper mapper = new ObjectMapper();

  public KoreanSummaryService(AutomationConfigService configService) {
    this.configService = configService;
  }

  /**
   * 비디오와 관련된 모든 정보를 바탕으로 한국어 요약을 생성합니다.
   */
  public String generateKoreanVideoSummary(Map<String, Object> postInfo, List<Map<String, Object>> comments, String transcript) {
    try {
      String prompt = buildSummaryPrompt(postInfo, comments, transcript);
      return generateSummaryWithOpenAI(prompt);
    } catch (Exception e) {
      System.out.println("❌ 한국어 요약 생성 실패: " + e.getMessage());
      return "요약 생성에 실패했습니다: " + e.getMessage();
    }
  }

  private String buildSummaryPrompt(Map<String, Object> postInfo, List<Map<String, Object>> comments, String transcript) {
    StringBuilder prompt = new StringBuilder();
    
    prompt.append("다음은 Reddit 비디오 게시물에 대한 완전한 정보입니다. 이를 바탕으로 한국어로 명확하고 유용한 요약을 작성해주세요.\n\n");
    
    // 게시물 기본 정보
    prompt.append("=== 게시물 정보 ===\n");
    prompt.append("제목: ").append(postInfo.getOrDefault("title", "")).append("\n");
    prompt.append("작성자: ").append(postInfo.getOrDefault("author", "")).append("\n");
    prompt.append("서브레딧: r/").append(postInfo.getOrDefault("subreddit", "")).append("\n");
    prompt.append("점수: ").append(postInfo.getOrDefault("score", "0")).append("점 (추천률: ")
           .append(String.format("%.1f", ((Number) postInfo.getOrDefault("upvote_ratio", 0)).doubleValue() * 100))
           .append("%)\n");
    prompt.append("댓글 수: ").append(postInfo.getOrDefault("num_comments", "0")).append("개\n");
    
    if (postInfo.containsKey("selftext") && !postInfo.get("selftext").toString().isEmpty()) {
      prompt.append("게시물 내용: ").append(postInfo.get("selftext")).append("\n");
    }
    
    // 비디오 정보
    if (postInfo.containsKey("video_info")) {
      Map<String, Object> videoInfo = (Map<String, Object>) postInfo.get("video_info");
      prompt.append("비디오 길이: ").append(videoInfo.getOrDefault("duration", "0")).append("초\n");
      prompt.append("해상도: ").append(videoInfo.getOrDefault("width", "0")).append("x")
             .append(videoInfo.getOrDefault("height", "0")).append("\n");
    }
    
    // Transcript 정보
    if (transcript != null && !transcript.trim().isEmpty()) {
      prompt.append("\n=== 비디오 Transcript ===\n");
      prompt.append(transcript.substring(0, Math.min(transcript.length(), 2000))); // 처음 2000자만
      if (transcript.length() > 2000) {
        prompt.append("...(더 많은 내용 있음)");
      }
      prompt.append("\n");
    }
    
    // 주요 댓글들
    if (comments != null && !comments.isEmpty()) {
      prompt.append("\n=== 주요 댓글들 ===\n");
      
      // 점수가 높은 댓글 상위 10개만 선택
      comments.stream()
              .sorted((a, b) -> {
                int scoreA = ((Number) a.getOrDefault("score", 0)).intValue();
                int scoreB = ((Number) b.getOrDefault("score", 0)).intValue();
                return Integer.compare(scoreB, scoreA);
              })
              .limit(10)
              .forEach(comment -> {
                int depth = ((Number) comment.getOrDefault("depth", 0)).intValue();
                String indent = "  ".repeat(depth);
                prompt.append(indent).append("- ")
                       .append(comment.getOrDefault("author", "익명"))
                       .append(" (").append(comment.getOrDefault("score", "0")).append("점): ")
                       .append(comment.getOrDefault("body", "")).append("\n");
              });
    }
    
    prompt.append("\n=== 요청사항 ===\n");
    prompt.append("위 정보를 바탕으로 다음 형식으로 한국어 요약을 작성해주세요:\n\n");
    prompt.append("1. **주요 내용**: 비디오의 핵심 내용을 2-3문장으로 요약\n");
    prompt.append("2. **인기 이유**: 왜 이 비디오가 인기를 얻었는지 분석\n");
    prompt.append("3. **주요 반응**: 댓글에서 나타난 주요 반응들\n");
    prompt.append("4. **시청 포인트**: 시청할 때 주목해야 할 포인트들\n\n");
    prompt.append("요약은 명확하고 읽기 쉽게 작성하며, 한국어로 자연스럽게 표현해주세요.");
    
    return prompt.toString();
  }

  private String generateSummaryWithOpenAI(String prompt) throws IOException, InterruptedException {
    String apiKey = configService.getConfig("openai.api_key");
    if (apiKey == null || apiKey.isEmpty()) {
      throw new IllegalStateException("OpenAI API 키가 설정되지 않았습니다.");
    }

    Map<String, Object> requestBody = new HashMap<>();
    requestBody.put("model", "gpt-4o-mini");
    requestBody.put("max_tokens", 1000);
    requestBody.put("temperature", 0.7);
    
    List<Map<String, String>> messages = new ArrayList<>();
    Map<String, String> systemMessage = new HashMap<>();
    systemMessage.put("role", "system");
    systemMessage.put("content", "당신은 Reddit 비디오 콘텐츠를 분석하고 한국어로 명확한 요약을 제공하는 전문가입니다. 사용자가 제공하는 정보를 바탕으로 유용하고 이해하기 쉬운 요약을 작성해주세요.");
    messages.add(systemMessage);
    
    Map<String, String> userMessage = new HashMap<>();
    userMessage.put("role", "user");
    userMessage.put("content", prompt);
    messages.add(userMessage);
    
    requestBody.put("messages", messages);

    String requestJson = mapper.writeValueAsString(requestBody);
    
    HttpRequest request = HttpRequest.newBuilder()
        .uri(URI.create("https://api.openai.com/v1/chat/completions"))
        .header("Authorization", "Bearer " + apiKey)
        .header("Content-Type", "application/json")
        .timeout(Duration.ofSeconds(60))
        .POST(HttpRequest.BodyPublishers.ofString(requestJson))
        .build();

    HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
    
    if (response.statusCode() == 200) {
      JsonNode responseJson = mapper.readTree(response.body());
      JsonNode choices = responseJson.path("choices");
      
      if (choices.isArray() && choices.size() > 0) {
        String summary = choices.get(0).path("message").path("content").asText("");
        System.out.println("✅ 한국어 요약 생성 완료 (" + summary.length() + "자)");
        return summary;
      }
    }
    
    throw new IOException("OpenAI API 응답 오류: " + response.statusCode() + " - " + response.body());
  }

  /**
   * 텍스트 파일로 상세 정보를 저장합니다.
   */
  public void saveDetailedInfoToFile(Map<String, Object> postInfo, List<Map<String, Object>> comments, 
                                   String transcript, String summary, String filePath) {
    try {
      java.io.File file = new java.io.File(filePath);
      file.getParentFile().mkdirs();
      
      try (java.io.FileWriter writer = new java.io.FileWriter(file, java.nio.charset.StandardCharsets.UTF_8)) {
        writer.write("=== Reddit 비디오 완전 분석 보고서 ===\n");
        writer.write("생성일시: " + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "\n\n");
        
        // 기본 정보
        writer.write("📱 게시물 정보\n");
        writer.write("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        writer.write("제목: " + postInfo.getOrDefault("title", "") + "\n");
        writer.write("작성자: " + postInfo.getOrDefault("author", "") + "\n");
        writer.write("서브레딧: r/" + postInfo.getOrDefault("subreddit", "") + "\n");
        writer.write("Reddit ID: " + postInfo.getOrDefault("id", "") + "\n");
        writer.write("URL: " + postInfo.getOrDefault("permalink", "") + "\n");
        
        if (postInfo.containsKey("selftext") && !postInfo.get("selftext").toString().isEmpty()) {
          writer.write("게시물 내용: " + postInfo.get("selftext") + "\n");
        }
        writer.write("\n");
        
        // 점수 및 통계
        writer.write("📊 통계 정보\n");
        writer.write("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        writer.write("점수: " + postInfo.getOrDefault("score", "0") + "점\n");
        writer.write("추천수(Upvotes): " + postInfo.getOrDefault("ups", "0") + "\n");
        writer.write("반대수(Downvotes): " + postInfo.getOrDefault("downs", "0") + "\n");
        writer.write("추천 비율: " + String.format("%.1f", ((Number) postInfo.getOrDefault("upvote_ratio", 0)).doubleValue() * 100) + "%\n");
        writer.write("댓글 수: " + postInfo.getOrDefault("num_comments", "0") + "개\n\n");
        
        // 어워드 정보
        if (postInfo.containsKey("awards")) {
          List<Map<String, Object>> awards = (List<Map<String, Object>>) postInfo.get("awards");
          if (!awards.isEmpty()) {
            writer.write("🏆 받은 어워드\n");
            writer.write("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            for (Map<String, Object> award : awards) {
              writer.write("- " + award.getOrDefault("name", "") + 
                          " x" + award.getOrDefault("count", "0") + 
                          " (가격: " + award.getOrDefault("coin_price", "0") + " 코인)\n");
            }
            writer.write("\n");
          }
        }
        
        // 비디오 정보
        if (postInfo.containsKey("video_info")) {
          Map<String, Object> videoInfo = (Map<String, Object>) postInfo.get("video_info");
          writer.write("🎥 비디오 정보\n");
          writer.write("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
          int duration = ((Number) videoInfo.getOrDefault("duration", 0)).intValue();
          writer.write("길이: " + (duration / 60) + "분 " + (duration % 60) + "초\n");
          writer.write("해상도: " + videoInfo.getOrDefault("width", "0") + "x" + videoInfo.getOrDefault("height", "0") + "\n");
          if (videoInfo.containsKey("fallback_url")) {
            writer.write("다운로드 URL: " + videoInfo.get("fallback_url") + "\n");
          }
          writer.write("\n");
        }
        
        // 한국어 요약
        if (summary != null && !summary.trim().isEmpty()) {
          writer.write("🔍 한국어 요약\n");
          writer.write("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
          writer.write(summary + "\n\n");
        }
        
        // Transcript
        if (transcript != null && !transcript.trim().isEmpty()) {
          writer.write("📝 비디오 Transcript\n");
          writer.write("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
          writer.write(transcript + "\n\n");
        }
        
        // 댓글들
        if (comments != null && !comments.isEmpty()) {
          writer.write("💬 댓글 모음 (" + comments.size() + "개)\n");
          writer.write("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
          
          // 점수 순으로 정렬
          comments.stream()
                  .sorted((a, b) -> {
                    int scoreA = ((Number) a.getOrDefault("score", 0)).intValue();
                    int scoreB = ((Number) b.getOrDefault("score", 0)).intValue();
                    return Integer.compare(scoreB, scoreA);
                  })
                  .forEach(comment -> {
                    try {
                      int depth = ((Number) comment.getOrDefault("depth", 0)).intValue();
                      String indent = "  ".repeat(depth);
                      
                      writer.write(indent + "👤 " + comment.getOrDefault("author", "익명") + 
                                  " (" + comment.getOrDefault("score", "0") + "점");
                      
                      if (comment.containsKey("awards")) {
                        List<Map<String, Object>> commentAwards = (List<Map<String, Object>>) comment.get("awards");
                        if (!commentAwards.isEmpty()) {
                          writer.write(" 🏆" + commentAwards.size() + "개 어워드");
                        }
                      }
                      
                      if ((Boolean) comment.getOrDefault("is_submitter", false)) {
                        writer.write(" [OP]");
                      }
                      if (comment.getOrDefault("distinguished", "").toString().equals("moderator")) {
                        writer.write(" [MOD]");
                      }
                      
                      writer.write(")\n");
                      writer.write(indent + comment.getOrDefault("body", "") + "\n\n");
                      
                    } catch (IOException e) {
                      System.out.println("댓글 쓰기 중 오류: " + e.getMessage());
                    }
                  });
        }
        
        writer.write("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        writer.write("파일 생성 완료: " + java.time.LocalDateTime.now() + "\n");
      }
      
      System.out.println("✅ 상세 정보 텍스트 파일 저장 완료: " + filePath);
      
    } catch (Exception e) {
      System.out.println("❌ 텍스트 파일 저장 실패: " + filePath + " - " + e.getMessage());
    }
  }
}