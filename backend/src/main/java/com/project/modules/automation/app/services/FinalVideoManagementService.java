package com.project.modules.automation.app.services;

import com.project.modules.automation.adapter.persistence.*;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.stream.Collectors;

@Service
public class FinalVideoManagementService {
  private final AutomationConfigService configService;
  private final RedditPostJpaRepository postRepo;
  private final ObjectMapper objectMapper = new ObjectMapper();

  public FinalVideoManagementService(AutomationConfigService configService, 
                                   RedditPostJpaRepository postRepo) {
    this.configService = configService;
    this.postRepo = postRepo;
  }

  public Map<String, Object> getFinalVideoLibrary(String filterDate, String filterCategory) {
    try {
      String basePath = configService.getConfig("download.base_path");
      String finalOutputDir = basePath + "/FINAL_VIDEOS";
      
      Map<String, Object> library = new HashMap<>();
      List<Map<String, Object>> allFinalVideos = new ArrayList<>();
      Map<String, Integer> dailyCounts = new HashMap<>();
      Map<String, Integer> categoryCounts = new HashMap<>();
      Map<String, Long> dailySizes = new HashMap<>();
      
      // FINAL_VIDEOS 폴더 스캔
      File finalDir = new File(finalOutputDir);
      if (finalDir.exists()) {
        File[] dateDirs = finalDir.listFiles(File::isDirectory);
        if (dateDirs != null) {
          for (File dateDir : dateDirs) {
            String date = dateDir.getName();
            if (!date.matches("\\d{8}")) continue;
            
            if (filterDate != null && !date.equals(filterDate)) continue;
            
            File[] videoFiles = dateDir.listFiles((dir, name) -> 
              name.endsWith(".mp4") || name.endsWith(".avi") || name.endsWith(".mov") || name.endsWith(".mkv"));
            
            if (videoFiles != null) {
              for (File videoFile : videoFiles) {
                String fileName = videoFile.getName();
                
                // 파일명에서 카테고리 추출 [Category] Title.mp4 형식
                String category = extractCategoryFromFileName(fileName);
                if (filterCategory != null && !category.equals(filterCategory)) continue;
                
                Map<String, Object> videoInfo = createFinalVideoInfo(videoFile, date, category);
                
                // 데이터베이스에서 원본 정보 찾기
                enhanceWithDatabaseInfo(videoInfo, fileName);
                
                allFinalVideos.add(videoInfo);
                
                // 통계 업데이트
                dailyCounts.merge(date, 1, Integer::sum);
                categoryCounts.merge(category, 1, Integer::sum);
                dailySizes.merge(date, videoFile.length(), Long::sum);
              }
            }
          }
        }
      }
      
      // 데이터베이스에서 완료된 비디오들도 추가 확인
      List<RedditPostEntity> completedPosts = postRepo.findAll().stream()
        .filter(post -> post.getEditingCompleted() && post.getFinalEditedPath() != null)
        .toList();
      
      for (RedditPostEntity post : completedPosts) {
        if (filterDate != null && !post.getFolderDate().equals(filterDate)) continue;
        if (filterCategory != null && !post.getCategory().equals(filterCategory)) continue;
        
        File finalFile = new File(post.getFinalEditedPath());
        if (finalFile.exists()) {
          // 이미 추가된 파일인지 확인
          boolean alreadyAdded = allFinalVideos.stream()
            .anyMatch(video -> video.get("filePath").equals(finalFile.getAbsolutePath()));
          
          if (!alreadyAdded) {
            Map<String, Object> videoInfo = createFinalVideoInfoFromPost(post, finalFile);
            allFinalVideos.add(videoInfo);
          }
        }
      }
      
      // 날짜 순으로 정렬 (최신순)
      allFinalVideos.sort((a, b) -> {
        String dateA = (String) a.get("date");
        String dateB = (String) b.get("date");
        return dateB.compareTo(dateA);
      });
      
      library.put("videos", allFinalVideos);
      library.put("totalCount", allFinalVideos.size());
      library.put("dailyCounts", dailyCounts);
      library.put("categoryCounts", categoryCounts);
      library.put("dailySizes", dailySizes);
      library.put("totalSizeGB", allFinalVideos.stream()
        .mapToLong(v -> (Long) v.getOrDefault("fileSize", 0L))
        .sum() / (1024.0 * 1024.0 * 1024.0));
      
      return library;
      
    } catch (Exception e) {
      Map<String, Object> errorResult = new HashMap<>();
      errorResult.put("error", "라이브러리 조회 실패: " + e.getMessage());
      return errorResult;
    }
  }

  public boolean organizeVideoLibrary() {
    try {
      String basePath = configService.getConfig("download.base_path");
      String finalOutputDir = basePath + "/FINAL_VIDEOS";
      
      // 날짜별/카테고리별 정리
      File finalDir = new File(finalOutputDir);
      if (!finalDir.exists()) return false;
      
      File[] dateDirs = finalDir.listFiles(File::isDirectory);
      if (dateDirs == null) return false;
      
      for (File dateDir : dateDirs) {
        organizeByCategory(dateDir);
        generateDailyReport(dateDir);
      }
      
      // 마스터 인덱스 생성
      generateMasterIndex(finalDir);
      
      return true;
      
    } catch (Exception e) {
      System.out.println("❌ 비디오 라이브러리 정리 실패: " + e.getMessage());
      return false;
    }
  }

  public Map<String, Object> exportVideoMetadata(List<Long> videoIds) {
    try {
      List<Map<String, Object>> exportData = new ArrayList<>();
      
      for (Long id : videoIds) {
        var post = postRepo.findById(id);
        if (post.isPresent()) {
          RedditPostEntity video = post.get();
          
          Map<String, Object> metadata = new HashMap<>();
          metadata.put("id", video.getId());
          metadata.put("title", video.getTitle());
          metadata.put("category", video.getCategory());
          metadata.put("subreddit", video.getSubreddit());
          metadata.put("author", video.getAuthor());
          metadata.put("score", video.getScore());
          metadata.put("numComments", video.getNumComments());
          metadata.put("upvoteRatio", video.getUpvoteRatio());
          metadata.put("videoDuration", video.getVideoDuration());
          metadata.put("folderDate", video.getFolderDate());
          metadata.put("originalPath", video.getDownloadPath());
          metadata.put("ttsEnhancedPath", video.getTtsEnhancedPath());
          metadata.put("finalEditedPath", video.getFinalEditedPath());
          metadata.put("transcriptPath", video.getTranscriptPath());
          metadata.put("subtitlePath", video.getSubtitlePath());
          metadata.put("processingStages", Arrays.asList(
            video.getHasVideo() ? "다운로드" : null,
            video.getTranscriptPath() != null ? "STT" : null,
            video.getTtsProcessed() ? "TTS" : null,
            video.getEditingCompleted() ? "편집완료" : null
          ).stream().filter(Objects::nonNull).collect(Collectors.toList()));
          
          exportData.add(metadata);
        }
      }
      
      // JSON 파일로 저장
      String exportPath = configService.getConfig("download.base_path") + 
        "/EXPORTS/video_metadata_" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + ".json";
      
      Files.createDirectories(Paths.get(exportPath).getParent());
      String jsonContent = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(exportData);
      Files.write(Paths.get(exportPath), jsonContent.getBytes());
      
      Map<String, Object> result = new HashMap<>();
      result.put("exportPath", exportPath);
      result.put("exportedCount", exportData.size());
      result.put("success", true);
      
      return result;
      
    } catch (Exception e) {
      Map<String, Object> errorResult = new HashMap<>();
      errorResult.put("success", false);
      errorResult.put("error", "메타데이터 내보내기 실패: " + e.getMessage());
      return errorResult;
    }
  }

  public boolean deleteCompletedVideos(List<Long> videoIds, boolean deleteSourceFiles) {
    try {
      for (Long id : videoIds) {
        var post = postRepo.findById(id);
        if (post.isPresent()) {
          RedditPostEntity video = post.get();
          
          if (deleteSourceFiles) {
            // 관련 파일들 삭제
            deleteFileIfExists(video.getDownloadPath());
            deleteFileIfExists(video.getTtsEnhancedPath());
            deleteFileIfExists(video.getFinalEditedPath());
            deleteFileIfExists(video.getTranscriptPath());
            deleteFileIfExists(video.getSubtitlePath());
          }
          
          // 데이터베이스에서 삭제
          postRepo.delete(video);
        }
      }
      
      return true;
      
    } catch (Exception e) {
      System.out.println("❌ 비디오 삭제 실패: " + e.getMessage());
      return false;
    }
  }

  private Map<String, Object> createFinalVideoInfo(File videoFile, String date, String category) {
    Map<String, Object> info = new HashMap<>();
    info.put("fileName", videoFile.getName());
    info.put("filePath", videoFile.getAbsolutePath());
    info.put("fileSize", videoFile.length());
    info.put("fileSizeMB", videoFile.length() / (1024.0 * 1024.0));
    info.put("date", date);
    info.put("category", category);
    info.put("lastModified", videoFile.lastModified());
    info.put("title", extractTitleFromFileName(videoFile.getName()));
    info.put("source", "filesystem");
    
    return info;
  }

  private Map<String, Object> createFinalVideoInfoFromPost(RedditPostEntity post, File finalFile) {
    Map<String, Object> info = new HashMap<>();
    info.put("id", post.getId());
    info.put("fileName", finalFile.getName());
    info.put("filePath", finalFile.getAbsolutePath());
    info.put("fileSize", finalFile.length());
    info.put("fileSizeMB", finalFile.length() / (1024.0 * 1024.0));
    info.put("date", post.getFolderDate());
    info.put("category", post.getCategory());
    info.put("title", post.getTitle());
    info.put("subreddit", post.getSubreddit());
    info.put("author", post.getAuthor());
    info.put("score", post.getScore());
    info.put("numComments", post.getNumComments());
    info.put("upvoteRatio", post.getUpvoteRatio());
    info.put("videoDuration", post.getVideoDuration());
    info.put("lastModified", finalFile.lastModified());
    info.put("source", "database");
    info.put("hasOriginal", post.getDownloadPath() != null);
    info.put("hasTtsVersion", post.getTtsEnhancedPath() != null);
    info.put("hasSubtitles", post.getSubtitlePath() != null);
    
    return info;
  }

  private void enhanceWithDatabaseInfo(Map<String, Object> videoInfo, String fileName) {
    try {
      String title = extractTitleFromFileName(fileName);
      String category = (String) videoInfo.get("category");
      String date = (String) videoInfo.get("date");
      
      // 제목과 카테고리, 날짜로 매칭 시도
      List<RedditPostEntity> candidates = postRepo.findByCategoryAndFolderDateOrderByScoreDesc(category, date);
      
      for (RedditPostEntity post : candidates) {
        if (post.getTitle() != null && 
            (post.getTitle().toLowerCase().contains(title.toLowerCase()) || 
             title.toLowerCase().contains(post.getTitle().toLowerCase()))) {
          
          videoInfo.put("id", post.getId());
          videoInfo.put("subreddit", post.getSubreddit());
          videoInfo.put("author", post.getAuthor());
          videoInfo.put("score", post.getScore());
          videoInfo.put("numComments", post.getNumComments());
          videoInfo.put("upvoteRatio", post.getUpvoteRatio());
          videoInfo.put("videoDuration", post.getVideoDuration());
          videoInfo.put("source", "enhanced");
          break;
        }
      }
    } catch (Exception e) {
      // 매칭 실패해도 계속 진행
    }
  }

  private String extractCategoryFromFileName(String fileName) {
    if (fileName.startsWith("[") && fileName.contains("]")) {
      return fileName.substring(1, fileName.indexOf("]"));
    }
    return "Others";
  }

  private String extractTitleFromFileName(String fileName) {
    if (fileName.startsWith("[") && fileName.contains("]")) {
      String titlePart = fileName.substring(fileName.indexOf("]") + 1);
      return titlePart.replaceAll("\\.[^.]+$", "").trim(); // 확장자 제거
    }
    return fileName.replaceAll("\\.[^.]+$", "");
  }

  private void organizeByCategory(File dateDir) throws IOException {
    // 각 날짜 폴더 내에서 카테고리별로 서브폴더 생성 및 정리
    Map<String, List<File>> categoryFiles = new HashMap<>();
    
    File[] videoFiles = dateDir.listFiles((dir, name) -> 
      name.endsWith(".mp4") || name.endsWith(".avi") || name.endsWith(".mov") || name.endsWith(".mkv"));
    
    if (videoFiles != null) {
      for (File videoFile : videoFiles) {
        String category = extractCategoryFromFileName(videoFile.getName());
        categoryFiles.computeIfAbsent(category, k -> new ArrayList<>()).add(videoFile);
      }
      
      // 카테고리별 폴더 생성 및 이동
      for (Map.Entry<String, List<File>> entry : categoryFiles.entrySet()) {
        String category = entry.getKey();
        File categoryDir = new File(dateDir, category);
        categoryDir.mkdirs();
        
        for (File videoFile : entry.getValue()) {
          File newLocation = new File(categoryDir, videoFile.getName());
          if (!newLocation.exists()) {
            Files.move(videoFile.toPath(), newLocation.toPath());
          }
        }
      }
    }
  }

  private void generateDailyReport(File dateDir) throws IOException {
    String reportPath = dateDir.getAbsolutePath() + "/daily_report.md";
    
    try (FileWriter writer = new FileWriter(reportPath)) {
      writer.write("# 일일 비디오 제작 리포트\n\n");
      writer.write("생성일: " + LocalDate.now() + "\n");
      writer.write("날짜: " + dateDir.getName() + "\n\n");
      
      // 카테고리별 통계
      File[] categoryDirs = dateDir.listFiles(File::isDirectory);
      if (categoryDirs != null) {
        writer.write("## 카테고리별 통계\n\n");
        
        int totalVideos = 0;
        long totalSize = 0;
        
        for (File categoryDir : categoryDirs) {
          File[] videos = categoryDir.listFiles((dir, name) -> 
            name.endsWith(".mp4") || name.endsWith(".avi") || name.endsWith(".mov") || name.endsWith(".mkv"));
          
          if (videos != null && videos.length > 0) {
            long categorySize = Arrays.stream(videos).mapToLong(File::length).sum();
            
            writer.write("### " + categoryDir.getName() + "\n");
            writer.write("- 비디오 수: " + videos.length + "개\n");
            writer.write("- 총 크기: " + String.format("%.2f MB", categorySize / (1024.0 * 1024.0)) + "\n");
            writer.write("- 평균 크기: " + String.format("%.2f MB", categorySize / (1024.0 * 1024.0 * videos.length)) + "\n\n");
            
            totalVideos += videos.length;
            totalSize += categorySize;
          }
        }
        
        writer.write("## 전체 요약\n\n");
        writer.write("- 총 비디오: " + totalVideos + "개\n");
        writer.write("- 총 크기: " + String.format("%.2f GB", totalSize / (1024.0 * 1024.0 * 1024.0)) + "\n");
        writer.write("- 평균 크기: " + String.format("%.2f MB", totalSize / (1024.0 * 1024.0 * totalVideos)) + "\n");
      }
    }
  }

  private void generateMasterIndex(File finalDir) throws IOException {
    String indexPath = finalDir.getAbsolutePath() + "/master_index.md";
    
    try (FileWriter writer = new FileWriter(indexPath)) {
      writer.write("# 마스터 비디오 인덱스\n\n");
      writer.write("생성일: " + LocalDate.now() + "\n\n");
      
      File[] dateDirs = finalDir.listFiles(File::isDirectory);
      if (dateDirs != null) {
        Arrays.sort(dateDirs, (a, b) -> b.getName().compareTo(a.getName())); // 최신순
        
        for (File dateDir : dateDirs) {
          String date = dateDir.getName();
          writer.write("## " + formatDate(date) + "\n\n");
          
          File[] categoryDirs = dateDir.listFiles(File::isDirectory);
          if (categoryDirs != null) {
            for (File categoryDir : categoryDirs) {
              File[] videos = categoryDir.listFiles((dir, name) -> 
                name.endsWith(".mp4") || name.endsWith(".avi") || name.endsWith(".mov") || name.endsWith(".mkv"));
              
              if (videos != null && videos.length > 0) {
                writer.write("### " + categoryDir.getName() + " (" + videos.length + "개)\n\n");
                
                for (File video : videos) {
                  writer.write("- [" + video.getName() + "](./" + date + "/" + 
                              categoryDir.getName() + "/" + video.getName() + ")\n");
                }
                writer.write("\n");
              }
            }
          }
        }
      }
    }
  }

  private void deleteFileIfExists(String filePath) {
    if (filePath != null) {
      File file = new File(filePath);
      if (file.exists()) {
        file.delete();
      }
    }
  }

  private String formatDate(String dateStr) {
    if (dateStr.length() == 8) {
      return dateStr.substring(0,4) + "년 " + 
             dateStr.substring(4,6) + "월 " + 
             dateStr.substring(6,8) + "일";
    }
    return dateStr;
  }
}