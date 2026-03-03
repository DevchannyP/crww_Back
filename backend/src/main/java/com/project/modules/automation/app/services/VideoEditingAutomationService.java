package com.project.modules.automation.app.services;

import com.project.modules.automation.adapter.persistence.*;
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
public class VideoEditingAutomationService {
  private final AutomationConfigService configService;
  private final AutomationTaskJpaRepository taskRepo;
  private final RedditPostJpaRepository postRepo;
  private final DaVinciResolveService resolveService;
  private final ObjectMapper objectMapper = new ObjectMapper();
  
  private volatile boolean stopRequested = false;

  public VideoEditingAutomationService(AutomationConfigService configService, 
                                      AutomationTaskJpaRepository taskRepo, 
                                      RedditPostJpaRepository postRepo,
                                      DaVinciResolveService resolveService) {
    this.configService = configService;
    this.taskRepo = taskRepo;
    this.postRepo = postRepo;
    this.resolveService = resolveService;
  }

  @Async
  public CompletableFuture<Void> processVideoEditing(List<Long> videoIds, Map<String, Object> editingOptions) {
    stopRequested = false;
    
    var task = createTask("VIDEO_EDITING_AUTOMATION", "🎬 비디오 편집 자동화 시작 - FFmpeg 고급 처리");
    
    try {
      updateTaskProgress(task, 5, "🔧 FFmpeg 편집 환경 설정 중...");
      initializeEditingEnvironment();

      if (stopRequested) {
        completeTaskWithError(task, "❌ 사용자에 의해 중지됨");
        return CompletableFuture.completedFuture(null);
      }

      updateTaskProgress(task, 10, "📹 편집 대상 비디오 로드 중...");
      List<RedditPostEntity> selectedVideos = loadSelectedVideos(videoIds);
      
      if (selectedVideos.isEmpty()) {
        completeTaskWithError(task, "❌ 편집할 비디오가 없습니다");
        return CompletableFuture.completedFuture(null);
      }

      int totalVideos = selectedVideos.size();
      int processedCount = 0;
      
      for (RedditPostEntity video : selectedVideos) {
        if (stopRequested) {
          completeTaskWithError(task, "❌ 사용자에 의해 중지됨");
          return CompletableFuture.completedFuture(null);
        }
        
        processedCount++;
        int baseProgress = 20 + (processedCount - 1) * 70 / totalVideos;
        
        updateTaskProgress(task, baseProgress, 
          String.format("🎬 [%d/%d] 편집 중: %s", processedCount, totalVideos, 
                       video.getTitle().length() > 30 ? video.getTitle().substring(0, 30) + "..." : video.getTitle()));
        
        processIndividualVideoEditing(video, editingOptions, task, baseProgress);
      }
      
      updateTaskProgress(task, 95, "📦 최종 출력 파일 정리 중...");
      organizeFinalOutputs(selectedVideos);

      // Optional: Generate DaVinci Resolve script if requested
      if (editingOptions != null && Boolean.TRUE.equals(editingOptions.getOrDefault("resolveExport", Boolean.FALSE))) {
        try {
          updateTaskProgress(task, 97, "🧩 DaVinci Resolve 스크립트 생성 중...");
          RedditPostEntity first = selectedVideos.get(0);
          String title = first.getTitle() != null ? first.getTitle() : "Auto";
          String category = first.getCategory() != null ? first.getCategory() : "default";
          String templateDsl = resolveService.createDefaultTemplateDsl(title, category);
          DaVinciResolveService.ResolveProjectData pd = new DaVinciResolveService.ResolveProjectData();
          pd.setTitle(title);
          pd.setCategory(category);
          pd.setVideoPath(first.getFinalEditedPath() != null ? first.getFinalEditedPath() : first.getDownloadPath());
          pd.setSubtitlePath(first.getTranscriptPath());
          resolveService.generateResolveScript(templateDsl, pd, task.getId());
        } catch (Exception ignore) { /* non-fatal */ }
      }
      
      updateTaskProgress(task, 100, "완료");
      completeTaskSuccess(task, String.format("편집 자동화 완료 - %d개 비디오 처리됨", totalVideos));

    } catch (Exception e) {
      e.printStackTrace();
      completeTaskWithError(task, "오류 발생: " + e.getMessage());
    }

    return CompletableFuture.completedFuture(null);
  }

  private void initializeEditingEnvironment() throws IOException {
    String basePath = configService.getConfig("download.base_path");
    Path editingPath = Paths.get(basePath, "video_editing");
    Files.createDirectories(editingPath);
    
    // FFmpeg 스크립트 템플릿 생성
    createFFmpegTemplates(editingPath);
    
    System.out.println("✅ 비디오 편집 환경 초기화 완료");
  }

  private void createFFmpegTemplates(Path editingPath) throws IOException {
    // 고급 FFmpeg 편집 스크립트
    String editingScript = """
#!/bin/bash
# 고급 비디오 편집 자동화 스크립트

INPUT_VIDEO="$1"
TTS_AUDIO="$2"
OUTPUT_VIDEO="$3"
SUBTITLE_FILE="$4"

echo "🎬 고급 비디오 편집 시작..."

# 1. 비디오 정보 추출
VIDEO_DURATION=$(ffprobe -v quiet -show_entries format=duration -of csv=p=0 "$INPUT_VIDEO")
VIDEO_WIDTH=$(ffprobe -v quiet -show_entries stream=width -of csv=p=0 "$INPUT_VIDEO")
VIDEO_HEIGHT=$(ffprobe -v quiet -show_entries stream=height -of csv=p=0 "$INPUT_VIDEO")

echo "📊 비디오 정보: ${VIDEO_WIDTH}x${VIDEO_HEIGHT}, ${VIDEO_DURATION}초"

# 2. 오디오 덕킹 처리 (원본 오디오 + TTS 내레이션)
echo "🎵 오디오 믹싱 및 덕킹 처리..."
ffmpeg -i "$INPUT_VIDEO" -i "$TTS_AUDIO" -filter_complex "\\
[0:a]volume=0.3[bg]; \\
[1:a]volume=0.8[narration]; \\
[bg][narration]amix=inputs=2:duration=longest[audio_mixed]" \\
-map 0:v -map "[audio_mixed]" -c:v libx264 -c:a aac \\
-b:v 2000k -b:a 192k -preset medium \\
temp_audio_mixed.mp4

# 3. 자막 추가 (스타일링 포함)
echo "📝 자막 추가 및 스타일링..."
ffmpeg -i temp_audio_mixed.mp4 -vf "\\
subtitles='$SUBTITLE_FILE':force_style='FontName=Arial,FontSize=24,PrimaryColour=&Hffffff,OutlineColour=&H000000,BackColour=&H000000,Bold=1,Outline=2,Shadow=1'" \\
-c:a copy "$OUTPUT_VIDEO"

# 4. 임시 파일 정리
rm -f temp_audio_mixed.mp4

echo "✅ 편집 완료: $OUTPUT_VIDEO"
""";

    Files.write(editingPath.resolve("advanced_edit.sh"), editingScript.getBytes());
    
    // 인트로/아웃트로 템플릿
    String introTemplate = """
#!/bin/bash
# 인트로/아웃트로 추가 스크립트

MAIN_VIDEO="$1"
OUTPUT_VIDEO="$2"
TITLE="$3"
CATEGORY="$4"

echo "🎭 인트로/아웃트로 생성 중..."

# 1. 인트로 생성 (3초)
ffmpeg -f lavfi -i color=c=black:size=1920x1080:d=3 -vf "\\
drawtext=text='$TITLE':fontcolor=white:fontsize=48:x=(w-text_w)/2:y=(h-text_h)/2-50,\\
drawtext=text='Category: $CATEGORY':fontcolor=yellow:fontsize=24:x=(w-text_w)/2:y=(h-text_h)/2+50" \\
-c:v libx264 -pix_fmt yuv420p intro.mp4

# 2. 아웃트로 생성 (2초)
ffmpeg -f lavfi -i color=c=darkblue:size=1920x1080:d=2 -vf "\\
drawtext=text='Thanks for watching!':fontcolor=white:fontsize=36:x=(w-text_w)/2:y=(h-text_h)/2-25,\\
drawtext=text='Subscribe for more content':fontcolor=lightblue:fontsize=24:x=(w-text_w)/2:y=(h-text_h)/2+25" \\
-c:v libx264 -pix_fmt yuv420p outro.mp4

# 3. 모든 영상 결합
echo "file 'intro.mp4'" > filelist.txt
echo "file '$MAIN_VIDEO'" >> filelist.txt  
echo "file 'outro.mp4'" >> filelist.txt

ffmpeg -f concat -safe 0 -i filelist.txt -c copy "$OUTPUT_VIDEO"

# 4. 임시 파일 정리
rm -f intro.mp4 outro.mp4 filelist.txt

echo "✅ 인트로/아웃트로 추가 완료"
""";

    Files.write(editingPath.resolve("add_intro_outro.sh"), introTemplate.getBytes());
    
    System.out.println("✅ FFmpeg 편집 템플릿 생성 완료");
  }

  private List<RedditPostEntity> loadSelectedVideos(List<Long> videoIds) {
    List<RedditPostEntity> videos = new ArrayList<>();
    for (Long id : videoIds) {
      var video = postRepo.findById(id);
      if (video.isPresent() && video.get().getTtsEnhancedPath() != null) {
        videos.add(video.get());
      }
    }
    return videos;
  }

  private void processIndividualVideoEditing(RedditPostEntity video, Map<String, Object> editingOptions, 
                                           AutomationTaskEntity task, int baseProgress) {
    try {
      String basePath = configService.getConfig("download.base_path");
      String categoryPath = basePath + "/" + video.getFolderDate() + "/" + video.getCategory() + "/";
      
      updateTaskProgress(task, baseProgress + 2, "🎨 비디오 효과 적용 중...");
      
      // TTS 향상 비디오 경로
      String ttsEnhancedPath = video.getTtsEnhancedPath();
      if (ttsEnhancedPath == null || !new File(ttsEnhancedPath).exists()) {
        System.out.println("❌ TTS 향상 비디오가 없습니다: " + video.getTitle());
        return;
      }
      
      // 편집 옵션 파싱
      boolean addIntroOutro = (Boolean) editingOptions.getOrDefault("addIntroOutro", false);
      boolean enhanceAudio = (Boolean) editingOptions.getOrDefault("enhanceAudio", true);
      boolean addTransitions = (Boolean) editingOptions.getOrDefault("addTransitions", false);
      String outputQuality = (String) editingOptions.getOrDefault("quality", "high");
      
      // 최종 편집 출력 경로
      String finalEditedPath = categoryPath + "final_edited/" + 
        sanitizeFilename(video.getTitle()) + "_final_edited.mp4";
      Files.createDirectories(Paths.get(finalEditedPath).getParent());
      
      updateTaskProgress(task, baseProgress + 5, "🎵 고급 오디오 처리 중...");
      
      if (enhanceAudio) {
        // 오디오 향상 처리
        String audioEnhancedPath = enhanceAudio(ttsEnhancedPath, categoryPath);
        ttsEnhancedPath = audioEnhancedPath; // 향상된 오디오 버전 사용
      }
      
      updateTaskProgress(task, baseProgress + 10, "🎬 최종 편집 처리 중...");
      
      if (addIntroOutro) {
        // 인트로/아웃트로 추가
        addIntroOutro(ttsEnhancedPath, finalEditedPath, video.getTitle(), video.getCategory());
      } else {
        // 기본 편집만 적용
        applyBasicEditing(ttsEnhancedPath, finalEditedPath, outputQuality);
      }
      
      updateTaskProgress(task, baseProgress + 13, "📊 메타데이터 추가 중...");
      
      // 메타데이터 추가
      addMetadata(finalEditedPath, video);
      
      // 데이터베이스 업데이트
      video.setFinalEditedPath(finalEditedPath);
      video.setEditingCompleted(true);
      postRepo.save(video);
      
      updateTaskProgress(task, baseProgress + 15, "✅ 편집 완료");
      System.out.println("✅ 편집 완료: " + video.getTitle());
      
    } catch (Exception e) {
      System.out.println("❌ 편집 실패: " + video.getTitle() + " - " + e.getMessage());
      e.printStackTrace();
    }
  }

  private String enhanceAudio(String videoPath, String categoryPath) throws IOException, InterruptedException {
    String enhancedPath = categoryPath + "audio_enhanced/" + 
      new File(videoPath).getName().replaceAll("\\.", "_enhanced.");
    Files.createDirectories(Paths.get(enhancedPath).getParent());
    
    // FFmpeg로 오디오 향상 (노이즈 리덕션, 정규화, EQ)
    ProcessBuilder pb = new ProcessBuilder(
      "ffmpeg", "-i", videoPath,
      "-af", "highpass=f=80,lowpass=f=8000,compand,dynaudnorm=f=75:g=25:p=0.95",
      "-c:v", "copy", "-c:a", "aac", "-b:a", "192k",
      "-y", enhancedPath
    );
    
    Process process = pb.start();
    int exitCode = process.waitFor();
    
    if (exitCode == 0) {
      System.out.println("✅ 오디오 향상 완료: " + enhancedPath);
      return enhancedPath;
    } else {
      throw new IOException("오디오 향상 실패, 종료 코드: " + exitCode);
    }
  }

  private void addIntroOutro(String inputPath, String outputPath, String title, String category) 
      throws IOException, InterruptedException {
    
    String tempDir = new File(outputPath).getParent() + "/temp/";
    Files.createDirectories(Paths.get(tempDir));
    
    ProcessBuilder pb = new ProcessBuilder(
      "bash", 
      configService.getConfig("download.base_path") + "/video_editing/add_intro_outro.sh",
      inputPath, outputPath, title, category
    );
    pb.directory(new File(tempDir));
    
    Process process = pb.start();
    int exitCode = process.waitFor();
    
    if (exitCode != 0) {
      throw new IOException("인트로/아웃트로 추가 실패, 종료 코드: " + exitCode);
    }
    
    // 임시 디렉토리 정리
    deleteDirectory(new File(tempDir));
  }

  private void applyBasicEditing(String inputPath, String outputPath, String quality) 
      throws IOException, InterruptedException {
    
    String preset, bitrate;
    switch (quality.toLowerCase()) {
      case "high":
        preset = "slow";
        bitrate = "3000k";
        break;
      case "medium":
        preset = "medium";
        bitrate = "2000k";
        break;
      case "low":
        preset = "fast";
        bitrate = "1000k";
        break;
      default:
        preset = "medium";
        bitrate = "2000k";
    }
    
    ProcessBuilder pb = new ProcessBuilder(
      "ffmpeg", "-i", inputPath,
      "-c:v", "libx264", "-preset", preset, "-b:v", bitrate,
      "-c:a", "aac", "-b:a", "192k",
      "-movflags", "+faststart", // 웹 최적화
      "-y", outputPath
    );
    
    Process process = pb.start();
    int exitCode = process.waitFor();
    
    if (exitCode != 0) {
      throw new IOException("기본 편집 실패, 종료 코드: " + exitCode);
    }
  }

  private void addMetadata(String videoPath, RedditPostEntity video) throws IOException, InterruptedException {
    // 임시 메타데이터 파일 생성
    String metadataFile = videoPath + "_metadata.txt";
    
    try (FileWriter writer = new FileWriter(metadataFile)) {
      writer.write(";FFMETADATA1\n");
      writer.write("title=" + video.getTitle() + "\n");
      writer.write("artist=Reddit Automation\n");
      writer.write("album=" + video.getCategory() + "\n");
      writer.write("genre=Educational\n");
      writer.write("comment=Generated from r/" + video.getSubreddit() + "\n");
      writer.write("date=" + LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE) + "\n");
    }
    
    // 메타데이터 적용
    String tempOutput = videoPath + "_with_metadata.mp4";
    ProcessBuilder pb = new ProcessBuilder(
      "ffmpeg", "-i", videoPath, "-i", metadataFile,
      "-map_metadata", "1", "-codec", "copy",
      "-y", tempOutput
    );
    
    Process process = pb.start();
    int exitCode = process.waitFor();
    
    if (exitCode == 0) {
      // 원본 파일을 메타데이터가 추가된 파일로 교체
      Files.move(Paths.get(tempOutput), Paths.get(videoPath));
    }
    
    // 임시 파일 정리
    new File(metadataFile).delete();
    new File(tempOutput).delete();
  }

  private void organizeFinalOutputs(List<RedditPostEntity> videos) throws IOException {
    String basePath = configService.getConfig("download.base_path");
    String finalOutputDir = basePath + "/FINAL_VIDEOS/" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
    Files.createDirectories(Paths.get(finalOutputDir));
    
    // 완성된 비디오들을 날짜별 최종 폴더로 복사
    for (RedditPostEntity video : videos) {
      if (video.getFinalEditedPath() != null && new File(video.getFinalEditedPath()).exists()) {
        String finalFileName = String.format("[%s] %s.mp4", 
          video.getCategory(), 
          sanitizeFilename(video.getTitle()));
        
        String finalPath = finalOutputDir + "/" + finalFileName;
        Files.copy(Paths.get(video.getFinalEditedPath()), Paths.get(finalPath));
        
        System.out.println("📦 최종 비디오 저장: " + finalPath);
      }
    }
    
    // 최종 요약 리포트 생성
    createFinalReport(finalOutputDir, videos);
  }

  private void createFinalReport(String outputDir, List<RedditPostEntity> videos) throws IOException {
    String reportPath = outputDir + "/editing_report.txt";
    
    try (FileWriter writer = new FileWriter(reportPath)) {
      writer.write("=== 비디오 편집 자동화 완료 리포트 ===\n");
      writer.write("생성일시: " + LocalDate.now() + "\n");
      writer.write("총 처리 비디오: " + videos.size() + "개\n\n");
      
      for (RedditPostEntity video : videos) {
        writer.write("📹 " + video.getTitle() + "\n");
        writer.write("   카테고리: " + video.getCategory() + "\n");
        writer.write("   서브레딧: r/" + video.getSubreddit() + "\n");
        writer.write("   점수: " + video.getScore() + "\n");
        if (video.getFinalEditedPath() != null) {
          writer.write("   최종 파일: " + new File(video.getFinalEditedPath()).getName() + "\n");
        }
        writer.write("\n");
      }
      
      writer.write("✅ 모든 비디오 편집 완료!\n");
    }
    
    System.out.println("📊 편집 리포트 생성 완료: " + reportPath);
  }

  public void stopEditing() {
    System.out.println("⛔ 비디오 편집 자동화 중지 요청됨");
    stopRequested = true;
  }

  // 헬퍼 메서드들
  private void deleteDirectory(File directory) {
    if (directory.exists()) {
      File[] files = directory.listFiles();
      if (files != null) {
        for (File file : files) {
          if (file.isDirectory()) {
            deleteDirectory(file);
          } else {
            file.delete();
          }
        }
      }
      directory.delete();
    }
  }

  private String sanitizeFilename(String input) {
    if (input == null) return "untitled";
    return input.replaceAll("[^a-zA-Z0-9가-힣\\s]", "_").replaceAll("\\s+", "_");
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

  private void completeTaskSuccess(AutomationTaskEntity task, String message) {
    task.setStatus("COMPLETED");
    task.setProgress(100);
    task.setOutputPath(message);
    taskRepo.save(task);
  }

  private void completeTaskWithError(AutomationTaskEntity task, String error) {
    task.setStatus("FAILED");
    task.setErrorMessage(error);
    taskRepo.save(task);
  }
}
