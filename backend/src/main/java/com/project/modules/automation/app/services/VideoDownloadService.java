package com.project.modules.automation.app.services;

import org.springframework.stereotype.Service;
import java.io.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
public class VideoDownloadService {
  private final AutomationConfigService configService;
  private static final int MAX_RETRY = 3;
  private static final int FILENAME_MAX_LENGTH = 100;
  private int downloadCounter = 1;
  private final java.util.concurrent.atomic.AtomicBoolean cancelRequested = new java.util.concurrent.atomic.AtomicBoolean(false);
  private volatile Process currentProcess;

  public VideoDownloadService(AutomationConfigService configService) {
    this.configService = configService;
  }

  public void downloadVideos(List<Map<String, String>> posts, String basePath) {
    cancelRequested.set(false);
    if (posts == null || posts.isEmpty()) {
      System.out.println("⛔ 다운로드할 게시글이 없습니다.");
      return;
    }

    File downloadDir = new File(basePath + "downloaded/");
    if (!downloadDir.exists() && !downloadDir.mkdirs()) {
      System.out.println("❌ 다운로드 폴더 생성 실패: " + downloadDir.getAbsolutePath());
      return;
    }

    String ytdlpPath = configService.getConfig("ytdlp.path");

    for (Map<String, String> post : posts) {
      if (cancelRequested.get()) {
        System.out.println("다운로드 중지 요청 감지 - 남은 항목 건너뜀");
        break;
      }
      String postUrl = post.get("post_url");
      String sanitizedTitle = sanitizeFilename(post.get("title"));

      if (!isValidRedditPostUrl(postUrl)) {
        System.out.println("🚫 Reddit 게시글 링크가 아닙니다. 스킵: " + postUrl);
        continue;
      }

      boolean success = false;
      int attempt = 0;
      String downloadedFilePath = null;

      while (!success && attempt < MAX_RETRY) {
        if (cancelRequested.get()) {
          System.out.println("다운로드 중지 요청 감지 - 현재 항목 중단");
          break;
        }
        attempt++;
        downloadedFilePath = downloadSingleVideo(post, sanitizedTitle, downloadDir, attempt, ytdlpPath);
        success = downloadedFilePath != null;
        if (!success) {
          System.out.println("⛔ 다운로드 실패 (시도 " + attempt + ") 다시 시도 중...");
          try {
            Thread.sleep(3000);
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          }
        }
      }

      if (success && downloadedFilePath != null) {
        post.put("download_path", downloadedFilePath);
        post.put("download_file_name", new File(downloadedFilePath).getName());
      } else {
        System.out.println("❌ 최종 실패한 링크: " + postUrl);
      }
    }
  }

  private String downloadSingleVideo(Map<String, String> post, String sanitizedTitle, File downloadDir, int attempt, String ytdlpPath) {
    try {
      String postUrl = post.get("post_url");
      if (sanitizedTitle == null || sanitizedTitle.isEmpty()) {
        sanitizedTitle = "reddit_video";
      }

      String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
      String baseName = today + "_" + sanitizedTitle + "_" + String.format("%03d", downloadCounter++);
      String mp4Path = new File(downloadDir, baseName + ".mp4").getAbsolutePath();

      ProcessBuilder pbDownload = new ProcessBuilder(
          ytdlpPath,
          "-f", "bestvideo+bestaudio/best",
          "--merge-output-format", "mp4",
          "--remux-video", "mp4",
          "--no-keep-video",
          "--no-part",
          "--no-mtime",
          "-o", mp4Path,
          postUrl
      );

      pbDownload.redirectErrorStream(true);
      Process processDownload = pbDownload.start();
      currentProcess = processDownload;

      // Read output asynchronously to avoid blocking on cancellation
      Thread outReader = new Thread(() -> {
        try { readProcessOutput(processDownload.getInputStream()); } catch (IOException ignored) {}
      }, "ytdlp-out-reader");
      outReader.setDaemon(true);
      outReader.start();

      int exitCodeDownload = -1;
      while (true) {
        if (cancelRequested.get()) {
          System.out.println("중지 요청으로 yt-dlp 종료");
          try { processDownload.destroy(); } catch (Exception ignore) {}
          try { Thread.sleep(300); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
          if (processDownload.isAlive()) {
            try { processDownload.destroyForcibly(); } catch (Exception ignore) {}
          }
          exitCodeDownload = -1;
          break;
        }
        try {
          if (processDownload.waitFor(1, java.util.concurrent.TimeUnit.SECONDS)) {
            exitCodeDownload = processDownload.exitValue();
            break;
          }
        } catch (InterruptedException ie) {
          Thread.currentThread().interrupt();
          try { processDownload.destroyForcibly(); } catch (Exception ignore) {}
          exitCodeDownload = -1;
          break;
        }
      }

      currentProcess = null;

      if (exitCodeDownload != 0) {
        System.out.println("⚠️ yt-dlp ExitCode " + exitCodeDownload + " 실패한 링크: " + postUrl);
        return null;
      }

      File downloadedMp4 = new File(mp4Path);
      if (!downloadedMp4.exists() || downloadedMp4.length() == 0) {
        System.out.println("⚠️ mp4 파일이 존재하지 않거나 비어있음: " + mp4Path);
        return null;
      }

      System.out.println("✅ 영상 다운로드 성공: " + mp4Path);
      return mp4Path;

    } catch (IOException e) {
      System.out.println("❌ 다운로드 중 예외 발생: " + e.getMessage());
      return null;
    }
  }

  private boolean isValidRedditPostUrl(String url) {
    return url != null && url.startsWith("https://www.reddit.com/r/");
  }

  private String sanitizeFilename(String input) {
    if (input == null) return "untitled";
    String sanitized = input.replaceAll("[\\\\/:*?\"<>|\\s]", "_");
    if (sanitized.length() > FILENAME_MAX_LENGTH) {
      sanitized = sanitized.substring(0, FILENAME_MAX_LENGTH);
    }
    return sanitized;
  }

  private void readProcessOutput(InputStream inputStream) throws IOException {
    try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))) {
      String line;
      while (!cancelRequested.get() && (line = reader.readLine()) != null) {
        System.out.println(line);
      }
    }
  }

  // 외부에서 호출: 진행 중인 다운로드 중지
  public void stopDownloads() {
    cancelRequested.set(true);
    Process p = currentProcess;
    if (p != null) {
      try { p.destroy(); } catch (Exception ignore) {}
      try { Thread.sleep(200); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
      if (p.isAlive()) {
        try { p.destroyForcibly(); } catch (Exception ignore) {}
      }
    }
  }
}
