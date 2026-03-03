package com.project.modules.automation.app.services;

import org.springframework.stereotype.Service;
import java.io.*;
import java.util.ArrayList;
import java.util.List;

@Service
public class VideoProcessingService {
  private final AutomationConfigService configService;

  public VideoProcessingService(AutomationConfigService configService) {
    this.configService = configService;
  }

  public void editVideo(String inputPath, String outputPath) {
    try {
      String ffmpegPath = configService.getConfig("ffmpeg.path");
      
      List<String> command = new ArrayList<>();
      command.add(ffmpegPath);
      command.add("-i");
      command.add(inputPath);
      command.add("-vf");
      command.add("setpts=0.75*PTS"); // 1.25배 빠르게 재생
      command.add("-af");
      command.add("atempo=1.25");     // 오디오도 1.25배 빠르게
      command.add("-ss");
      command.add("00:00:03");         // 3초부터 시작
      command.add("-t");
      command.add("00:00:15");         // 15초 분량 클립 추출
      command.add(outputPath);

      ProcessBuilder pb = new ProcessBuilder(command);
      pb.redirectErrorStream(true);
      Process process = pb.start();

      try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
        String line;
        while ((line = reader.readLine()) != null) {
          System.out.println(line);
        }
      }

      int exitCode = process.waitFor();
      if (exitCode == 0) {
        System.out.println("✅ 편집 완료: " + outputPath);
      } else {
        System.out.println("❌ 편집 실패: " + inputPath);
      }

    } catch (Exception e) {
      e.printStackTrace();
    }
  }

  public void composeVideoWithAudio(String videoPath, String audioPath, String outputPath) {
    try {
      String ffmpegPath = configService.getConfig("ffmpeg.path");
      
      List<String> command = new ArrayList<>();
      command.add(ffmpegPath);
      command.add("-i");
      command.add(videoPath);
      command.add("-i");
      command.add(audioPath);
      command.add("-c:v");
      command.add("copy");
      command.add("-c:a");
      command.add("aac");
      command.add("-strict");
      command.add("experimental");
      command.add("-shortest");
      command.add(outputPath);

      ProcessBuilder pb = new ProcessBuilder(command);
      pb.redirectErrorStream(true);
      Process process = pb.start();

      try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
        String line;
        while ((line = reader.readLine()) != null) {
          System.out.println(line);
        }
      }

      int exitCode = process.waitFor();
      if (exitCode == 0) {
        System.out.println("✅ 영상+TTS 합성 완료: " + outputPath);
      } else {
        System.out.println("❌ 합성 실패: " + videoPath);
      }

    } catch (Exception e) {
      e.printStackTrace();
    }
  }

  public void insertSubtitle(String videoPath, String subtitlePath, String outputPath) {
    try {
      String ffmpegPath = configService.getConfig("ffmpeg.path");
      
      ProcessBuilder pb = new ProcessBuilder(
          ffmpegPath, "-i", videoPath, "-vf", "subtitles=" + subtitlePath, outputPath
      );
      pb.redirectErrorStream(true);
      Process process = pb.start();

      try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
        String line;
        while ((line = reader.readLine()) != null) {
          System.out.println(line);
        }
      }

      int exitCode = process.waitFor();
      if (exitCode == 0) {
        System.out.println("✅ 자막 삽입 완료: " + outputPath);
      } else {
        System.out.println("❌ 자막 삽입 실패");
      }

    } catch (Exception e) {
      e.printStackTrace();
    }
  }
}