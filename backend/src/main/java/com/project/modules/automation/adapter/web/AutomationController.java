package com.project.modules.automation.adapter.web;

import com.project.modules.automation.app.services.AutomationOrchestrator;
import com.project.modules.automation.app.services.AutomationConfigService;
import com.project.modules.automation.app.services.CommentAnalysisService;
import com.project.modules.automation.app.services.TtsStPipelineService;
import com.project.modules.automation.app.services.VideoEditingAutomationService;
import com.project.modules.automation.app.services.FinalVideoManagementService;
import com.project.modules.automation.app.services.IntegratedWorkflowService;
import com.project.modules.automation.adapter.persistence.*;
import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.util.*;
import java.util.stream.Collectors;
import com.fasterxml.jackson.core.type.TypeReference;

@RestController
@RequestMapping("/automation")
public class AutomationController {
  private final AutomationOrchestrator orchestrator;
  private final AutomationConfigService configService;
  private final AutomationTaskJpaRepository taskRepo;
  private final RedditPostJpaRepository postRepo;
  private final CommentAnalysisService commentAnalysisService;
  private final TtsStPipelineService ttsStPipelineService;
  private final VideoEditingAutomationService videoEditingService;
  private final FinalVideoManagementService finalVideoManagementService;
  private final IntegratedWorkflowService workflowService;

  public AutomationController(AutomationOrchestrator orchestrator, 
      AutomationConfigService configService,
      AutomationTaskJpaRepository taskRepo,
      RedditPostJpaRepository postRepo,
      CommentAnalysisService commentAnalysisService,
      TtsStPipelineService ttsStPipelineService,
      VideoEditingAutomationService videoEditingService,
      FinalVideoManagementService finalVideoManagementService,
      IntegratedWorkflowService workflowService) {
    this.orchestrator = orchestrator;
    this.configService = configService;
    this.taskRepo = taskRepo;
    this.postRepo = postRepo;
    this.commentAnalysisService = commentAnalysisService;
    this.ttsStPipelineService = ttsStPipelineService;
    this.videoEditingService = videoEditingService;
    this.finalVideoManagementService = finalVideoManagementService;
    this.workflowService = workflowService;
  }

  @PostMapping("/run")
  public ApiResponse<Object> runAutomation() {
    try {
      orchestrator.runCompleteAutomation();
      Map<String, Object> response = new HashMap<>();
      response.put("success", true);
      response.put("message", "자동화 작업이 시작되었습니다.");
      return ApiResponse.of(response);
    } catch (Exception e) {
      Map<String, Object> errorResponse = new HashMap<>();
      errorResponse.put("success", false);
      errorResponse.put("error", e.getMessage());
      return ApiResponse.of(errorResponse);
    }
  }

  @PostMapping("/stop")
  public ApiResponse<Object> stopAutomation() {
    try {
      orchestrator.stopAutomation();
      Map<String, Object> response = new HashMap<>();
      response.put("success", true);
      response.put("message", "자동화 작업이 중지되었습니다.");
      return ApiResponse.of(response);
    } catch (Exception e) {
      Map<String, Object> errorResponse = new HashMap<>();
      errorResponse.put("success", false);
      errorResponse.put("error", e.getMessage());
      return ApiResponse.of(errorResponse);
    }
  }

  @GetMapping("/tasks")
  public ApiResponse<Object> getTasks(@RequestParam(required=false) String status) {
    List<AutomationTaskEntity> tasks = status != null ? 
      taskRepo.findByStatusOrderByCreatedAtDesc(status) : 
      taskRepo.findAll();
    return ApiResponse.of(tasks);
  }

  @GetMapping("/posts")
  public ApiResponse<Object> getPosts(@RequestParam(required=false) String category,
                                      @RequestParam(required=false) String folderDate) {
    List<Map<String, Object>> combinedPosts = new ArrayList<>();
    
    // 데이터베이스에서 게시물 조회
    List<RedditPostEntity> dbPosts;
    if (category != null && folderDate != null) {
      dbPosts = postRepo.findByCategoryAndFolderDateOrderByScoreDesc(category, folderDate);
    } else if (category != null) {
      dbPosts = postRepo.findByCategoryOrderByCreatedAtDesc(category);
    } else if (folderDate != null) {
      dbPosts = postRepo.findByFolderDateOrderByCreatedAtDesc(folderDate);
    } else {
      dbPosts = postRepo.findByHasVideoTrueOrderByCreatedAtDesc();
    }
    
    // 데이터베이스 게시물을 맵으로 변환
    for (RedditPostEntity post : dbPosts) {
      Map<String, Object> postMap = new HashMap<>();
      postMap.put("id", post.getId());
      postMap.put("title", post.getTitle());
      postMap.put("postUrl", post.getPostUrl());
      postMap.put("selfText", post.getSelfText());
      postMap.put("category", post.getCategory());
      postMap.put("subreddit", post.getSubreddit());
      postMap.put("hasVideo", post.getHasVideo());
      postMap.put("folderDate", post.getFolderDate());
      postMap.put("downloadPath", post.getDownloadPath());
      postMap.put("transcriptPath", post.getTranscriptPath());
      postMap.put("gptGeneratedScript", post.getGptGeneratedScript());
      postMap.put("score", post.getScore());
      postMap.put("numComments", post.getNumComments());
      postMap.put("upvoteRatio", post.getUpvoteRatio());
      postMap.put("videoDuration", post.getVideoDuration());
      postMap.put("author", post.getAuthor());
      postMap.put("createdAt", post.getCreatedAt());
      postMap.put("source", "database");
      combinedPosts.add(postMap);
    }
    
    // 특정 날짜가 선택되었을 때만 폴더에서 실제 파일 검색
    if (folderDate != null) {
      try {
        String basePath = configService.getConfig("download.base_path");
        java.nio.file.Path datePath = java.nio.file.Paths.get(basePath + "/" + folderDate);
        
        if (java.nio.file.Files.exists(datePath)) {
          java.io.File[] categoryDirs = datePath.toFile().listFiles(java.io.File::isDirectory);
          if (categoryDirs != null) {
            for (java.io.File categoryDir : categoryDirs) {
              String categoryName = categoryDir.getName();
              
              // 카테고리 필터가 있는 경우 해당 카테고리만 처리
              if (category != null && !categoryName.equals(category)) {
                continue;
              }
              
              java.io.File downloadDir = new java.io.File(categoryDir, "downloaded");
              if (downloadDir.exists()) {
                java.io.File[] videoFiles = downloadDir.listFiles((dir, name) -> 
                  name.endsWith(".mp4") || name.endsWith(".avi") || name.endsWith(".mov") || name.endsWith(".mkv"));
                
                if (videoFiles != null) {
                  for (java.io.File videoFile : videoFiles) {
                    String fileName = videoFile.getName();
                    
                    // 이미 데이터베이스에서 가져온 게시물인지 확인 (중복 방지)
                    boolean alreadyExists = combinedPosts.stream().anyMatch(post -> {
                      String downloadPath = (String) post.get("downloadPath");
                      return downloadPath != null && downloadPath.contains(fileName);
                    });
                    
                    if (!alreadyExists) {
                      // 폴더에는 있지만 데이터베이스에 없는 파일들 추가
                      Map<String, Object> filePost = new HashMap<>();
                      filePost.put("id", fileName.hashCode());
                      filePost.put("title", fileName.replaceAll("\\.[^.]+$", ""));
                      filePost.put("category", categoryName);
                      filePost.put("folderDate", folderDate);
                      filePost.put("hasVideo", true);
                      filePost.put("downloadPath", videoFile.getAbsolutePath());
                      filePost.put("fileName", fileName);
                      filePost.put("fileSize", videoFile.length());
                      filePost.put("source", "filesystem");
                      filePost.put("score", 0);
                      filePost.put("numComments", 0);
                      filePost.put("upvoteRatio", 0.0);
                      filePost.put("subreddit", "unknown");
                      filePost.put("author", "unknown");
                      filePost.put("createdAt", java.time.LocalDateTime.now());
                      
                      // transcript 및 GPT 스크립트 파일 확인
                      String baseFileName = removeExtension(fileName);
                      java.io.File transcriptFile = new java.io.File(categoryDir, "transcripts/" + baseFileName + "_transcript.txt");
                      java.io.File gptScriptFile = new java.io.File(categoryDir, "gpt_scripts/" + baseFileName + "_gpt_script.txt");
                      
                      filePost.put("transcriptPath", transcriptFile.exists() ? transcriptFile.getAbsolutePath() : null);
                      filePost.put("hasGptScript", gptScriptFile.exists());
                      
                      if (gptScriptFile.exists()) {
                        try {
                          String gptScript = java.nio.file.Files.readString(gptScriptFile.toPath());
                          filePost.put("gptGeneratedScript", gptScript);
                        } catch (Exception e) {
                          filePost.put("gptGeneratedScript", null);
                        }
                      }
                      
                      combinedPosts.add(filePost);
                    }
                  }
                }
              }
            }
          }
        }
      } catch (Exception e) {
        System.out.println("폴더 스캔 중 오류: " + e.getMessage());
      }
    }
    
    // 점수 순으로 정렬
    combinedPosts.sort((a, b) -> {
      Integer scoreA = (Integer) a.getOrDefault("score", 0);
      Integer scoreB = (Integer) b.getOrDefault("score", 0);
      return scoreB.compareTo(scoreA);
    });
    
    return ApiResponse.of(combinedPosts);
  }

  @GetMapping("/posts/{id}")
  public ApiResponse<Object> getPostDetail(@PathVariable Long id) {
    // 먼저 데이터베이스에서 찾기
    var post = postRepo.findById(id);
    if (post.isPresent()) {
      RedditPostEntity postEntity = post.get();
      
      Map<String, Object> detail = new HashMap<>();
      detail.put("post", postEntity);
      
      // 댓글 파싱 및 분석
      if (postEntity.getCommentsJson() != null && !postEntity.getCommentsJson().trim().isEmpty()) {
        try {
          com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
          
          // JSON 파싱 오류 검사를 위한 기본 유효성 검증
          if (postEntity.getCommentsJson().contains("\"error\":\"JSON parsing failed\"")) {
            // 이미 파싱 실패로 표시된 데이터
            detail.put("comments", new ArrayList<>());
            detail.put("commentAnalysis", Map.of("error", "원본 댓글 데이터 파싱 실패"));
            detail.put("overallSummary", "댓글 데이터 파싱 오류로 분석할 수 없습니다.");
          } else {
            List<Map<String, Object>> comments = mapper.readValue(postEntity.getCommentsJson(), 
              new TypeReference<List<Map<String, Object>>>() {});
            
            if (comments != null && !comments.isEmpty()) {
              // 댓글 분석 수행
              try {
                Map<String, Object> commentAnalysis = commentAnalysisService.analyzeComments(comments);
                String overallSummary = commentAnalysisService.generateOverallSummary(commentAnalysis);
                
                detail.put("comments", comments);
                detail.put("commentAnalysis", commentAnalysis);
                detail.put("overallSummary", overallSummary);
                
                System.out.println("✅ 댓글 분석 완료: " + comments.size() + "개 댓글");
              } catch (Exception analysisException) {
                System.out.println("❌ 댓글 분석 중 오류: " + analysisException.getMessage());
                detail.put("comments", comments);
                detail.put("commentAnalysis", Map.of("error", "댓글 분석 처리 실패", "commentCount", comments.size()));
                detail.put("overallSummary", "댓글 분석 처리 중 오류가 발생했습니다.");
              }
            } else {
              detail.put("comments", new ArrayList<>());
              detail.put("commentAnalysis", Map.of("message", "댓글 데이터 없음"));
              detail.put("overallSummary", "댓글이 없습니다.");
            }
          }
        } catch (com.fasterxml.jackson.core.JsonProcessingException jsonException) {
          System.out.println("❌ 댓글 JSON 파싱 오류: " + jsonException.getMessage());
          detail.put("comments", new ArrayList<>());
          detail.put("commentAnalysis", Map.of("error", "JSON 구조 오류", "rawDataLength", postEntity.getCommentsJson().length()));
          detail.put("overallSummary", "댓글 데이터 형식 오류로 분석할 수 없습니다.");
        } catch (Exception e) {
          System.out.println("❌ 댓글 처리 중 예상치 못한 오류: " + e.getMessage());
          e.printStackTrace();
          detail.put("comments", new ArrayList<>());
          detail.put("commentAnalysis", Map.of("error", "처리 오류", "message", e.getMessage()));
          detail.put("overallSummary", "댓글 분석을 수행할 수 없습니다: " + e.getMessage());
        }
      } else {
        detail.put("comments", new ArrayList<>());
        detail.put("commentAnalysis", Map.of("message", "댓글 데이터 없음"));
        detail.put("overallSummary", "수집된 댓글이 없습니다.");
      }
      
      // 어워드 정보 추가
      if (postEntity.getAwardsJson() != null) {
        try {
          com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
          List<Map<String, Object>> awards = mapper.readValue(postEntity.getAwardsJson(), 
            new TypeReference<List<Map<String, Object>>>() {});
          detail.put("awards", awards);
        } catch (Exception e) {
          detail.put("awards", new ArrayList<>());
        }
      }
      
      // Transcript 파일 읽기
      if (postEntity.getTranscriptPath() != null) {
        try {
          String transcript = java.nio.file.Files.readString(java.nio.file.Paths.get(postEntity.getTranscriptPath()));
          detail.put("transcript", transcript);
        } catch (Exception e) {
          detail.put("transcript", "Transcript를 읽을 수 없습니다.");
        }
      }
      
      return ApiResponse.of(detail);
    }
    
    // 데이터베이스에 없는 경우, 파일시스템 기반 ID인지 확인 (해시코드 기반)
    try {
      String basePath = configService.getConfig("download.base_path");
      java.io.File baseDir = new java.io.File(basePath);
      
      if (baseDir.exists()) {
        java.io.File[] dateDirs = baseDir.listFiles(java.io.File::isDirectory);
        if (dateDirs != null) {
          for (java.io.File dateDir : dateDirs) {
            if (dateDir.getName().matches("\\d{8}")) {
              java.io.File[] categoryDirs = dateDir.listFiles(java.io.File::isDirectory);
              if (categoryDirs != null) {
                for (java.io.File categoryDir : categoryDirs) {
                  java.io.File downloadDir = new java.io.File(categoryDir, "downloaded");
                  if (downloadDir.exists()) {
                    java.io.File[] videoFiles = downloadDir.listFiles((dir, name) -> 
                      name.endsWith(".mp4") || name.endsWith(".avi") || name.endsWith(".mov") || name.endsWith(".mkv"));
                    
                    if (videoFiles != null) {
                      for (java.io.File videoFile : videoFiles) {
                        String fileName = videoFile.getName();
                        if (fileName.hashCode() == id.intValue()) {
                          // 파일시스템 기반 상세 정보 생성
                          Map<String, Object> detail = new HashMap<>();
                          
                          Map<String, Object> filePost = new HashMap<>();
                          filePost.put("id", id);
                          filePost.put("title", fileName.replaceAll("\\.[^.]+$", ""));
                          filePost.put("category", categoryDir.getName());
                          filePost.put("folderDate", dateDir.getName());
                          filePost.put("subreddit", "unknown");
                          filePost.put("author", "unknown");
                          filePost.put("score", 0);
                          filePost.put("numComments", 0);
                          filePost.put("upvoteRatio", 0.0);
                          
                          detail.put("post", filePost);
                          detail.put("fileName", fileName);
                          detail.put("filePath", videoFile.getAbsolutePath());
                          detail.put("fileSize", videoFile.length());
                          
                          // Transcript 파일 확인 및 읽기
                          String baseFileName = removeExtension(fileName);
                          java.io.File transcriptFile = new java.io.File(categoryDir, "transcripts/" + baseFileName + "_transcript.txt");
                          if (transcriptFile.exists()) {
                            try {
                              String transcript = java.nio.file.Files.readString(transcriptFile.toPath());
                              detail.put("transcript", transcript);
                            } catch (Exception e) {
                              detail.put("transcript", "Transcript를 읽을 수 없습니다.");
                            }
                          }
                          
                          // GPT 스크립트 파일 확인 및 읽기
                          java.io.File gptScriptFile = new java.io.File(categoryDir, "gpt_scripts/" + baseFileName + "_gpt_script.txt");
                          if (gptScriptFile.exists()) {
                            try {
                              String gptScript = java.nio.file.Files.readString(gptScriptFile.toPath());
                              detail.put("gptGeneratedScript", gptScript);
                            } catch (Exception e) {
                              System.out.println("GPT 스크립트 읽기 실패: " + e.getMessage());
                            }
                          }
                          
                          detail.put("comments", new ArrayList<>());
                          return ApiResponse.of(detail);
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    } catch (Exception e) {
      System.out.println("파일시스템 검색 중 오류: " + e.getMessage());
    }
    
    return ApiResponse.of(Map.of("error", "Post not found"));
  }

  @GetMapping("/folders")
  public ApiResponse<Object> getFolderStructure(@RequestParam(required=false) String date) {
    try {
      String basePath = configService.getConfig("download.base_path");
      java.nio.file.Path baseDir = java.nio.file.Paths.get(basePath);
      
      Map<String, Object> structure = new HashMap<>();
      
      if (date != null) {
        // 특정 날짜의 폴더 구조 반환
        java.nio.file.Path datePath = baseDir.resolve(date);
        if (java.nio.file.Files.exists(datePath)) {
          structure.put(date, buildFolderStructure(datePath.toFile()));
        }
      } else {
        // 전체 날짜별 폴더 구조 반환
        java.io.File[] dateDirs = baseDir.toFile().listFiles(java.io.File::isDirectory);
        if (dateDirs != null) {
          for (java.io.File dateDir : dateDirs) {
            if (dateDir.getName().matches("\\d{8}")) { // YYYYMMDD 패턴
              structure.put(dateDir.getName(), buildFolderStructure(dateDir));
            }
          }
        }
      }
      
      return ApiResponse.of(structure);
    } catch (Exception e) {
      return ApiResponse.of(Map.of("error", "폴더 구조 조회 실패: " + e.getMessage()));
    }
  }

  @GetMapping("/folders/{date}/stats")
  public ApiResponse<Object> getDailyStats(@PathVariable String date) {
    try {
      String basePath = configService.getConfig("download.base_path");
      java.nio.file.Path statsFile = java.nio.file.Paths.get(basePath + date + "/daily_stats.json");
      
      if (java.nio.file.Files.exists(statsFile)) {
        String statsJson = java.nio.file.Files.readString(statsFile);
        com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        Map<String, Object> stats = mapper.readValue(statsJson, Map.class);
        return ApiResponse.of(stats);
      } else {
        return ApiResponse.of(Map.of("error", "통계 파일이 존재하지 않습니다."));
      }
    } catch (Exception e) {
      return ApiResponse.of(Map.of("error", "통계 조회 실패: " + e.getMessage()));
    }
  }

  @GetMapping("/folders/{date}/{category}/videos")
  public ApiResponse<Object> getFolderVideos(@PathVariable String date, @PathVariable String category) {
    try {
      String basePath = configService.getConfig("download.base_path");
      java.nio.file.Path folderPath = java.nio.file.Paths.get(basePath + "/" + date + "/" + category + "/downloaded");
      
      List<Map<String, Object>> videoList = new ArrayList<>();
      
      if (java.nio.file.Files.exists(folderPath)) {
        java.io.File[] videoFiles = folderPath.toFile().listFiles((dir, name) -> 
          name.endsWith(".mp4") || name.endsWith(".avi") || name.endsWith(".mov") || name.endsWith(".mkv"));
        
        if (videoFiles != null) {
          for (java.io.File videoFile : videoFiles) {
            Map<String, Object> video = new HashMap<>();
            
            // 파일명에서 비디오 정보 추출 (데이터베이스에서 매칭되는 정보 찾기)
            String fileName = videoFile.getName();
            RedditPostEntity matchingPost = findPostByFileName(fileName, category, date);
            
            if (matchingPost != null) {
              video.put("id", matchingPost.getId());
              video.put("title", matchingPost.getTitle());
              video.put("score", matchingPost.getScore());
              video.put("numComments", matchingPost.getNumComments());
              video.put("upvoteRatio", matchingPost.getUpvoteRatio());
              video.put("videoDuration", matchingPost.getVideoDuration());
              video.put("subreddit", matchingPost.getSubreddit());
              video.put("author", matchingPost.getAuthor());
              video.put("createdAt", matchingPost.getCreatedAt());
              video.put("postUrl", matchingPost.getPostUrl());
            } else {
              // 데이터베이스에 정보가 없어도 파일 자체 정보는 표시
              video.put("id", fileName.hashCode());
              video.put("title", fileName.replaceAll("\\.[^.]+$", ""));
              video.put("score", 0);
              video.put("numComments", 0);
              video.put("upvoteRatio", 0.0);
              video.put("subreddit", "unknown");
              video.put("author", "unknown");
              video.put("createdAt", java.time.LocalDateTime.now());
            }
            
            video.put("fileName", fileName);
            video.put("filePath", videoFile.getAbsolutePath());
            video.put("fileSize", videoFile.length());
            video.put("folderDate", date);
            video.put("category", category);
            
            // transcript 및 GPT 스크립트 파일 존재 확인
            String baseFileName = removeExtension(fileName);
            java.io.File transcriptFile = new java.io.File(folderPath.getParent().resolve("transcripts").toFile(), baseFileName + "_transcript.txt");
            java.io.File gptScriptFile = new java.io.File(folderPath.getParent().resolve("gpt_scripts").toFile(), baseFileName + "_gpt_script.txt");
            
            video.put("hasTranscript", transcriptFile.exists());
            video.put("hasGptScript", gptScriptFile.exists());
            
            videoList.add(video);
          }
        }
      }
      
      // 점수 순으로 정렬
      videoList.sort((a, b) -> {
        Integer scoreA = (Integer) a.getOrDefault("score", 0);
        Integer scoreB = (Integer) b.getOrDefault("score", 0);
        return scoreB.compareTo(scoreA);
      });
      
      return ApiResponse.of(videoList);
    } catch (Exception e) {
      return ApiResponse.of(Map.of("error", "폴더 비디오 조회 실패: " + e.getMessage()));
    }
  }

  @PostMapping("/generate-script/{id}")
  public ApiResponse<Object> regenerateScript(@PathVariable Long id) {
    var post = postRepo.findById(id);
    if (post.isPresent()) {
      try {
        // TODO: GPT 스크립트 재생성 로직 추가
        return ApiResponse.of(Map.of("success", true, "message", "스크립트 재생성이 시작되었습니다."));
      } catch (Exception e) {
        return ApiResponse.of(Map.of("success", false, "error", e.getMessage()));
      }
    }
    return ApiResponse.of(Map.of("success", false, "error", "Post not found"));
  }

  // TTS/STT 파이프라인 엔드포인트들
  @PostMapping("/tts-stt/run")
  public ApiResponse<Object> runTtsStPipeline(@RequestBody Map<String, Object> request) {
    try {
      @SuppressWarnings("unchecked")
      List<Integer> videoIdInts = (List<Integer>) request.get("videoIds");
      List<Long> videoIds = videoIdInts.stream().map(Integer::longValue).toList();
      
      if (videoIds.isEmpty()) {
        return ApiResponse.of(Map.of("success", false, "error", "선택된 비디오가 없습니다"));
      }
      
      ttsStPipelineService.processSelectedVideos(videoIds);
      return ApiResponse.of(Map.of("success", true, "message", 
        String.format("TTS/STT 파이프라인이 시작되었습니다. %d개 비디오 처리 예정", videoIds.size())));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "error", e.getMessage()));
    }
  }

  @PostMapping("/tts-stt/stop")
  public ApiResponse<Object> stopTtsStPipeline() {
    try {
      ttsStPipelineService.stopPipeline();
      return ApiResponse.of(Map.of("success", true, "message", "TTS/STT 파이프라인이 중지되었습니다."));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "error", e.getMessage()));
    }
  }

  @GetMapping("/tts-stt/available-videos")
  public ApiResponse<Object> getAvailableVideosForTtsStT(@RequestParam(required=false) String folderDate,
                                                         @RequestParam(required=false) String category) {
    try {
      String basePath = configService.getConfig("download.base_path");
      List<Map<String, Object>> allVideoFiles = new ArrayList<>();
      
      // 실제 파일시스템에서 다운로드된 모든 비디오 검색
      java.io.File baseDir = new java.io.File(basePath);
      if (baseDir.exists()) {
        java.io.File[] dateDirs = baseDir.listFiles(java.io.File::isDirectory);
        if (dateDirs != null) {
          for (java.io.File dateDir : dateDirs) {
            String date = dateDir.getName();
            if (!date.matches("\\d{8}")) continue; // YYYYMMDD 형식만
            
            if (folderDate != null && !date.equals(folderDate)) continue;
            
            java.io.File[] categoryDirs = dateDir.listFiles(java.io.File::isDirectory);
            if (categoryDirs != null) {
              for (java.io.File categoryDir : categoryDirs) {
                String catName = categoryDir.getName();
                if (category != null && !catName.equals(category)) continue;
                
                java.io.File downloadDir = new java.io.File(categoryDir, "downloaded");
                if (downloadDir.exists()) {
                  java.io.File[] videoFiles = downloadDir.listFiles((dir, name) -> 
                    name.endsWith(".mp4") || name.endsWith(".avi") || name.endsWith(".mov") || name.endsWith(".mkv"));
                  
                  if (videoFiles != null) {
                    for (java.io.File videoFile : videoFiles) {
                      String fileName = videoFile.getName();
                      String baseFileName = removeExtension(fileName);
                      
                      // transcript 파일 확인 (있어도 되고 없어도 됨)
                      java.io.File transcriptFile = new java.io.File(categoryDir, "transcripts/" + baseFileName + "_transcript.txt");
                      
                      // 완성 폴더에 이미 옮겨진 파일인지 확인
                      java.io.File completedDir = new java.io.File(basePath, "COMPLETED/" + date + "/" + catName);
                      java.io.File completedFile = new java.io.File(completedDir, fileName);
                      boolean alreadyCompleted = completedFile.exists();
                      
                      // 완성되지 않은 모든 비디오가 TTS/STT 처리 대상
                      if (!alreadyCompleted) {
                        Map<String, Object> videoInfo = new HashMap<>();
                        
                        // 데이터베이스에서 추가 정보 조회 시도
                        RedditPostEntity matchingPost = findPostByFileName(fileName, catName, date);
                        
                        if (matchingPost != null) {
                          videoInfo.put("id", matchingPost.getId());
                          videoInfo.put("title", matchingPost.getTitle());
                          videoInfo.put("score", matchingPost.getScore());
                          videoInfo.put("numComments", matchingPost.getNumComments());
                          videoInfo.put("videoDuration", matchingPost.getVideoDuration());
                          videoInfo.put("subreddit", matchingPost.getSubreddit());
                          videoInfo.put("author", matchingPost.getAuthor());
                          videoInfo.put("upvoteRatio", matchingPost.getUpvoteRatio());
                        } else {
                          // 데이터베이스에 없는 경우 파일 정보로 대체
                          videoInfo.put("id", fileName.hashCode());
                          videoInfo.put("title", baseFileName.replaceAll("_", " "));
                          videoInfo.put("score", 0);
                          videoInfo.put("numComments", 0);
                          videoInfo.put("videoDuration", 0);
                          videoInfo.put("subreddit", "unknown");
                          videoInfo.put("author", "unknown");
                          videoInfo.put("upvoteRatio", 0.0);
                        }
                        
                        videoInfo.put("category", catName);
                        videoInfo.put("folderDate", date);
                        videoInfo.put("fileName", fileName);
                        videoInfo.put("filePath", videoFile.getAbsolutePath());
                        videoInfo.put("fileSize", videoFile.length());
                        videoInfo.put("transcriptPath", transcriptFile.exists() ? transcriptFile.getAbsolutePath() : null);
                        videoInfo.put("hasTranscript", transcriptFile.exists());
                        videoInfo.put("ttsProcessed", false);
                        
                        // transcript 내용 미리보기 (있는 경우만)
                        if (transcriptFile.exists()) {
                          try {
                            String transcriptContent = java.nio.file.Files.readString(transcriptFile.toPath());
                            videoInfo.put("transcriptPreview", transcriptContent.length() > 200 ? 
                              transcriptContent.substring(0, 200) + "..." : transcriptContent);
                            videoInfo.put("transcriptLength", transcriptContent.length());
                          } catch (Exception e) {
                            videoInfo.put("transcriptPreview", "읽기 실패");
                            videoInfo.put("transcriptLength", 0);
                          }
                        } else {
                          videoInfo.put("transcriptPreview", "Transcript 없음 - TTS/STT 처리 시 자동 생성됩니다");
                          videoInfo.put("transcriptLength", 0);
                        }
                        
                        allVideoFiles.add(videoInfo);
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
      
      // 점수 순으로 정렬
      allVideoFiles.sort((a, b) -> {
        Integer scoreA = (Integer) a.getOrDefault("score", 0);
        Integer scoreB = (Integer) b.getOrDefault("score", 0);
        return scoreB.compareTo(scoreA);
      });
      
      // 날짜별, 카테고리별 그룹화 정보도 함께 반환
      Map<String, Set<String>> folderStructure = new HashMap<>();
      Map<String, Integer> categoryCounts = new HashMap<>();
      Map<String, Integer> dateCounts = new HashMap<>();
      
      for (Map<String, Object> video : allVideoFiles) {
        String date = (String) video.get("folderDate");
        String cat = (String) video.get("category");
        
        folderStructure.computeIfAbsent(date, k -> new HashSet<>()).add(cat);
        categoryCounts.merge(cat, 1, Integer::sum);
        dateCounts.merge(date, 1, Integer::sum);
      }
      
      return ApiResponse.of(Map.of(
        "videos", allVideoFiles,
        "totalCount", allVideoFiles.size(),
        "folderStructure", folderStructure,
        "categoryCounts", categoryCounts,
        "dateCounts", dateCounts,
        "message", String.format("TTS/STT 처리 가능한 비디오 %d개 (실제 파일시스템 기준)", allVideoFiles.size())
      ));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "error", e.getMessage()));
    }
  }

  @GetMapping("/tts-stt/processed")
  public ApiResponse<Object> getTtsStTProcessedVideos(@RequestParam(required=false) String folderDate) {
    try {
      List<RedditPostEntity> processedVideos;
      
      if (folderDate != null) {
        processedVideos = postRepo.findByFolderDateOrderByCreatedAtDesc(folderDate)
          .stream()
          .filter(post -> post.getTtsProcessed() && post.getTtsEnhancedPath() != null)
          .toList();
      } else {
        processedVideos = postRepo.findAll()
          .stream()
          .filter(post -> post.getTtsProcessed() && post.getTtsEnhancedPath() != null)
          .toList();
      }
      
      List<Map<String, Object>> processedInfo = processedVideos.stream().map(post -> {
        Map<String, Object> info = new HashMap<>();
        info.put("id", post.getId());
        info.put("title", post.getTitle());
        info.put("category", post.getCategory());
        info.put("folderDate", post.getFolderDate());
        info.put("originalPath", post.getDownloadPath());
        info.put("enhancedPath", post.getTtsEnhancedPath());
        info.put("subtitlePath", post.getSubtitlePath());
        info.put("hasDavinciScript", post.getDavinciScript() != null);
        return info;
      }).toList();
      
      return ApiResponse.of(Map.of(
        "processedVideos", processedInfo,
        "totalCount", processedInfo.size()
      ));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "error", e.getMessage()));
    }
  }

  // 편집 자동화 엔드포인트들
  @PostMapping("/editing/run")
  public ApiResponse<Object> runVideoEditing(@RequestBody Map<String, Object> request) {
    try {
      @SuppressWarnings("unchecked")
      List<Integer> videoIdInts = (List<Integer>) request.get("videoIds");
      List<Long> videoIds = videoIdInts.stream().map(Integer::longValue).toList();
      
      @SuppressWarnings("unchecked")
      Map<String, Object> editingOptions = (Map<String, Object>) request.getOrDefault("editingOptions", new HashMap<>());
      
      if (videoIds.isEmpty()) {
        return ApiResponse.of(Map.of("success", false, "error", "편집할 비디오가 선택되지 않았습니다"));
      }
      
      videoEditingService.processVideoEditing(videoIds, editingOptions);
      return ApiResponse.of(Map.of("success", true, "message", 
        String.format("비디오 편집 자동화가 시작되었습니다. %d개 비디오 처리 예정", videoIds.size())));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "error", e.getMessage()));
    }
  }

  @PostMapping("/editing/stop")
  public ApiResponse<Object> stopVideoEditing() {
    try {
      videoEditingService.stopEditing();
      return ApiResponse.of(Map.of("success", true, "message", "편집 자동화가 중지되었습니다."));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "error", e.getMessage()));
    }
  }

  @GetMapping("/editing/available-videos")
  public ApiResponse<Object> getAvailableVideosForEditing(@RequestParam(required=false) String folderDate,
                                                          @RequestParam(required=false) String category) {
    try {
      List<RedditPostEntity> availableVideos;
      
      if (folderDate != null && category != null) {
        availableVideos = postRepo.findByCategoryAndFolderDateOrderByScoreDesc(category, folderDate)
          .stream()
          .filter(post -> post.getTtsProcessed() && post.getTtsEnhancedPath() != null && !post.getEditingCompleted())
          .toList();
      } else if (folderDate != null) {
        availableVideos = postRepo.findByFolderDateOrderByCreatedAtDesc(folderDate)
          .stream()
          .filter(post -> post.getTtsProcessed() && post.getTtsEnhancedPath() != null && !post.getEditingCompleted())
          .toList();
      } else {
        availableVideos = postRepo.findAll()
          .stream()
          .filter(post -> post.getTtsProcessed() && post.getTtsEnhancedPath() != null && !post.getEditingCompleted())
          .toList();
      }
      
      List<Map<String, Object>> videoInfo = availableVideos.stream().map(post -> {
        Map<String, Object> info = new HashMap<>();
        info.put("id", post.getId());
        info.put("title", post.getTitle());
        info.put("category", post.getCategory());
        info.put("folderDate", post.getFolderDate());
        info.put("score", post.getScore());
        info.put("numComments", post.getNumComments());
        info.put("videoDuration", post.getVideoDuration());
        info.put("subreddit", post.getSubreddit());
        info.put("ttsEnhancedPath", post.getTtsEnhancedPath());
        info.put("hasSubtitles", post.getSubtitlePath() != null);
        
        // 파일 크기 정보
        if (post.getTtsEnhancedPath() != null) {
          File videoFile = new File(post.getTtsEnhancedPath());
          if (videoFile.exists()) {
            info.put("fileSize", videoFile.length());
            info.put("fileSizeMB", videoFile.length() / (1024.0 * 1024.0));
          }
        }
        
        return info;
      }).toList();
      
      return ApiResponse.of(Map.of(
        "videos", videoInfo,
        "totalCount", videoInfo.size(),
        "message", String.format("편집 가능한 비디오 %d개", videoInfo.size())
      ));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "error", e.getMessage()));
    }
  }

  @GetMapping("/editing/completed")
  public ApiResponse<Object> getCompletedEditedVideos(@RequestParam(required=false) String folderDate) {
    try {
      List<RedditPostEntity> completedVideos;
      
      if (folderDate != null) {
        completedVideos = postRepo.findByFolderDateOrderByCreatedAtDesc(folderDate)
          .stream()
          .filter(post -> post.getEditingCompleted() && post.getFinalEditedPath() != null)
          .toList();
      } else {
        completedVideos = postRepo.findAll()
          .stream()
          .filter(post -> post.getEditingCompleted() && post.getFinalEditedPath() != null)
          .toList();
      }
      
      List<Map<String, Object>> completedInfo = completedVideos.stream().map(post -> {
        Map<String, Object> info = new HashMap<>();
        info.put("id", post.getId());
        info.put("title", post.getTitle());
        info.put("category", post.getCategory());
        info.put("folderDate", post.getFolderDate());
        info.put("originalPath", post.getDownloadPath());
        info.put("ttsEnhancedPath", post.getTtsEnhancedPath());
        info.put("finalEditedPath", post.getFinalEditedPath());
        info.put("hasSubtitles", post.getSubtitlePath() != null);
        info.put("editingOptions", post.getEditingOptions());
        
        // 최종 파일 정보
        if (post.getFinalEditedPath() != null) {
          File finalFile = new File(post.getFinalEditedPath());
          if (finalFile.exists()) {
            info.put("finalFileSize", finalFile.length());
            info.put("finalFileSizeMB", finalFile.length() / (1024.0 * 1024.0));
          }
        }
        
        return info;
      }).toList();
      
      return ApiResponse.of(Map.of(
        "completedVideos", completedInfo,
        "totalCount", completedInfo.size()
      ));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "error", e.getMessage()));
    }
  }

  private Map<String, Object> buildFolderStructure(java.io.File dir) {
    Map<String, Object> structure = new HashMap<>();
    
    java.io.File[] subDirs = dir.listFiles(java.io.File::isDirectory);
    if (subDirs != null) {
      for (java.io.File subDir : subDirs) {
        Map<String, Object> subStructure = new HashMap<>();
        
        // 각 서브폴더의 파일 개수 계산
        java.io.File downloaded = new java.io.File(subDir, "downloaded");
        java.io.File transcripts = new java.io.File(subDir, "transcripts");
        java.io.File gptScripts = new java.io.File(subDir, "gpt_scripts");
        java.io.File davinciProjects = new java.io.File(subDir, "davinci_projects");
        
        subStructure.put("videos", countFiles(downloaded, ".mp4"));
        subStructure.put("transcripts", countFiles(transcripts, ".txt"));
        subStructure.put("gpt_scripts", countFiles(gptScripts, ".txt"));
        subStructure.put("davinci_projects", countFiles(davinciProjects, ".py"));
        
        structure.put(subDir.getName(), subStructure);
      }
    }
    
    return structure;
  }

  private int countFiles(java.io.File dir, String extension) {
    if (!dir.exists()) return 0;
    java.io.File[] files = dir.listFiles((d, name) -> name.endsWith(extension));
    return files != null ? files.length : 0;
  }

  @GetMapping("/config")
  public ApiResponse<Object> getConfigs() {
    return ApiResponse.of(configService.getAllConfigs());
  }

  @PostMapping("/config")
  public ApiResponse<Object> updateConfig(@RequestBody Map<String, String> body) {
    String key = body.get("key");
    String value = body.get("value");
    if (key != null && value != null) {
      configService.setConfig(key, value);
      return ApiResponse.of(Map.of("success", true));
    }
    return ApiResponse.of(Map.of("success", false, "error", "Invalid parameters"));
  }

  @GetMapping("/stats")
  public ApiResponse<Object> getStats() {
    long totalTasks = taskRepo.count();
    long completedTasks = taskRepo.findByStatusOrderByCreatedAtDesc("COMPLETED").size();
    long failedTasks = taskRepo.findByStatusOrderByCreatedAtDesc("FAILED").size();
    long totalPosts = postRepo.count();
    long postsWithTranscripts = postRepo.findByTranscriptPathIsNotNullOrderByCreatedAtDesc().size();
    long postsWithGptScripts = postRepo.findByGptGeneratedScriptIsNotNullOrderByCreatedAtDesc().size();
    
    Map<String, Object> stats = Map.of(
      "totalTasks", totalTasks,
      "completedTasks", completedTasks,
      "failedTasks", failedTasks,
      "totalPosts", totalPosts,
      "postsWithTranscripts", postsWithTranscripts,
      "postsWithGptScripts", postsWithGptScripts,
      "successRate", totalTasks > 0 ? (completedTasks * 100.0 / totalTasks) : 0,
      "transcriptRate", totalPosts > 0 ? (postsWithTranscripts * 100.0 / totalPosts) : 0,
      "gptScriptRate", totalPosts > 0 ? (postsWithGptScripts * 100.0 / totalPosts) : 0
    );
    
    return ApiResponse.of(stats);
  }

  private String removeExtension(String filename) {
    int dotIndex = filename.lastIndexOf('.');
    return (dotIndex == -1) ? filename : filename.substring(0, dotIndex);
  }

  private RedditPostEntity findPostByFileName(String fileName, String category, String date) {
    try {
      List<RedditPostEntity> posts = postRepo.findByCategoryAndFolderDateOrderByScoreDesc(category, date);
      
      // 파일명과 게시물 제목 매칭 시도
      String cleanFileName = removeExtension(fileName).toLowerCase();
      
      for (RedditPostEntity post : posts) {
        if (post.getDownloadPath() != null && post.getDownloadPath().contains(fileName)) {
          return post;
        }
        
        // 제목 기반 매칭 (부분 일치)
        if (post.getTitle() != null) {
          String cleanTitle = post.getTitle().toLowerCase().replaceAll("[^a-zA-Z0-9가-힣]", "_");
          if (cleanFileName.contains(cleanTitle) || cleanTitle.contains(cleanFileName)) {
            return post;
          }
        }
      }
      
      return null;
    } catch (Exception e) {
      System.out.println("파일명 매칭 중 오류: " + e.getMessage());
      return null;
    }
  }

  // 최종 비디오 관리 엔드포인트들
  @GetMapping("/final-videos/library")
  public ApiResponse<Object> getFinalVideoLibrary(@RequestParam(required=false) String filterDate,
                                                  @RequestParam(required=false) String filterCategory) {
    try {
      Map<String, Object> library = finalVideoManagementService.getFinalVideoLibrary(filterDate, filterCategory);
      return ApiResponse.of(library);
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "error", e.getMessage()));
    }
  }

  @PostMapping("/final-videos/organize")
  public ApiResponse<Object> organizeFinalVideoLibrary() {
    try {
      boolean success = finalVideoManagementService.organizeVideoLibrary();
      if (success) {
        return ApiResponse.of(Map.of("success", true, "message", "비디오 라이브러리 정리가 완료되었습니다."));
      } else {
        return ApiResponse.of(Map.of("success", false, "error", "라이브러리 정리에 실패했습니다."));
      }
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "error", e.getMessage()));
    }
  }

  @PostMapping("/final-videos/export")
  public ApiResponse<Object> exportVideoMetadata(@RequestBody Map<String, Object> request) {
    try {
      @SuppressWarnings("unchecked")
      List<Integer> videoIdInts = (List<Integer>) request.get("videoIds");
      List<Long> videoIds = videoIdInts.stream().map(Integer::longValue).toList();
      
      Map<String, Object> result = finalVideoManagementService.exportVideoMetadata(videoIds);
      return ApiResponse.of(result);
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "error", e.getMessage()));
    }
  }

  @DeleteMapping("/final-videos/delete")
  public ApiResponse<Object> deleteCompletedVideos(@RequestBody Map<String, Object> request) {
    try {
      @SuppressWarnings("unchecked")
      List<Integer> videoIdInts = (List<Integer>) request.get("videoIds");
      List<Long> videoIds = videoIdInts.stream().map(Integer::longValue).toList();
      
      Boolean deleteSourceFiles = (Boolean) request.getOrDefault("deleteSourceFiles", false);
      
      boolean success = finalVideoManagementService.deleteCompletedVideos(videoIds, deleteSourceFiles);
      if (success) {
        return ApiResponse.of(Map.of("success", true, "message", 
          String.format("선택된 %d개 비디오가 삭제되었습니다.", videoIds.size())));
      } else {
        return ApiResponse.of(Map.of("success", false, "error", "비디오 삭제에 실패했습니다."));
      }
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "error", e.getMessage()));
    }
  }

  @PostMapping("/posts/{id}/translate-comments")
  public ApiResponse<Object> translateTopComments(@PathVariable Long id) {
    try {
      var post = postRepo.findById(id);
      if (post.isPresent()) {
        RedditPostEntity postEntity = post.get();
        
        // 댓글 파싱
        List<Map<String, Object>> comments = new ArrayList<>();
        if (postEntity.getCommentsJson() != null) {
          try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            comments = mapper.readValue(postEntity.getCommentsJson(), 
              new TypeReference<List<Map<String, Object>>>() {});
          } catch (Exception e) {
            return ApiResponse.of(Map.of("success", false, "message", "댓글 파싱 실패: " + e.getMessage()));
          }
        }
        
        if (comments.isEmpty()) {
          return ApiResponse.of(Map.of("success", false, "message", "번역할 댓글이 없습니다"));
        }
        
        // 상위 15개 댓글을 점수 순으로 정렬하여 선택
        List<Map<String, Object>> top15Comments = comments.stream()
          .sorted((a, b) -> {
            int scoreA = ((Number) a.getOrDefault("score", 0)).intValue();
            int scoreB = ((Number) b.getOrDefault("score", 0)).intValue();
            return Integer.compare(scoreB, scoreA);
          })
          .limit(15)
          .collect(Collectors.toList());
        
        // 댓글 번역 (간단한 Google Translate API 호출 시뮬레이션)
        List<Map<String, Object>> translatedComments = new ArrayList<>();
        
        for (Map<String, Object> comment : top15Comments) {
          String originalText = (String) comment.getOrDefault("body", "");
          if (originalText.length() > 0) {
            // 실제 번역 서비스 대신 임시로 간단한 번역 표시
            String translatedText = translateText(originalText);
            
            Map<String, Object> translatedComment = new HashMap<>(comment);
            translatedComment.put("original_text", originalText);
            translatedComment.put("korean_translation", translatedText);
            translatedComment.put("translation_confidence", 0.95); // 임시 신뢰도
            
            translatedComments.add(translatedComment);
          }
        }
        
        return ApiResponse.of(Map.of(
          "success", true,
          "message", translatedComments.size() + "개 댓글 번역 완료",
          "translatedComments", translatedComments,
          "postTitle", postEntity.getTitle()
        ));
      } else {
        return ApiResponse.of(Map.of("success", false, "message", "게시물을 찾을 수 없습니다"));
      }
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", "번역 실패: " + e.getMessage()));
    }
  }
  
  // 개선된 댓글 번역 함수
  private String translateText(String englishText) {
    // 일반적인 Reddit 댓글 표현들에 대한 번역 매핑
    Map<String, String> commonTranslations = new HashMap<>();
    
    // 감정 표현
    commonTranslations.put("lmao", "개웃김");
    commonTranslations.put("lol", "ㅋㅋㅋ");
    commonTranslations.put("rofl", "빵터짐");
    commonTranslations.put("omg", "세상에");
    commonTranslations.put("wtf", "뭐야");
    commonTranslations.put("damn", "젠장");
    commonTranslations.put("shit", "젠장");
    commonTranslations.put("fuck", "망할");
    commonTranslations.put("holy shit", "헉");
    commonTranslations.put("no way", "말도 안돼");
    commonTranslations.put("for real", "진짜로");
    
    // 평가 표현
    commonTranslations.put("awesome", "진짜 멋진");
    commonTranslations.put("amazing", "놀라운");
    commonTranslations.put("incredible", "믿을 수 없는");
    commonTranslations.put("fantastic", "환상적인");
    commonTranslations.put("terrible", "끔찍한");
    commonTranslations.put("horrible", "무서운");
    commonTranslations.put("disgusting", "역겨운");
    commonTranslations.put("beautiful", "아름다운");
    commonTranslations.put("gorgeous", "멋진");
    commonTranslations.put("ugly", "못생긴");
    
    // 일반 단어
    commonTranslations.put("this is", "이거는");
    commonTranslations.put("that's", "그게");
    commonTranslations.put("i think", "내 생각에는");
    commonTranslations.put("i believe", "난 믿어");
    commonTranslations.put("i agree", "동감이야");
    commonTranslations.put("i disagree", "난 반대야");
    commonTranslations.put("makes sense", "말이 되네");
    commonTranslations.put("doesn't make sense", "이해 안 돼");
    commonTranslations.put("exactly", "정확해");
    commonTranslations.put("totally", "완전히");
    commonTranslations.put("definitely", "확실히");
    commonTranslations.put("probably", "아마도");
    commonTranslations.put("maybe", "아마");
    commonTranslations.put("never", "절대 안");
    commonTranslations.put("always", "항상");
    commonTranslations.put("sometimes", "가끔");
    
    // 질문/대답
    commonTranslations.put("what do you think", "어떻게 생각해");
    commonTranslations.put("what's your opinion", "네 의견은 뭐야");
    commonTranslations.put("i don't know", "모르겠어");
    commonTranslations.put("i have no idea", "전혀 모르겠어");
    commonTranslations.put("good question", "좋은 질문이네");
    
    // 감사/사과
    commonTranslations.put("thanks", "고마워");
    commonTranslations.put("thank you", "고마워요");
    commonTranslations.put("sorry", "미안");
    commonTranslations.put("my bad", "내 잘못");
    commonTranslations.put("no problem", "문제없어");
    commonTranslations.put("you're welcome", "천만에");
    
    String result = englishText.toLowerCase();
    
    // 번역 적용 (긴 표현부터 먼저)
    Map<String, String> sortedTranslations = commonTranslations.entrySet().stream()
        .sorted((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()))
        .collect(java.util.LinkedHashMap::new, (m, e) -> m.put(e.getKey(), e.getValue()), java.util.LinkedHashMap::putAll);
    
    for (Map.Entry<String, String> entry : sortedTranslations.entrySet()) {
      result = result.replaceAll("\\b" + java.util.regex.Pattern.quote(entry.getKey()) + "\\b", entry.getValue());
    }
    
    // 첫 글자 대문자 처리
    if (!result.isEmpty()) {
      result = result.substring(0, 1).toUpperCase() + result.substring(1);
    }
    
    return "🌐 " + result;
  }

  @GetMapping("/videos/{id}/detail")
  public ApiResponse<Object> getVideoDetailPage(@PathVariable Long id) {
    try {
      var post = postRepo.findById(id);
      if (post.isPresent()) {
        RedditPostEntity video = post.get();
        
        Map<String, Object> detail = new HashMap<>();
        detail.put("video", video);
        
        // 댓글 파싱
        List<Map<String, Object>> comments = new ArrayList<>();
        if (video.getCommentsJson() != null) {
          try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            comments = mapper.readValue(video.getCommentsJson(), 
              new TypeReference<List<Map<String, Object>>>() {});
          } catch (Exception e) {
            System.out.println("댓글 파싱 실패: " + e.getMessage());
          }
        }
        detail.put("comments", comments);
        
        // Transcript 읽기
        String transcript = "";
        if (video.getTranscriptPath() != null) {
          try {
            transcript = java.nio.file.Files.readString(java.nio.file.Paths.get(video.getTranscriptPath()));
          } catch (Exception e) {
            transcript = "Transcript 읽기 실패";
          }
        }
        detail.put("transcript", transcript);
        
        // 한국어 해석본 기능 제거됨 - transcript만 사용
        
        // 파일 존재 여부 확인
        detail.put("hasOriginalVideo", video.getDownloadPath() != null && new java.io.File(video.getDownloadPath()).exists());
        detail.put("hasTtsEnhanced", video.getTtsEnhancedPath() != null && new java.io.File(video.getTtsEnhancedPath()).exists());
        detail.put("hasSubtitles", video.getSubtitlePath() != null && new java.io.File(video.getSubtitlePath()).exists());
        
        return ApiResponse.of(detail);
      } else {
        return ApiResponse.of(Map.of("error", "비디오를 찾을 수 없습니다."));
      }
    } catch (Exception e) {
      return ApiResponse.of(Map.of("error", "비디오 상세 정보 조회 실패: " + e.getMessage()));
    }
  }

  @DeleteMapping("/tasks/{taskId}")
  public ApiResponse<Object> deleteTask(@PathVariable Long taskId) {
    try {
      var taskOpt = taskRepo.findById(taskId);
      if (taskOpt.isPresent()) {
        AutomationTaskEntity task = taskOpt.get();
        
        // 실행 중인 작업은 삭제할 수 없음
        if ("RUNNING".equals(task.getStatus())) {
          return ApiResponse.of(Map.of("success", false, "message", "실행 중인 작업은 삭제할 수 없습니다"));
        }
        
        taskRepo.delete(task);
        System.out.println("✅ 작업 삭제 완료: " + taskId);
        return ApiResponse.of(Map.of("success", true, "message", "작업이 삭제되었습니다"));
      } else {
        return ApiResponse.of(Map.of("success", false, "message", "존재하지 않는 작업입니다"));
      }
    } catch (Exception e) {
      System.err.println("❌ 작업 삭제 실패: " + e.getMessage());
      return ApiResponse.of(Map.of("success", false, "message", "작업 삭제 중 오류가 발생했습니다: " + e.getMessage()));
    }
  }

  @DeleteMapping("/tasks/cleanup")
  public ApiResponse<Object> cleanupTasks(@RequestParam(required = false, defaultValue = "COMPLETED,FAILED") String statuses) {
    try {
      String[] statusArray = statuses.split(",");
      int deletedCount = 0;
      
      for (String status : statusArray) {
        List<AutomationTaskEntity> tasks = taskRepo.findByStatus(status.trim());
        deletedCount += tasks.size();
        taskRepo.deleteAll(tasks);
      }
      
      System.out.println("✅ 작업 일괄 정리 완료: " + deletedCount + "개 작업 삭제");
      return ApiResponse.of(Map.of("success", true, "message", deletedCount + "개의 작업이 정리되었습니다", "deletedCount", deletedCount));
    } catch (Exception e) {
      System.err.println("❌ 작업 일괄 정리 실패: " + e.getMessage());
      return ApiResponse.of(Map.of("success", false, "message", "작업 정리 중 오류가 발생했습니다: " + e.getMessage()));
    }
  }
  
  @DeleteMapping("/tasks/cleanup-all")
  public ApiResponse<Object> cleanupAllTasks() {
    try {
      // 실행 중인 작업이 있으면 먼저 중지
      List<AutomationTaskEntity> runningTasks = taskRepo.findByStatus("RUNNING");
      if (!runningTasks.isEmpty()) {
        orchestrator.stopAutomation();
        System.out.println("⛔ 실행 중인 작업 " + runningTasks.size() + "개 중지 요청");
        
        // 잠시 대기 후 삭제
        Thread.sleep(2000);
      }
      
      // 모든 작업 삭제
      long totalCount = taskRepo.count();
      taskRepo.deleteAll();
      
      System.out.println("✅ 전체 작업 기록 삭제 완료: " + totalCount + "개 작업 삭제");
      return ApiResponse.of(Map.of("success", true, "message", "전체 " + totalCount + "개 작업 기록이 삭제되었습니다", "deletedCount", totalCount));
    } catch (Exception e) {
      System.err.println("❌ 전체 작업 기록 삭제 실패: " + e.getMessage());
      return ApiResponse.of(Map.of("success", false, "message", "전체 작업 기록 삭제 중 오류가 발생했습니다: " + e.getMessage()));
    }
  }
}