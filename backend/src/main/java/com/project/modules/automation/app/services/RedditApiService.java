package com.project.modules.automation.app.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.automation.app.utils.RateLimiter;
import org.springframework.stereotype.Service;
import java.io.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class RedditApiService {
  private final AutomationConfigService configService;
  private final RateLimiter rateLimiter;
  private final HttpClient client = HttpClient.newHttpClient();
  private final ObjectMapper mapper = new ObjectMapper();
  private String accessToken;
  private Instant tokenExpiryTime;
  
  // Legacy API 속도 제한 관리 (백업용)
  private final AtomicInteger apiCallCount = new AtomicInteger(0);
  private final AtomicLong lastResetTime = new AtomicLong(System.currentTimeMillis());
  private static final int MAX_CALLS_PER_MINUTE = 40;
  private static final long MINUTE_IN_MILLIS = 60_000L;

  public RedditApiService(AutomationConfigService configService, RateLimiter rateLimiter) {
    this.configService = configService;
    this.rateLimiter = rateLimiter;
  }

  public void authenticate() throws Exception {
    String clientId = configService.getConfig("reddit.client_id");
    String clientSecret = configService.getConfig("reddit.client_secret");
    
    String auth = Base64.getEncoder().encodeToString((clientId + ":" + clientSecret).getBytes());
    String body = "grant_type=client_credentials";

    HttpRequest request = HttpRequest.newBuilder()
        .uri(URI.create("https://www.reddit.com/api/v1/access_token"))
        .header("Authorization", "Basic " + auth)
        .header("Content-Type", "application/x-www-form-urlencoded")
        .POST(HttpRequest.BodyPublishers.ofString(body))
        .build();

    HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
    JsonNode json = mapper.readTree(response.body());

    if (json.has("access_token")) {
      this.accessToken = json.get("access_token").asText();
      int expiresIn = json.get("expires_in").asInt();
      this.tokenExpiryTime = Instant.now().plusSeconds(expiresIn - 60);
    } else {
      throw new IllegalStateException("AccessToken 발급 실패: " + response.body());
    }
  }

  // API 속도 제한 확인 및 대기
  private void checkRateLimit() throws InterruptedException {
    long currentTime = System.currentTimeMillis();
    
    // 1분이 지났으면 카운트 리셋
    if (currentTime - lastResetTime.get() >= MINUTE_IN_MILLIS) {
      apiCallCount.set(0);
      lastResetTime.set(currentTime);
    }
    
    // 최대 호출 수 초과시 대기
    if (apiCallCount.get() >= MAX_CALLS_PER_MINUTE) {
      long waitTime = MINUTE_IN_MILLIS - (currentTime - lastResetTime.get());
      System.out.println(String.format("⏳ Reddit API 속도 제한: %d초 대기 중...", waitTime / 1000));
      Thread.sleep(waitTime + 1000); // 1초 여유
      
      // 대기 후 리셋
      apiCallCount.set(0);
      lastResetTime.set(System.currentTimeMillis());
    }
    
    apiCallCount.incrementAndGet();
  }

  private void ensureAuthenticated() throws Exception {
    if (this.accessToken == null || Instant.now().isAfter(this.tokenExpiryTime)) {
      authenticate();
    }
  }

  public List<Map<String, String>> fetchVideoPostsFromSubreddit(String subreddit) {
    // Rate Limiter 적용
    if (!rateLimiter.tryAcquireRedditApi()) {
      System.out.println("⚠️ Reddit API 속도 제한 - 요청 대기 중...");
      try {
        Thread.sleep(1000); // 1초 대기 후 재시도
        if (!rateLimiter.tryAcquireRedditApi()) {
          System.err.println("❌ Reddit API 속도 제한 초과");
          return new ArrayList<>();
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return new ArrayList<>();
      }
    }
    List<Map<String, String>> results = new ArrayList<>();
    Set<String> seenUrls = new HashSet<>(); // 중복 제거용
    
    // 48시간 이내 최신 인기 콘텐츠에 집중
    String[] sortTypes = {"hot", "top", "rising", "new"};
    String[] timePeriods = {"day"}; // 48시간 이내 컨텐츠에 집중
    
    try {
      ensureAuthenticated();
      String userAgent = configService.getConfig("reddit.user_agent");
      long fortyEightHoursAgo = (System.currentTimeMillis() / 1000) - (48 * 60 * 60); // 48시간 전 timestamp

      for (String sortType : sortTypes) {
        for (String timePeriod : timePeriods) {
          String url = String.format("https://oauth.reddit.com/r/%s/%s?limit=100&t=%s", 
            URLEncoder.encode(subreddit, StandardCharsets.UTF_8), sortType, timePeriod);
          
          HttpRequest request = HttpRequest.newBuilder()
              .uri(URI.create(url))
              .header("Authorization", "Bearer " + accessToken)
              .header("User-Agent", userAgent)
              .build();

          HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
          JsonNode root = mapper.readTree(response.body());
          JsonNode posts = root.path("data").path("children");

          if (posts.isArray()) {
            for (JsonNode postElement : posts) {
              JsonNode postData = postElement.path("data");
              long postCreatedUtc = postData.path("created_utc").asLong(0);
              
              // 48시간 이내 게시물만 처리
              if (hasVideo(postData) && postCreatedUtc >= fortyEightHoursAgo) {
                Map<String, String> postInfo = extractPostInfo(postData);
                String postUrl = postInfo.get("post_url");
                
                // 중복 제거 및 개선된 인기도 기준 적용
                if (!seenUrls.contains(postUrl) && meetsEnhancedPopularityThreshold(postData, subreddit)) {
                  seenUrls.add(postUrl);
                  postInfo.put("score", String.valueOf(postData.path("score").asInt(0)));
                  postInfo.put("num_comments", String.valueOf(postData.path("num_comments").asInt(0)));
                  postInfo.put("upvote_ratio", String.valueOf(postData.path("upvote_ratio").asDouble(0.0)));
                  postInfo.put("sort_type", sortType);
                  postInfo.put("time_period", timePeriod);
                  
                  // 종합 인기도 점수 계산
                  double popularityScore = calculatePopularityScore(postData, subreddit);
                  postInfo.put("popularity_score", String.valueOf(popularityScore));
                  
                  results.add(postInfo);
                }
              }
            }
          }
          
          Thread.sleep(1500); // Rate limit 증가
        }
      }

    } catch (Exception e) {
      System.out.println("[" + subreddit + "] 확장 비디오 수집 실패");
      e.printStackTrace();
    }
    
    // 종합 인기도 점수 순으로 정렬
    results.sort((a, b) -> Double.compare(
      Double.parseDouble(b.getOrDefault("popularity_score", "0")), 
      Double.parseDouble(a.getOrDefault("popularity_score", "0"))
    ));
    
    System.out.println(String.format("[%s] 총 %d개의 48시간 이내 고품질 비디오 수집됨", subreddit, results.size()));
    return results;
  }

  public List<Map<String, String>> fetchFromMultiplePopularSubreddits() {
    List<Map<String, String>> allResults = new ArrayList<>();
    Set<String> seenPostKeys = new HashSet<>();
    
    // 인기 있는 비디오 서브레딧들 (재미 카테고리 우선)
    String[] popularSubreddits = {
      "funny", "gifs", "Unexpected", "instant_regret", "Whatcouldgowrong", // 재미 우선
      "nextfuckinglevel", "Damnthatsinteresting", "interestingasfuck", 
      "videos", "PublicFreakout", "maybemaybemaybe",
      "holdmybeer", "nonononoyes", "yesyesyesyesno", "AbruptChaos"
    };
    
    for (String subreddit : popularSubreddits) {
      try {
        List<Map<String, String>> subredditResults = fetchVideoPostsFromSubreddit(subreddit);
        for (Map<String, String> post : subredditResults) {
          String postUrl = post.get("post_url");
          String redditId = post.get("reddit_id");
          String key = null;
          if (postUrl != null && !postUrl.trim().isEmpty()) {
            key = postUrl;
          } else if (redditId != null && !redditId.trim().isEmpty()) {
            key = "id:" + redditId;
          }
          if (key == null || seenPostKeys.add(key)) {
            allResults.add(post);
          }
        }
        Thread.sleep(2000); // 서브레딧 간 간격
      } catch (Exception e) {
        System.out.println("서브레딧 " + subreddit + " 처리 중 오류: " + e.getMessage());
      }
    }
    
    // 전체 결과를 종합 인기도 점수로 정렬
    allResults.sort((a, b) -> Double.compare(
      Double.parseDouble(b.getOrDefault("popularity_score", "0")), 
      Double.parseDouble(a.getOrDefault("popularity_score", "0"))
    ));
    
    // Limit to top 100 results
    if (allResults.size() > 100) {
      allResults = allResults.subList(0, 100);
      System.out.println("Top 100 videos selected");
    }
    
    System.out.println(String.format("전체 %d개의 48시간 이내 고품질 인기 비디오 수집 완료", allResults.size()));
    return allResults;
  }

  private boolean meetsPopularityThreshold(JsonNode postData) {
    int score = postData.path("score").asInt(0);
    int numComments = postData.path("num_comments").asInt(0);
    double upvoteRatio = postData.path("upvote_ratio").asDouble(0.0);
    
    // 인기도 기준: 점수 100 이상 OR (점수 50 이상 AND 댓글 20개 이상) OR upvote_ratio 0.8 이상
    return score >= 100 || (score >= 50 && numComments >= 20) || upvoteRatio >= 0.8;
  }
  
  // 개선된 인기도 기준 (댓글 반응 종합 판단)
  private boolean meetsEnhancedPopularityThreshold(JsonNode postData, String subreddit) {
    int score = postData.path("score").asInt(0);
    int numComments = postData.path("num_comments").asInt(0);
    double upvoteRatio = postData.path("upvote_ratio").asDouble(0.0);
    long createdUtc = postData.path("created_utc").asLong(0);
    long hoursOld = (System.currentTimeMillis() / 1000 - createdUtc) / 3600;
    
    // 시간당 점수 계산 (최신성 반영)
    double scorePerHour = hoursOld > 0 ? (double) score / hoursOld : score;
    double commentsPerHour = hoursOld > 0 ? (double) numComments / hoursOld : numComments;
    
    // 재미 카테고리 판단
    boolean isFunCategory = isFunCategory(subreddit);
    
    // 기본 임계값
    double minScore = isFunCategory ? 30 : 50; // 재미 카테고리는 낮은 점수도 허용
    double minComments = isFunCategory ? 10 : 15;
    double minUpvoteRatio = 0.7;
    double minScorePerHour = isFunCategory ? 5 : 8;
    
    // 종합 판단: 여러 조건 중 하나라도 만족하면 통과
    return (score >= minScore && upvoteRatio >= minUpvoteRatio) ||
           (numComments >= minComments && upvoteRatio >= minUpvoteRatio) ||
           (scorePerHour >= minScorePerHour && upvoteRatio >= 0.6) ||
           (score >= 200) || // 절대적 고인기
           (upvoteRatio >= 0.9 && score >= 20); // 압도적 호응
  }
  
  // 종합 인기도 점수 계산 (댓글 반응 모든 요소 종합)
  private double calculatePopularityScore(JsonNode postData, String subreddit) {
    int score = postData.path("score").asInt(0);
    int numComments = postData.path("num_comments").asInt(0);
    double upvoteRatio = postData.path("upvote_ratio").asDouble(0.0);
    long createdUtc = postData.path("created_utc").asLong(0);
    long hoursOld = Math.max((System.currentTimeMillis() / 1000 - createdUtc) / 3600, 1);
    
    // 기본 점수 계산
    double baseScore = score * 1.0;
    double commentScore = numComments * 2.0; // 댓글은 참여도를 나타내므로 가중치 높음
    double ratioScore = upvoteRatio * 100.0; // 호감도 점수
    
    // 시간당 활동도 (최신성 보너스)
    double timeActivityBonus = (score + numComments * 2) / (double) hoursOld;
    if (hoursOld <= 6) timeActivityBonus *= 1.5; // 6시간 이내는 추가 보너스
    
    // 재미 카테고리 보너스
    double categoryMultiplier = isFunCategory(subreddit) ? 1.3 : 1.0;
    
    // 댓글 대비 점수 비율 보너스 (화제성)
    double engagementRatio = numComments > 0 ? Math.min(score / (double) numComments, 50) : score;
    double engagementBonus = engagementRatio * 0.5;
    
    // 최종 종합 점수
    double totalScore = (baseScore + commentScore + ratioScore + timeActivityBonus + engagementBonus) * categoryMultiplier;
    
    return Math.round(totalScore * 100.0) / 100.0; // 소수점 2자리까지
  }
  
  // 재미 카테고리 판단
  private boolean isFunCategory(String subreddit) {
    String[] funCategories = {
      "funny", "gifs", "Unexpected", "instant_regret", "Whatcouldgowrong",
      "maybemaybemaybe", "holdmybeer", "nonononoyes", "yesyesyesyesno", "AbruptChaos"
    };
    
    return Arrays.asList(funCategories).contains(subreddit.toLowerCase());
  }

  private boolean hasVideo(JsonNode postData) {
    return postData.has("secure_media") && !postData.path("secure_media").isNull()
        && postData.path("secure_media").has("reddit_video");
  }

  private Map<String, String> extractPostInfo(JsonNode postData) {
    Map<String, String> postInfo = new HashMap<>();
    postInfo.put("title", postData.path("title").asText("(제목 없음)"));
    // postUrl 생성 시 확실하게 생성되도록 보장
    String permalink = postData.path("permalink").asText("");
    String fullUrl = permalink.isEmpty() ? "" : "https://www.reddit.com" + permalink;
    postInfo.put("post_url", fullUrl);
    postInfo.put("postUrl", fullUrl); // 대체 키도 추가
    postInfo.put("selftext", cleanText(postData.path("selftext").asText("")));
    postInfo.put("subreddit", postData.path("subreddit").asText(""));
    postInfo.put("reddit_id", postData.path("id").asText(""));
    postInfo.put("author", postData.path("author").asText(""));
    postInfo.put("created_utc", String.valueOf(postData.path("created_utc").asLong()));
    
    // 비디오 정보 추출
    JsonNode videoData = postData.path("secure_media").path("reddit_video");
    if (!videoData.isMissingNode()) {
      postInfo.put("video_duration", String.valueOf(videoData.path("duration").asInt()));
      postInfo.put("video_width", String.valueOf(videoData.path("width").asInt()));
      postInfo.put("video_height", String.valueOf(videoData.path("height").asInt()));
      postInfo.put("video_url", videoData.path("fallback_url").asText(""));
    }
    
    return postInfo;
  }

  public List<Map<String, String>> fetchCommentsForPost(String postUrl) {
    List<Map<String, String>> comments = new ArrayList<>();
    try {
      ensureAuthenticated();
      String userAgent = configService.getConfig("reddit.user_agent");
      
      // Reddit URL을 JSON API URL로 변환
      String jsonUrl = postUrl.replace("www.reddit.com", "oauth.reddit.com") + ".json?limit=100&sort=top";
      
      HttpRequest request = HttpRequest.newBuilder()
          .uri(URI.create(jsonUrl))
          .header("Authorization", "Bearer " + accessToken)
          .header("User-Agent", userAgent)
          .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      JsonNode root = mapper.readTree(response.body());
      
      // Reddit API는 [post_data, comments_data] 형태로 반환
      if (root.isArray() && root.size() > 1) {
        JsonNode commentsSection = root.get(1);
        JsonNode commentsArray = commentsSection.path("data").path("children");
        
        if (commentsArray.isArray()) {
          extractCommentsRecursively(commentsArray, comments, 0, 3); // 최대 3단계 깊이
        }
      }
      
      Thread.sleep(1000);
      
    } catch (Exception e) {
      System.out.println("댓글 수집 실패: " + postUrl + " - " + e.getMessage());
    }
    
    return comments;
  }

  private void extractCommentsRecursively(JsonNode commentsArray, List<Map<String, String>> comments, int depth, int maxDepth) {
    if (depth >= maxDepth) return;
    
    for (JsonNode commentElement : commentsArray) {
      JsonNode commentData = commentElement.path("data");
      
      // 실제 댓글인지 확인 (deleted/removed가 아닌)
      if (!commentData.path("body").asText("").isEmpty() && 
          !commentData.path("body").asText("").equals("[removed]") &&
          !commentData.path("body").asText("").equals("[deleted]")) {
        
        Map<String, String> comment = new HashMap<>();
        comment.put("author", commentData.path("author").asText(""));
        comment.put("body", cleanText(commentData.path("body").asText("")));
        comment.put("score", String.valueOf(commentData.path("score").asInt()));
        comment.put("created_utc", String.valueOf(commentData.path("created_utc").asLong()));
        comment.put("depth", String.valueOf(depth));
        comment.put("is_submitter", String.valueOf(commentData.path("is_submitter").asBoolean()));
        
        comments.add(comment);
        
        // 대댓글 처리
        JsonNode replies = commentData.path("replies");
        if (!replies.isMissingNode() && !replies.asText("").isEmpty()) {
          JsonNode repliesArray = replies.path("data").path("children");
          if (repliesArray.isArray()) {
            extractCommentsRecursively(repliesArray, comments, depth + 1, maxDepth);
          }
        }
      }
    }
  }

  private String cleanText(String text) {
    if (text == null) return "";
    return text.replaceAll("[\\t\\n\\r]+", " ").trim();
  }

  // 개별 게시물의 완전한 정보 수집 (별점, 댓글, 상세정보)
  public Map<String, Object> fetchDetailedPostInfo(String postId, String subreddit) {
    Map<String, Object> detailedInfo = new HashMap<>();
    
    try {
      checkRateLimit(); // API 속도 제한 확인
      ensureAuthenticated();
      String userAgent = configService.getConfig("reddit.user_agent");
      
      // 개별 게시물 정보 가져오기
      String apiUrl = String.format("https://oauth.reddit.com/r/%s/comments/%s.json?limit=500&sort=top", 
                                   subreddit, postId);
      
      HttpRequest request = HttpRequest.newBuilder()
          .uri(URI.create(apiUrl))
          .header("Authorization", "Bearer " + accessToken)
          .header("User-Agent", userAgent)
          .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      
      if (response.statusCode() == 200) {
        JsonNode root = mapper.readTree(response.body());
        
        if (root.isArray() && root.size() > 0) {
          // 게시물 정보 (첫 번째 요소)
          JsonNode postSection = root.get(0);
          JsonNode postData = postSection.path("data").path("children").get(0).path("data");
          
          // 기본 게시물 정보
          detailedInfo.put("id", postData.path("id").asText(""));
          detailedInfo.put("title", postData.path("title").asText(""));
          detailedInfo.put("author", postData.path("author").asText(""));
          detailedInfo.put("subreddit", postData.path("subreddit").asText(""));
          detailedInfo.put("created_utc", postData.path("created_utc").asLong());
          detailedInfo.put("selftext", cleanText(postData.path("selftext").asText("")));
          detailedInfo.put("url", postData.path("url").asText(""));
          String detailedPermalink = postData.path("permalink").asText("");
          String detailedFullUrl = detailedPermalink.isEmpty() ? "" : "https://www.reddit.com" + detailedPermalink;
          detailedInfo.put("permalink", detailedFullUrl);
          detailedInfo.put("post_url", detailedFullUrl); // 일관된 키 사용
          
          // 점수 및 투표 정보
          detailedInfo.put("score", postData.path("score").asInt());
          detailedInfo.put("upvote_ratio", postData.path("upvote_ratio").asDouble());
          detailedInfo.put("num_comments", postData.path("num_comments").asInt());
          detailedInfo.put("ups", postData.path("ups").asInt()); // upvotes
          detailedInfo.put("downs", postData.path("downs").asInt()); // downvotes
          
          // 카테고리 및 플레어
          detailedInfo.put("link_flair_text", postData.path("link_flair_text").asText(""));
          detailedInfo.put("link_flair_background_color", postData.path("link_flair_background_color").asText(""));
          
          // 어워드 정보
          List<Map<String, Object>> awards = new ArrayList<>();
          JsonNode awardsArray = postData.path("all_awardings");
          if (awardsArray.isArray()) {
            for (JsonNode award : awardsArray) {
              Map<String, Object> awardInfo = new HashMap<>();
              awardInfo.put("name", award.path("name").asText(""));
              awardInfo.put("count", award.path("count").asInt());
              awardInfo.put("coin_price", award.path("coin_price").asInt());
              awardInfo.put("icon_url", award.path("icon_url").asText(""));
              awards.add(awardInfo);
            }
          }
          detailedInfo.put("awards", awards);
          
          // 비디오 정보
          JsonNode videoData = postData.path("secure_media").path("reddit_video");
          if (!videoData.isMissingNode()) {
            Map<String, Object> videoInfo = new HashMap<>();
            videoInfo.put("duration", videoData.path("duration").asInt());
            videoInfo.put("width", videoData.path("width").asInt());
            videoInfo.put("height", videoData.path("height").asInt());
            videoInfo.put("fallback_url", videoData.path("fallback_url").asText(""));
            videoInfo.put("hls_url", videoData.path("hls_url").asText(""));
            detailedInfo.put("video_info", videoInfo);
          }
          
          // 댓글 수집 (두 번째 요소)
          if (root.size() > 1) {
            JsonNode commentsSection = root.get(1);
            JsonNode commentsArray = commentsSection.path("data").path("children");
            
            List<Map<String, Object>> comments = new ArrayList<>();
            if (commentsArray.isArray()) {
              extractDetailedCommentsRecursively(commentsArray, comments, 0, 5); // 최대 5단계 깊이
            }
            detailedInfo.put("comments", comments);
          }
        }
      }
      
      System.out.println(String.format("✅ 상세 정보 수집 완료: %s (API 호출 %d/%d)", 
                                        postId, apiCallCount.get(), MAX_CALLS_PER_MINUTE));
      
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      System.out.println("❌ API 속도 제한 대기 중 인터럽트: " + postId);
    } catch (Exception e) {
      System.out.println("❌ 상세 정보 수집 실패: " + postId + " - " + e.getMessage());
    }
    
    return detailedInfo;
  }

  private void extractDetailedCommentsRecursively(JsonNode commentsArray, List<Map<String, Object>> comments, int depth, int maxDepth) {
    if (depth >= maxDepth) return;
    
    for (JsonNode commentElement : commentsArray) {
      JsonNode commentData = commentElement.path("data");
      String kind = commentElement.path("kind").asText("");
      
      // "t1"은 댓글을 의미, "more"는 더 많은 댓글이 있음을 의미
      if ("t1".equals(kind)) {
        String body = commentData.path("body").asText("");
        
        // 삭제되지 않은 실제 댓글만 처리
        if (!body.isEmpty() && 
            !body.equals("[removed]") && 
            !body.equals("[deleted]") &&
            !body.equals("[collapsed comment]")) {
          
          Map<String, Object> comment = new HashMap<>();
          comment.put("id", commentData.path("id").asText(""));
          comment.put("author", commentData.path("author").asText(""));
          comment.put("body", cleanText(body));
          comment.put("body_html", commentData.path("body_html").asText(""));
          comment.put("score", commentData.path("score").asInt());
          comment.put("ups", commentData.path("ups").asInt());
          comment.put("downs", commentData.path("downs").asInt());
          comment.put("created_utc", commentData.path("created_utc").asLong());
          comment.put("depth", depth);
          comment.put("is_submitter", commentData.path("is_submitter").asBoolean());
          comment.put("distinguished", commentData.path("distinguished").asText(""));
          comment.put("stickied", commentData.path("stickied").asBoolean());
          comment.put("permalink", "https://www.reddit.com" + commentData.path("permalink").asText(""));
          
          // 댓글 어워드 정보
          List<Map<String, Object>> commentAwards = new ArrayList<>();
          JsonNode commentAwardsArray = commentData.path("all_awardings");
          if (commentAwardsArray.isArray()) {
            for (JsonNode award : commentAwardsArray) {
              Map<String, Object> awardInfo = new HashMap<>();
              awardInfo.put("name", award.path("name").asText(""));
              awardInfo.put("count", award.path("count").asInt());
              awardInfo.put("icon_url", award.path("icon_url").asText(""));
              commentAwards.add(awardInfo);
            }
          }
          comment.put("awards", commentAwards);
          
          comments.add(comment);
          
          // 대댓글 처리
          JsonNode replies = commentData.path("replies");
          if (!replies.isMissingNode() && !replies.asText("").isEmpty() && !replies.isNull()) {
            JsonNode repliesArray = replies.path("data").path("children");
            if (repliesArray.isArray()) {
              extractDetailedCommentsRecursively(repliesArray, comments, depth + 1, maxDepth);
            }
          }
        }
      }
    }
  }
}

