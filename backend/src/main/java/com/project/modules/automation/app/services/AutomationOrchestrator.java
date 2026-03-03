package com.project.modules.automation.app.services;

import com.project.modules.automation.adapter.persistence.*;
import com.project.modules.automation.app.utils.*;
import com.project.modules.automation.app.services.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;

@Service
public class AutomationOrchestrator {
  private final RedditApiService redditService;
  private final PostClassifierService classifier;
  private final VideoDownloadService downloadService;
  private final VideoProcessingService videoService;
  private final WhisperSTTService sttService;
  private final GptScriptGenerationService gptService;
  private final AutomationConfigService configService;
  private final AutomationTaskJpaRepository taskRepo;
  private final RedditPostJpaRepository postRepo;
  private final TemplateOrchestrationService templateOrchestrationService;
  private final CommentAnalysisService commentAnalysisService;
  private final ObjectMapper objectMapper = new ObjectMapper();
  
  private volatile boolean stopRequested = false;
  private volatile CompletableFuture<Void> currentAutomationTask = null;

  public AutomationOrchestrator(RedditApiService redditService, PostClassifierService classifier,
      VideoDownloadService downloadService, VideoProcessingService videoService,
      WhisperSTTService sttService, GptScriptGenerationService gptService,
      AutomationConfigService configService, 
      AutomationTaskJpaRepository taskRepo, RedditPostJpaRepository postRepo,
      TemplateOrchestrationService templateOrchestrationService,
      CommentAnalysisService commentAnalysisService) {
    this.redditService = redditService;
    this.classifier = classifier;
    this.downloadService = downloadService;
    this.videoService = videoService;
    this.sttService = sttService;
    this.gptService = gptService;
    this.configService = configService;
    this.taskRepo = taskRepo;
    this.postRepo = postRepo;
    this.templateOrchestrationService = templateOrchestrationService;
    this.commentAnalysisService = commentAnalysisService;
  }

  @Async("automationExecutor")
  public CompletableFuture<Void> runCompleteAutomation() {
    // 중지 요청 상태 초기화
    stopRequested = false;
    
    // 이전 작업이 완료되지 않았다면 정리
    cleanupPreviousTask();
    
    // 현재 실행 중인 작업 설정
    currentAutomationTask = CompletableFuture.runAsync(() -> {
      executeAutomationProcess();
    })
    .whenComplete((result, exception) -> {
      // 작업 완료 시 명시적으로 null로 설정하여 메모리 해제
      synchronized (this) {
        if (currentAutomationTask != null) {
          currentAutomationTask = null;
        }
      }
      
      if (exception != null) {
        System.err.println("❌ 자동화 작업 중 예외 발생: " + exception.getMessage());
      } else {
        System.out.println("✅ 자동화 작업 정상 완료");
      }
    });
    
    return currentAutomationTask;
  }
  
  private void executeAutomationProcess() {
    var task = createTask("COMPLETE_AUTOMATION", "🚀 향상된 전체 자동화 실행 - 시스템 준비 중...");
    
    try {
      if (stopRequested || Thread.currentThread().isInterrupted()) {
        completeTaskWithError(task, "❌ 사용자에 의해 중지됨");
        throw new InterruptedException("작업이 중지되었습니다");
      }
      
      updateTaskProgress(task, 5, "🔐 Reddit API 인증 및 권한 확인 중... (약 3초 소요)");
      redditService.authenticate();

      if (stopRequested || Thread.currentThread().isInterrupted()) {
        completeTaskWithError(task, "❌ 사용자에 의해 중지됨");
        throw new InterruptedException("작업이 중지되었습니다");
      }
      
      updateTaskProgress(task, 10, "📊 인기 비디오 대량 수집 시작... 다중 서브레딧에서 콘텐츠 검색 중 (3배 향상된 수집 능력)");
      // 3배 더 많은 인기 콘텐츠 수집
      List<Map<String, String>> redditPosts = redditService.fetchFromMultiplePopularSubreddits();
      
      if (redditPosts == null || redditPosts.isEmpty()) {
        completeTaskWithError(task, "❌ 수집된 게시물 없음 - 네트워크 연결 또는 Reddit API 상태를 확인해주세요");
        return;
      }
      
      if (stopRequested || Thread.currentThread().isInterrupted()) {
        completeTaskWithError(task, "❌ 사용자에 의해 중지됨");
        throw new InterruptedException("작업이 중지되었습니다");
      }

      System.out.println(String.format("✅ 총 %d개의 인기 비디오 수집됨", redditPosts.size()));

      updateTaskProgress(task, 20, "🎯 게시물 분류 시작... AI 분류기로 콘텐츠 카테고리 분석 중 (Comedy, Gaming, Animals, Sports, News 등)");
      Map<String, List<Map<String, String>>> grouped = classifier.classifyPosts(redditPosts);

      String basePath = configService.getDownloadBasePath();
      String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
      
      // 날짜별 폴더 구조 생성 및 관리
      createDateBasedFolderStructure(basePath, today);

      int categoryProgress = 30;
      int totalCategories = grouped.size();
      int currentCategory = 0;

      for (String category : grouped.keySet()) {
        currentCategory++;
        List<Map<String, String>> posts = grouped.get(category);
        if (posts == null || posts.isEmpty()) continue;

        updateTaskProgress(task, categoryProgress, 
          String.format("처리 중: %s (%d/%d) - %d개 비디오", 
          category, currentCategory, totalCategories, posts.size()));
        
        // 날짜별 카테고리 폴더 경로
        String categoryPath = createCategoryPath(basePath, today, category);

        // 확장된 데이터로 데이터베이스 저장
        updateTaskProgress(task, categoryProgress + 2, category + " - 데이터베이스 저장 중...");
        saveEnhancedPostsToDatabase(posts, category, today);

        // 중지 확인
        if (stopRequested || Thread.currentThread().isInterrupted()) {
          completeTaskWithError(task, "❌ 사용자에 의해 중지됨");
          throw new InterruptedException("작업이 중지되었습니다");
        }
        
        // 순차적 개별 동영상 처리 (비동기가 아닌 하나씩 완벽히 처리)
        updateTaskProgress(task, categoryProgress + 5, String.format("🎬 [%s] 개별 동영상 순차 처리 시작... 하나씩 완벽하게 다운로드→처리→STT 진행 중", category));
        processVideosSequentially(posts, category, today, categoryPath, task, categoryProgress);
        
        // 중지 확인
        if (stopRequested || Thread.currentThread().isInterrupted()) {
          completeTaskWithError(task, "❌ 사용자에 의해 중지됨");
          throw new InterruptedException("작업이 중지되었습니다");
        }
        
        // 상세 정보 및 댓글 수집 (API 속도 제한 적용)
        updateTaskProgress(task, categoryProgress + 10, String.format("💬 [%s] 상세 정보 및 댓글 수집 중... Reddit API 속도 제한 준수하며 안전하게 진행", category));
        collectDetailedPostInfoAndComments(posts, category, today);

        // 완전한 transcript 추출
        updateTaskProgress(task, categoryProgress + 12, category + " - 완전한 transcript 추출 중...");
        processCompleteTranscriptionForCategory(categoryPath, category);

        // GPT 기반 스크립트 자동 생성
        updateTaskProgress(task, categoryProgress + 14, category + " - GPT 스크립트 자동 생성 중...");
        generateGptScriptsForCategory(category, today);

        // DaVinci Resolve 프로젝트 스크립트 생성
        updateTaskProgress(task, categoryProgress + 16, category + " - DaVinci 편집 스크립트 생성 중...");
        generateDaVinciProjectScripts(category, today, categoryPath);

        // 템플릿 기반 비디오 작업 생성 (선택적)
        updateTaskProgress(task, categoryProgress + 18, category + " - 템플릿 기반 비디오 작업 생성 중...");
        generateTemplateBasedVideoJobs(category, today);

        categoryProgress = Math.min(30 + (currentCategory * 60 / totalCategories), 90);
      }

      // 폴더 구조 및 통계 정리
      updateTaskProgress(task, 95, "폴더 구조 정리 및 통계 업데이트 중...");
      updateFolderTrackingInfo(basePath, today);

      updateTaskProgress(task, 100, "완료");
      completeTaskSuccess(task, String.format("향상된 자동화 완료 - %d개 비디오 처리됨", redditPosts.size()));

    } catch (InterruptedException e) {
      System.out.println("⛔ 자동화 작업이 강제로 중단되었습니다");
      completeTaskWithError(task, "❌ 사용자에 의해 강제 중지됨");
      Thread.currentThread().interrupt();
    } catch (Exception e) {
      e.printStackTrace();
      completeTaskWithError(task, "오류 발생: " + e.getMessage());
    } finally {
      // 동기화된 블록에서 메모리 해제
      synchronized (this) {
        currentAutomationTask = null;
      }
      
      // 가비지 컬렉션 힌트 (선택적)
      System.gc();
    }
  }

  public void stopAutomation() {
    System.out.println("⛔ 자동화 작업 중지 요청됨");
    stopRequested = true;
    try { downloadService.stopDownloads(); } catch (Exception ignore) {}
    
    // 현재 실행 중인 작업을 강제로 중단
    cleanupPreviousTask();
  }
  
  /**
   * 이전 작업을 정리하여 메모리 누수 방지
   */
  private synchronized void cleanupPreviousTask() {
    if (currentAutomationTask != null) {
      if (!currentAutomationTask.isDone()) {
        System.out.println("⛔ 기존 실행 중인 작업을 강제로 중단합니다");
        currentAutomationTask.cancel(true);
        
        // 취소가 완료될 때까지 잠시 대기
        try {
          Thread.sleep(100);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
        }
      }
      currentAutomationTask = null;
    }
  }

  // 날짜별 폴더 구조 생성
  private void createDateBasedFolderStructure(String basePath, String dateStr) throws IOException {
    String datePath = basePath + dateStr + "/";
    Path dateDir = Paths.get(datePath);
    
    if (!Files.exists(dateDir)) {
      Files.createDirectories(dateDir);
      
      // 폴더 구조 정보 파일 생성
      Path infoFile = dateDir.resolve("folder_info.txt");
      Files.write(infoFile, Arrays.asList(
        "Reddit 자동화 콘텐츠 폴더",
        "생성일: " + LocalDate.now(),
        "폴더 구조:",
        "├── Comedy/",
        "│   ├── downloaded/",
        "│   ├── transcripts/",
        "│   ├── gpt_scripts/",
        "│   └── davinci_projects/",
        "├── Gaming/",
        "├── Animals/",
        "├── Sports/",
        "├── News/",
        "└── Others/"
      ));
      System.out.println("✅ 날짜별 폴더 구조 생성: " + datePath);
    }
  }

  private String createCategoryPath(String basePath, String dateStr, String category) throws IOException {
    String categoryPath = basePath + dateStr + "/" + sanitizeFilename(category) + "/";
    Path categoryDir = Paths.get(categoryPath);
    
    if (!Files.exists(categoryDir)) {
      Files.createDirectories(categoryDir);
      
      // 카테고리별 서브폴더 생성
      Files.createDirectories(categoryDir.resolve("downloaded"));
      Files.createDirectories(categoryDir.resolve("transcripts"));
      Files.createDirectories(categoryDir.resolve("gpt_scripts"));
      Files.createDirectories(categoryDir.resolve("davinci_projects"));
      Files.createDirectories(categoryDir.resolve("comments"));
      Files.createDirectories(categoryDir.resolve("summaries"));
      Files.createDirectories(categoryDir.resolve("detailed_analysis"));
      
      System.out.println("✅ 카테고리 폴더 구조 생성: " + categoryPath);
    }
    
    return categoryPath;
  }

  // 확장된 데이터로 데이터베이스 저장
  private void saveEnhancedPostsToDatabase(List<Map<String, String>> posts, String category, String folderDate) {
    for (Map<String, String> post : posts) {
      try {
        var entity = new RedditPostEntity();
        entity.setTitle(post.get("title"));
        // postUrl 확실하게 저장되도록 보장
        String postUrl = post.get("post_url");
        if (postUrl == null || postUrl.isEmpty()) {
          postUrl = post.get("postUrl"); // 대체 키 체크
        }
        entity.setPostUrl(postUrl);
        entity.setSelfText(post.get("selftext"));
        entity.setCategory(category);
        entity.setSubreddit(post.get("subreddit"));
        entity.setHasVideo(true);
        entity.setFolderDate(folderDate);
        
        // 확장 필드들
        entity.setRedditId(post.get("reddit_id"));
        entity.setAuthor(post.get("author"));
        entity.setScore(parseIntSafe(post.get("score")));
        entity.setNumComments(parseIntSafe(post.get("num_comments")));
        entity.setUpvoteRatio(parseDoubleSafe(post.get("upvote_ratio")));
        entity.setSortType(post.get("sort_type"));
        entity.setTimePeriod(post.get("time_period"));
        entity.setVideoDuration(parseIntSafe(post.get("video_duration")));
        entity.setVideoWidth(parseIntSafe(post.get("video_width")));
        entity.setVideoHeight(parseIntSafe(post.get("video_height")));
        entity.setVideoUrl(post.get("video_url"));
        
        if (post.get("reddit_created_utc") != null) {
          entity.setRedditCreatedUtc(Long.parseLong(post.get("reddit_created_utc")));
        }
        
        try {
          postRepo.save(entity);
          System.out.println("✅ 확장 데이터 저장 완료: " + entity.getTitle());
        } catch (Exception saveException) {
          System.out.println("❌ 확장 데이터 저장 실패: " + entity.getTitle() + " - " + saveException.getMessage());
        }
        
      } catch (Exception e) {
        System.out.println("❌ 게시물 저장 실패: " + post.get("title") + " - " + e.getMessage());
      }
    }
  }

  // 개선된 상세 정보 및 댓글 수집 (API 속도 제한 적용)
  private void collectDetailedPostInfoAndComments(List<Map<String, String>> posts, String category, String folderDate) {
    for (Map<String, String> post : posts) {
      try {
        String redditId = post.get("reddit_id");
        String subreddit = post.get("subreddit");
        String postUrl = post.get("post_url");
        
        if (redditId != null && subreddit != null) {
          // 개별 게시물의 완전한 정보 수집 (API 속도 제한 자동 적용)
          Map<String, Object> detailedInfo = redditService.fetchDetailedPostInfo(redditId, subreddit);
          
          if (!detailedInfo.isEmpty()) {
            // 데이터베이스 업데이트
            var postEntity = postRepo.findByPostUrl(postUrl);
            if (postEntity.isPresent()) {
              RedditPostEntity entity = postEntity.get();
              
              // 상세 점수 정보 업데이트
              if (detailedInfo.containsKey("score")) {
                entity.setScore((Integer) detailedInfo.get("score"));
              }
              if (detailedInfo.containsKey("ups")) {
                entity.setUps((Integer) detailedInfo.get("ups"));
              }
              if (detailedInfo.containsKey("downs")) {
                entity.setDowns((Integer) detailedInfo.get("downs"));
              }
              if (detailedInfo.containsKey("upvote_ratio")) {
                entity.setUpvoteRatio((Double) detailedInfo.get("upvote_ratio"));
              }
              if (detailedInfo.containsKey("num_comments")) {
                entity.setNumComments((Integer) detailedInfo.get("num_comments"));
              }
              
              // 플레어 정보
              if (detailedInfo.containsKey("link_flair_text")) {
                entity.setLinkFlairText((String) detailedInfo.get("link_flair_text"));
              }
              
              // 댓글 정보를 JSON으로 저장
              if (detailedInfo.containsKey("comments")) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> comments = (List<Map<String, Object>>) detailedInfo.get("comments");
                if (!comments.isEmpty()) {
                  try {
                    // JSON 크기 제한 (MySQL LONGTEXT 제한 대비)
                    String commentsJson = objectMapper.writeValueAsString(comments);
                    if (commentsJson.length() > 16777215) { // LONGTEXT 제한 (16MB)
                      // 댓글 수를 줄여서 크기 조정
                      List<Map<String, Object>> limitedComments = comments.stream()
                        .sorted((a, b) -> {
                          int scoreA = ((Number) a.getOrDefault("score", 0)).intValue();
                          int scoreB = ((Number) b.getOrDefault("score", 0)).intValue();
                          return Integer.compare(scoreB, scoreA);
                        })
                        .limit(100) // 상위 100개 댓글만
                        .collect(java.util.stream.Collectors.toList());
                      
                      commentsJson = objectMapper.writeValueAsString(limitedComments);
                      System.out.println("⚠️ 댓글 데이터 크기 제한으로 상위 100개만 저장: " + commentsJson.length() + "자");
                    }
                    
                    entity.setCommentsJson(commentsJson);
                    System.out.println(String.format("✅ 댓글 JSON 저장 준비 완료: %d개 댓글, %d자", 
                                                     comments.size(), commentsJson.length()));
                    
                    // 댓글 분석 실행 (별점, 감정분석, 키워드 추출)
                    System.out.println("🔍 댓글 분석 시작...");
                    try {
                      Map<String, Object> analysisResult = commentAnalysisService.analyzeComments(comments);
                      
                      if (analysisResult != null && !analysisResult.isEmpty()) {
                        String analysisJson = objectMapper.writeValueAsString(analysisResult);
                        // 분석 결과도 크기 제한
                        if (analysisJson.length() <= 16777215) {
                          entity.setCommentAnalysisJson(analysisJson);
                          System.out.println(String.format("✅ 댓글 분석 완료: 상위 %d개 댓글 분석됨", 
                            ((List<?>) analysisResult.getOrDefault("topComments", java.util.Collections.emptyList())).size()));
                        } else {
                          System.out.println("⚠️ 댓글 분석 결과 크기 초과로 저장 생략");
                        }
                      }
                    } catch (Exception analysisException) {
                      System.out.println("❌ 댓글 분석 실패: " + analysisException.getMessage());
                      // 분석 실패해도 댓글 데이터는 저장
                    }
                    
                  } catch (com.fasterxml.jackson.core.JsonProcessingException jsonException) {
                    System.out.println("❌ 댓글 JSON 변환 실패 (JSON 구조 오류): " + jsonException.getMessage());
                    // JSON 파싱 실패시 댓글 개수만 저장
                    entity.setCommentsJson("{\"error\":\"JSON parsing failed\",\"commentCount\":" + comments.size() + "}");
                  } catch (Exception jsonException) {
                    System.out.println("❌ 댓글 JSON 변환 실패: " + jsonException.getMessage());
                    jsonException.printStackTrace();
                    // 실패해도 계속 진행
                  }
                  
                  // 댓글을 텍스트 파일로도 저장
                  String basePath = configService.getDownloadBasePath();
                  String commentsFilePath = basePath + "/" + folderDate + "/" + sanitizeFilename(category) + 
                                           "/comments/" + sanitizeFilename(entity.getTitle()) + "_detailed_comments.txt";
                  
                  saveCommentsToTextFile(detailedInfo, comments, commentsFilePath);
                }
              }
              
              // 어워드 정보를 JSON으로 저장
              if (detailedInfo.containsKey("awards")) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> awards = (List<Map<String, Object>>) detailedInfo.get("awards");
                if (!awards.isEmpty()) {
                  try {
                    String awardsJson = objectMapper.writeValueAsString(awards);
                    entity.setAwardsJson(awardsJson);
                    System.out.println(String.format("✅ 어워드 JSON 저장 성공: %d개 어워드", awards.size()));
                  } catch (Exception jsonException) {
                    System.out.println("❌ 어워드 JSON 변환 실패: " + jsonException.getMessage());
                    // 실패해도 계속 진행
                  }
                }
              }
              
              try {
                postRepo.save(entity);
                System.out.println(String.format("✅ 상세 정보 수집 완료: %s (%d개 댓글, %d점)", 
                                                 entity.getTitle(), 
                                                 detailedInfo.containsKey("comments") ? 
                                                   ((List<?>) detailedInfo.get("comments")).size() : 0,
                                                 detailedInfo.getOrDefault("score", 0)));
              } catch (Exception saveException) {
                System.out.println("❌ 엔티티 저장 실패: " + entity.getTitle() + " - " + saveException.getMessage());
              }
            }
          }
        }
        
        // API 속도 제한은 RedditApiService 내부에서 자동 처리됨
        
      } catch (Exception e) {
        System.out.println("❌ 상세 정보 수집 실패: " + post.get("title") + " - " + e.getMessage());
      }
    }
  }

  // 댓글을 텍스트 파일로 저장
  private void saveCommentsToTextFile(Map<String, Object> postInfo, List<Map<String, Object>> comments, String filePath) {
    try {
      java.io.File file = new java.io.File(filePath);
      file.getParentFile().mkdirs();
      
      try (java.io.FileWriter writer = new java.io.FileWriter(file, java.nio.charset.StandardCharsets.UTF_8)) {
        writer.write("=== Reddit 게시물 댓글 및 평점 정보 ===\n");
        writer.write("생성일시: " + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "\n\n");
        
        // 게시물 기본 정보
        writer.write("📱 게시물: " + postInfo.getOrDefault("title", "") + "\n");
        writer.write("👤 작성자: " + postInfo.getOrDefault("author", "") + "\n");
        writer.write("📊 점수: " + postInfo.getOrDefault("score", "0") + "점\n");
        writer.write("👍 추천수: " + postInfo.getOrDefault("ups", "0") + "\n");
        writer.write("👎 반대수: " + postInfo.getOrDefault("downs", "0") + "\n");
        writer.write("📈 추천 비율: " + String.format("%.1f", ((Number) postInfo.getOrDefault("upvote_ratio", 0)).doubleValue() * 100) + "%\n");
        writer.write("💬 총 댓글 수: " + comments.size() + "개\n\n");
        
        // 어워드 정보
        if (postInfo.containsKey("awards")) {
          @SuppressWarnings("unchecked")
          List<Map<String, Object>> awards = (List<Map<String, Object>>) postInfo.get("awards");
          if (!awards.isEmpty()) {
            writer.write("🏆 받은 어워드:\n");
            for (Map<String, Object> award : awards) {
              writer.write("  - " + award.getOrDefault("name", "") + " x" + award.getOrDefault("count", "0") + "\n");
            }
            writer.write("\n");
          }
        }
        
        writer.write("💬 댓글 목록 (점수 순):\n");
        writer.write("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        
        // 점수 순으로 정렬하여 저장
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
                      @SuppressWarnings("unchecked")
                      List<Map<String, Object>> commentAwards = (List<Map<String, Object>>) comment.get("awards");
                      if (!commentAwards.isEmpty()) {
                        writer.write(" 🏆" + commentAwards.size() + "개 어워드");
                      }
                    }
                    
                    if ((Boolean) comment.getOrDefault("is_submitter", false)) {
                      writer.write(" [OP]");
                    }
                    
                    writer.write(")\n");
                    writer.write(indent + comment.getOrDefault("body", "") + "\n\n");
                    
                  } catch (Exception e) {
                    System.out.println("댓글 쓰기 중 오류: " + e.getMessage());
                  }
                });
        
        writer.write("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        writer.write("파일 생성 완료: " + LocalDate.now() + "\n");
      }
      
      System.out.println("✅ 댓글 텍스트 파일 저장 완료: " + filePath);
      
    } catch (Exception e) {
      System.out.println("❌ 댓글 텍스트 파일 저장 실패: " + filePath + " - " + e.getMessage());
    }
  }

  // 완전한 transcript 추출 (향상된 버전)
  private void processCompleteTranscriptionForCategory(String categoryPath, String category) {
    File downloadDir = new File(categoryPath + "downloaded/");
    File transcriptDir = new File(categoryPath + "transcripts/");
    
    if (!downloadDir.exists()) return;

    File[] videoFiles = downloadDir.listFiles((dir, name) -> name.endsWith(".mp4"));
    if (videoFiles != null) {
      for (File videoFile : videoFiles) {
        try {
          String transcript = sttService.transcribeAudio(videoFile.getAbsolutePath());
          if (transcript != null && !transcript.trim().isEmpty()) {
            // transcript 폴더에 저장
            String transcriptFileName = removeExtension(videoFile.getName()) + "_transcript.txt";
            String transcriptPath = transcriptDir.getAbsolutePath() + "/" + transcriptFileName;
            
            try (FileWriter writer = new FileWriter(transcriptPath)) {
              writer.write("=== 완전한 비디오 Transcript ===\n");
              writer.write("파일명: " + videoFile.getName() + "\n");
              writer.write("생성일: " + LocalDate.now() + "\n");
              writer.write("카테고리: " + category + "\n");
              writer.write("=================================\n\n");
              writer.write(transcript);
              
              System.out.println("✅ 완전한 transcript 저장: " + transcriptPath);
              
              // 데이터베이스 업데이트
              updateTranscriptPath(videoFile.getName(), transcriptPath);
            }
          } else {
            System.out.println("⚠️ Transcript 추출 실패: " + videoFile.getName());
          }
        } catch (Exception e) {
          System.out.println("❌ Transcript 처리 중 오류: " + videoFile.getName() + " - " + e.getMessage());
        }
      }
    }
  }


  // GPT 스크립트 자동 생성
  private void generateGptScriptsForCategory(String category, String folderDate) {
    List<RedditPostEntity> posts = postRepo.findByCategoryAndFolderDateOrderByScoreDesc(category, folderDate);
    
    for (RedditPostEntity post : posts) {
      try {
        if (post.getTranscriptPath() != null && new File(post.getTranscriptPath()).exists()) {
          // transcript 파일 읽기
          String transcript = Files.readString(Paths.get(post.getTranscriptPath()));
          
          // 댓글 파싱
          List<Map<String, String>> comments = new ArrayList<>();
          if (post.getCommentsJson() != null) {
            comments = objectMapper.readValue(post.getCommentsJson(), 
              objectMapper.getTypeFactory().constructCollectionType(List.class, 
                objectMapper.getTypeFactory().constructMapType(HashMap.class, String.class, String.class)));
          }
          
          // GPT 스크립트 생성
          String gptScript = gptService.generateScript(
            post.getTitle(), transcript, comments, post.getCategory()
          );
          
          if (gptScript != null && !gptScript.trim().isEmpty()) {
            // 데이터베이스에 저장
            post.setGptGeneratedScript(gptScript);
            postRepo.save(post);
            
            // 파일로도 저장
            String basePath = configService.getDownloadBasePath();
            String scriptPath = basePath + folderDate + "/" + sanitizeFilename(category) + 
              "/gpt_scripts/" + sanitizeFilename(post.getTitle()) + "_gpt_script.txt";
            
            try (FileWriter writer = new FileWriter(scriptPath)) {
              writer.write("=== GPT 생성 스크립트 ===\n");
              writer.write("제목: " + post.getTitle() + "\n");
              writer.write("카테고리: " + post.getCategory() + "\n");
              writer.write("Reddit 점수: " + post.getScore() + "\n");
              writer.write("댓글 수: " + post.getNumComments() + "\n");
              writer.write("생성일: " + LocalDate.now() + "\n");
              writer.write("==========================\n\n");
              writer.write(gptScript);
            }
            
            System.out.println("✅ GPT 스크립트 생성 완료: " + post.getTitle());
          }
        }
        
        Thread.sleep(2000); // GPT API 제한 준수
        
      } catch (Exception e) {
        System.out.println("❌ GPT 스크립트 생성 실패: " + post.getTitle() + " - " + e.getMessage());
      }
    }
  }

  // DaVinci Resolve 프로젝트 스크립트 생성
  private void generateDaVinciProjectScripts(String category, String folderDate, String categoryPath) {
    List<RedditPostEntity> posts = postRepo.findByCategoryAndFolderDateOrderByScoreDesc(category, folderDate);
    
    for (RedditPostEntity post : posts) {
      try {
        if (post.getDownloadPath() != null && post.getGptGeneratedScript() != null) {
          String transcript = "";
          if (post.getTranscriptPath() != null) {
            transcript = Files.readString(Paths.get(post.getTranscriptPath()));
          }
          
          String davinciScript = gptService.generateDaVinciResolveProjectScript(
            post.getDownloadPath(), transcript, post.getGptGeneratedScript()
          );
          
          if (davinciScript != null) {
            String scriptPath = categoryPath + "davinci_projects/" + 
              sanitizeFilename(post.getTitle()) + "_davinci_project.py";
            
            try (FileWriter writer = new FileWriter(scriptPath)) {
              writer.write(davinciScript);
            }
            
            System.out.println("✅ DaVinci 프로젝트 스크립트 생성: " + post.getTitle());
          }
        }
      } catch (Exception e) {
        System.out.println("❌ DaVinci 스크립트 생성 실패: " + post.getTitle() + " - " + e.getMessage());
      }
    }
  }

  // 폴더 추적 정보 업데이트
  private void updateFolderTrackingInfo(String basePath, String folderDate) throws IOException {
    Path datePath = Paths.get(basePath + folderDate);
    
    // 통계 수집
    Map<String, Object> stats = new HashMap<>();
    stats.put("date", folderDate);
    stats.put("total_videos", 0);
    stats.put("categories", new HashMap<String, Object>());
    
    File[] categoryDirs = datePath.toFile().listFiles(File::isDirectory);
    if (categoryDirs != null) {
      int totalVideos = 0;
      Map<String, Object> categoryStats = new HashMap<>();
      
      for (File categoryDir : categoryDirs) {
        File downloadDir = new File(categoryDir, "downloaded");
        int videoCount = 0;
        
        if (downloadDir.exists()) {
          File[] videoFiles = downloadDir.listFiles((dir, name) -> name.endsWith(".mp4"));
          videoCount = videoFiles != null ? videoFiles.length : 0;
        }
        
        Map<String, Object> catStat = new HashMap<>();
        catStat.put("video_count", videoCount);
        catStat.put("transcript_count", countFiles(new File(categoryDir, "transcripts"), ".txt"));
        catStat.put("gpt_script_count", countFiles(new File(categoryDir, "gpt_scripts"), ".txt"));
        catStat.put("davinci_project_count", countFiles(new File(categoryDir, "davinci_projects"), ".py"));
        
        categoryStats.put(categoryDir.getName(), catStat);
        totalVideos += videoCount;
      }
      
      stats.put("total_videos", totalVideos);
      stats.put("categories", categoryStats);
    }
    
    // JSON 통계 파일 생성
    String statsJson = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(stats);
    Path statsFile = datePath.resolve("daily_stats.json");
    Files.write(statsFile, statsJson.getBytes());
    
    System.out.println("✅ 폴더 추적 정보 업데이트 완료: " + statsFile);
  }

  // 순차적 비디오 처리 메서드 (API 호출 과다 방지)
  private void processVideosSequentially(List<Map<String, String>> posts, String category, 
                                        String folderDate, String categoryPath, 
                                        AutomationTaskEntity task, int baseProgress) {
    int totalPosts = posts.size();
    int processedPosts = 0;
    
    System.out.println(String.format("🎯 [%s] 순차 처리 시작: %d개 동영상", category, totalPosts));
    
    for (Map<String, String> post : posts) {
      // 중지 확인
      if (stopRequested || Thread.currentThread().isInterrupted()) {
        System.out.println("⛔ 순차 처리 중지됨");
        return;
      }
      
      try {
        processedPosts++;
        int currentProgress = baseProgress + 5 + (processedPosts * 5 / totalPosts);
        
        String postTitle = post.get("title");
        String videoUrl = post.get("video_url");
        String postUrl = post.get("post_url");
        String sanitizedTitle = sanitizeFilename(postTitle);
        
        updateTaskProgress(task, currentProgress, 
          String.format("[%s] 처리 중 (%d/%d): %s", category, processedPosts, totalPosts, 
                       postTitle.length() > 30 ? postTitle.substring(0, 30) + "..." : postTitle));
        
        if (videoUrl != null && !videoUrl.isEmpty()) {
          // 1. 비디오 다운로드 (순차적으로 하나씩)
          System.out.println(String.format("📥 [%d/%d] 다운로드 시작: %s", processedPosts, totalPosts, postTitle));
          
          // 단일 비디오 다운로드를 위한 임시 리스트 생성
          List<Map<String, String>> singlePost = List.of(post);
          downloadService.downloadVideos(singlePost, categoryPath);

          String downloadPath = post.get("download_path");
          File downloadedFile = downloadPath != null ? new File(downloadPath) : null;

          if (downloadedFile == null || !downloadedFile.exists()) {
            downloadedFile = resolveDownloadedFile(categoryPath, postTitle);
            if (downloadedFile != null && downloadedFile.exists()) {
              downloadPath = downloadedFile.getAbsolutePath();
              post.put("download_path", downloadPath);
              post.put("download_file_name", downloadedFile.getName());
            }
          }

          if (downloadedFile != null && downloadedFile.exists()) {
            System.out.println(String.format("✅ [%d/%d] 다운로드 완료: %s", processedPosts, totalPosts, downloadPath));
            
            // 데이터베이스에 다운로드 경로 업데이트
            updateDownloadPath(postUrl, downloadPath);
            
            // 2. 비디오 처리 및 최적화 (순차적)
            System.out.println(String.format("🎬 [%d/%d] 비디오 처리 시작: %s", processedPosts, totalPosts, postTitle));
            String outputPath = categoryPath + "processed/" + sanitizedTitle + "_processed.mp4";
            videoService.editVideo(downloadPath, outputPath);
            
            // 3. STT (Speech-to-Text) 처리 (순차적)
            System.out.println(String.format("🎤 [%d/%d] 음성 인식 시작: %s", processedPosts, totalPosts, postTitle));
            String transcript = sttService.transcribeAudio(downloadPath);
            
            if (transcript != null && !transcript.trim().isEmpty()) {
              // transcript 파일 저장
              String transcriptFileName = sanitizeFilename(postTitle) + "_transcript.txt";
              String transcriptPath = categoryPath + "transcripts/" + transcriptFileName;
              
              try (FileWriter writer = new FileWriter(transcriptPath)) {
                writer.write("=== 동영상 Transcript ===\n");
                writer.write("파일명: " + new File(downloadPath).getName() + "\n");
                writer.write("제목: " + postTitle + "\n");
                writer.write("카테고리: " + category + "\n");
                writer.write("Reddit URL: " + postUrl + "\n");
                writer.write("생성일시: " + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "\n");
                writer.write("===========================\n\n");
                writer.write(transcript);
              }
              
              // 데이터베이스에 transcript 경로 업데이트
              updateTranscriptPath(new File(downloadPath).getName(), transcriptPath);
              
              System.out.println(String.format("✅ [%d/%d] 음성 인식 완료: %s", processedPosts, totalPosts, transcriptPath));
            }
            
            System.out.println(String.format("🎯 [%d/%d] 개별 처리 완료: %s", processedPosts, totalPosts, postTitle));
            
          } else {
            System.out.println(String.format("❌ [%d/%d] 다운로드 실패: %s", processedPosts, totalPosts, postTitle));
          }
        }
        
        // 각 동영상 처리 후 잠깐 대기 (시스템 부하 방지)
        Thread.sleep(3000);
        
      } catch (Exception e) {
        System.out.println(String.format("❌ [%d/%d] 처리 오류: %s - %s", 
                                        processedPosts, totalPosts, post.get("title"), e.getMessage()));
        e.printStackTrace();
      }
    }
    
    System.out.println(String.format("🎉 [%s] 순차 처리 완료: %d/%d개 성공", category, processedPosts, totalPosts));
  }
  
  // 다운로드 경로 업데이트
  private void updateDownloadPath(String postUrl, String downloadPath) {
    try {
      var postEntity = postRepo.findByPostUrl(postUrl);
      if (postEntity.isPresent()) {
        RedditPostEntity entity = postEntity.get();
        entity.setDownloadPath(downloadPath);
        // 비디오 파일 경로도 동시에 설정
        entity.setVideoPath(downloadPath);
        postRepo.save(entity);
      }
    } catch (Exception e) {
      System.out.println("❌ 다운로드 경로 업데이트 실패: " + e.getMessage());
    }
  }

  // 헬퍼 메서드들
  private void updateTranscriptPath(String videoFileName, String transcriptPath) {
    try {
      List<RedditPostEntity> posts = postRepo.findAll();
      for (RedditPostEntity post : posts) {
        if (post.getDownloadPath() != null && post.getDownloadPath().contains(videoFileName)) {
          post.setTranscriptPath(transcriptPath);
          postRepo.save(post);
          break;
        }
      }
    } catch (Exception e) {
      System.out.println("❌ Transcript 경로 업데이트 실패: " + e.getMessage());
    }
  }

  private File resolveDownloadedFile(String categoryPath, String postTitle) {
    File downloadDir = new File(categoryPath + "downloaded");
    if (!downloadDir.exists()) {
      return null;
    }

    String sanitizedTitle = sanitizeFilename(postTitle);
    File[] candidates = downloadDir.listFiles((dir, name) -> {
      if (!name.toLowerCase(Locale.ROOT).endsWith(".mp4")) return false;
      if (sanitizedTitle == null || sanitizedTitle.isEmpty()) return true;
      return name.contains(sanitizedTitle);
    });

    if (candidates == null || candidates.length == 0) {
      candidates = downloadDir.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".mp4"));
    }

    if (candidates == null || candidates.length == 0) {
      return null;
    }

    Arrays.sort(candidates, Comparator.comparingLong(File::lastModified).reversed());
    return candidates[0];
  }

  private int countFiles(File dir, String extension) {
    if (!dir.exists()) return 0;
    File[] files = dir.listFiles((d, name) -> name.endsWith(extension));
    return files != null ? files.length : 0;
  }

  private Integer parseIntSafe(String value) {
    try {
      return value != null ? Integer.parseInt(value) : null;
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private Double parseDoubleSafe(String value) {
    try {
      return value != null ? Double.parseDouble(value) : null;
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private AutomationTaskEntity createTask(String type, String description) {
    var task = new AutomationTaskEntity();
    task.setTaskType(type);
    task.setStatus("RUNNING");
    task.setProgress(0);
    task.setInputData(description);
    return taskRepo.save(task);
  }

  private void updateTaskProgress(AutomationTaskEntity task, int progress, String status) {
    task.setProgress(progress);
    task.setInputData(status);
    taskRepo.save(task);
  }

  private void completeTaskSuccess(AutomationTaskEntity task, String outputPath) {
    task.setStatus("COMPLETED");
    task.setProgress(100);
    task.setOutputPath(outputPath);
    taskRepo.save(task);
  }

  private void completeTaskWithError(AutomationTaskEntity task, String error) {
    task.setStatus("FAILED");
    task.setErrorMessage(error);
    taskRepo.save(task);
  }

  private String sanitizeFilename(String input) {
    if (input == null) return "untitled";
    return input.replaceAll("[^a-zA-Z0-9가-힣]", "_");
  }

  private String removeExtension(String filename) {
    int dotIndex = filename.lastIndexOf('.');
    return (dotIndex == -1) ? filename : filename.substring(0, dotIndex);
  }

  // 템플릿 기반 비디오 작업 생성
  private void generateTemplateBasedVideoJobs(String category, String folderDate) {
    try {
      List<RedditPostEntity> posts = postRepo.findByCategoryAndFolderDateOrderByScoreDesc(category, folderDate);
      
      // 카테고리별 기본 템플릿 매핑
      String ttsTemplate = getTtsTemplateForCategory(category);
      String videoTemplate = getVideoTemplateForCategory(category);
      
      int processedCount = 0;
      int maxProcessPerCategory = 5; // 카테고리당 최대 5개만 처리
      
      for (RedditPostEntity post : posts) {
        if (processedCount >= maxProcessPerCategory) break;
        
        // GPT 스크립트가 있고 다운로드된 비디오가 있는 경우만 처리
        if (post.getGptGeneratedScript() != null && 
            post.getDownloadPath() != null && 
            new File(post.getDownloadPath()).exists()) {
          
          try {
            // 비디오 작업 생성
            VideoJobEntity job = templateOrchestrationService.createJobFromRedditPost(
                post, 
                post.getGptGeneratedScript(), 
                ttsTemplate, 
                videoTemplate
            );
            
            System.out.println("템플릿 기반 비디오 작업 생성: " + job.getVideoId());
            processedCount++;
            
          } catch (Exception e) {
            System.err.println("비디오 작업 생성 실패 - " + post.getTitle() + ": " + e.getMessage());
          }
        }
      }
      
      System.out.println(String.format("카테고리 [%s] 템플릿 기반 작업 %d개 생성 완료", category, processedCount));
      
    } catch (Exception e) {
      System.err.println("템플릿 기반 비디오 작업 생성 실패: " + e.getMessage());
      e.printStackTrace();
    }
  }

  private String getTtsTemplateForCategory(String category) {
    // 카테고리별 Korean TTS 템플릿 매핑 (MeloTTS + OpenVoice V2)
    switch (category.toLowerCase()) {
      case "comedy":
      case "funny":
        return "openvoice_k_female_happy";  // OpenVoice V2 밝은 여성 목소리
      case "news":
      case "politics": 
        return "openvoice_k_male_calm";     // OpenVoice V2 전문적 남성 목소리
      case "documentary":
      case "educational":
        return "openvoice_k_female_calm";   // OpenVoice V2 차분한 여성 목소리
      case "gaming":
      case "technology":
        return "melo_ko_standard_f";        // MeloTTS 빠른 처리용 여성
      case "sports":
      case "entertainment":
        return "melo_ko_standard_m";        // MeloTTS 남성 목소리
      default:
        return "openvoice_k_female_calm";   // 기본값: OpenVoice V2 차분한 여성
    }
  }

  private String getVideoTemplateForCategory(String category) {
    // 카테고리별 비디오 템플릿 매핑
    switch (category.toLowerCase()) {
      case "comedy":
        return "youtube_shorts_comic";
      case "news":
        return "youtube_1080p_news";
      case "gaming":
        return "youtube_gaming_1080p";
      default:
        return "youtube_1080p_standard";
    }
  }

  // 새로운 메서드: 템플릿 자동화 실행
  @Async
  public CompletableFuture<Void> runTemplateBasedAutomation(String videoId, String scriptText, 
                                                            String ttsTemplate, String videoTemplate) {
    var task = createTask("TEMPLATE_AUTOMATION", "🎬 템플릿 기반 자동화 시작: " + videoId);
    
    try {
      updateTaskProgress(task, 10, "비디오 작업 생성 중...");
      
      // 임시 RedditPost 엔티티 생성 (템플릿 전용)
      RedditPostEntity tempPost = new RedditPostEntity();
      tempPost.setRedditId(videoId);
      tempPost.setTitle("Template Job: " + videoId);
      tempPost.setCategory("template");
      
      // 비디오 작업 생성
      VideoJobEntity job = templateOrchestrationService.createJobFromRedditPost(
          tempPost, scriptText, ttsTemplate, videoTemplate
      );
      
      updateTaskProgress(task, 30, "전체 파이프라인 실행 중...");
      
      // 전체 파이프라인 실행
      TemplateOrchestrationService.CompleteProcessResult result = templateOrchestrationService.processCompleteJob(job);
      
      if ("completed".equals(result.status) || "tts_only".equals(result.status)) {
        updateTaskProgress(task, 100, "완료");
        completeTaskSuccess(task, "템플릿 자동화 성공: " + result.ttsPath);
        System.out.println("템플릿 자동화 완료: " + videoId);
      } else {
        completeTaskWithError(task, "템플릿 자동화 실패: " + result.error);
      }
      
    } catch (Exception e) {
      e.printStackTrace();
      completeTaskWithError(task, "템플릿 자동화 오류: " + e.getMessage());
    }
    
    return CompletableFuture.completedFuture(null);
  }
}
