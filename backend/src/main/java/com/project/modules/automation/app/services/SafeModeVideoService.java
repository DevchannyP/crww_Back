package com.project.modules.automation.app.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.automation.adapter.persistence.VideoJobEventJpaRepository;
import com.project.modules.automation.adapter.persistence.VideoJobEventEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 세이프모드 비디오 처리 서비스
 * DaVinci Resolve가 사용 불가능할 때 FFmpeg만으로 간이 비디오 생성
 * - 타이틀 PNG 생성 및 합성
 * - 자막 번인 (burn-in)
 * - 스톡 BG + 믹스 WAV로 기본 편집
 * - 납기 대응용 백업 솔루션
 */
@Service
public class SafeModeVideoService {
    
    private static final Logger logger = LoggerFactory.getLogger(SafeModeVideoService.class);
    
    private final VideoJobEventJpaRepository eventRepo;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    public SafeModeVideoService(VideoJobEventJpaRepository eventRepo) {
        this.eventRepo = eventRepo;
    }
    
    /**
     * 세이프모드 렌더 설정
     */
    public static class SafeModeConfig {
        private String title = "Auto Generated Video";
        private String subtitle = "";
        private int width = 1080;
        private int height = 1920; // 세로형 기본
        private int fps = 30;
        private String fontName = "Arial";
        private int titleFontSize = 80;
        private int subtitleFontSize = 48;
        private Color backgroundColor = new Color(20, 30, 45); // 다크 블루
        private Color titleColor = Color.WHITE;
        private Color subtitleColor = new Color(200, 200, 200);
        private String outputFormat = "mp4";
        
        // Getters and setters
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        
        public String getSubtitle() { return subtitle; }
        public void setSubtitle(String subtitle) { this.subtitle = subtitle; }
        
        public int getWidth() { return width; }
        public void setWidth(int width) { this.width = width; }
        
        public int getHeight() { return height; }
        public void setHeight(int height) { this.height = height; }
        
        public int getFps() { return fps; }
        public void setFps(int fps) { this.fps = fps; }
        
        public String getFontName() { return fontName; }
        public void setFontName(String fontName) { this.fontName = fontName; }
        
        public int getTitleFontSize() { return titleFontSize; }
        public void setTitleFontSize(int titleFontSize) { this.titleFontSize = titleFontSize; }
        
        public int getSubtitleFontSize() { return subtitleFontSize; }
        public void setSubtitleFontSize(int subtitleFontSize) { this.subtitleFontSize = subtitleFontSize; }
        
        public Color getBackgroundColor() { return backgroundColor; }
        public void setBackgroundColor(Color backgroundColor) { this.backgroundColor = backgroundColor; }
        
        public Color getTitleColor() { return titleColor; }
        public void setTitleColor(Color titleColor) { this.titleColor = titleColor; }
        
        public Color getSubtitleColor() { return subtitleColor; }
        public void setSubtitleColor(Color subtitleColor) { this.subtitleColor = subtitleColor; }
        
        public String getOutputFormat() { return outputFormat; }
        public void setOutputFormat(String outputFormat) { this.outputFormat = outputFormat; }
    }
    
    /**
     * 세이프모드 비디오 생성 - 메인 메서드
     */
    public Path generateSafeModeVideo(Path audioPath, Optional<Path> subtitlePath, 
                                    SafeModeConfig config, Long sessionId) throws IOException {
        long startTime = System.currentTimeMillis();
        
        logEvent(sessionId, "SAFE_MODE_START", "INFO", 0, "세이프모드 비디오 생성 시작");
        
        try {
            Path workDir = Paths.get("tmp", "safe_mode", sessionId.toString());
            Files.createDirectories(workDir);
            
            // 1. 타이틀 이미지 생성
            logEvent(sessionId, "SAFE_MODE_TITLE", "INFO", 20, "타이틀 이미지 생성 중...");
            Path titleImage = createTitleImage(config, workDir);
            
            // 2. 배경 비디오 생성
            logEvent(sessionId, "SAFE_MODE_BACKGROUND", "INFO", 40, "배경 비디오 생성 중...");
            Path backgroundVideo = createBackgroundVideo(titleImage, audioPath, config, workDir);
            
            // 3. 자막 번인 (있는 경우)
            Path finalVideo = backgroundVideo;
            if (subtitlePath.isPresent()) {
                logEvent(sessionId, "SAFE_MODE_SUBTITLE", "INFO", 60, "자막 번인 중...");
                finalVideo = burnInSubtitles(backgroundVideo, subtitlePath.get(), config, workDir);
            }
            
            // 4. 최종 포스트프로세싱
            logEvent(sessionId, "SAFE_MODE_POSTPROCESS", "INFO", 80, "최종 처리 중...");
            Path outputVideo = applyFinalPostProcessing(finalVideo, config, workDir, sessionId);
            
            long duration = System.currentTimeMillis() - startTime;
            logEventWithDuration(sessionId, "SAFE_MODE_COMPLETE", "OK", 100, 
                "세이프모드 비디오 생성 완료", duration);
            
            return outputVideo;
            
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            logErrorEvent(sessionId, "SAFE_MODE_ERROR", "SAFE_001", e.getMessage(), duration);
            throw new IOException("세이프모드 비디오 생성 실패: " + e.getMessage(), e);
        }
    }
    
    /**
     * 1단계: 타이틀 이미지 생성 (Java Graphics2D 사용)
     */
    private Path createTitleImage(SafeModeConfig config, Path workDir) throws IOException {
        Path imagePath = workDir.resolve("title_image.png");
        
        // BufferedImage 생성
        BufferedImage image = new BufferedImage(config.getWidth(), config.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = image.createGraphics();
        
        try {
            // 안티 앨리어싱 설정
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            
            // 배경색 설정
            g2d.setColor(config.getBackgroundColor());
            g2d.fillRect(0, 0, config.getWidth(), config.getHeight());
            
            // 그라데이션 오버레이 (시각적 개선)
            GradientPaint gradient = new GradientPaint(
                0, 0, config.getBackgroundColor(),
                0, config.getHeight(), new Color(
                    Math.max(0, config.getBackgroundColor().getRed() - 30),
                    Math.max(0, config.getBackgroundColor().getGreen() - 30),
                    Math.max(0, config.getBackgroundColor().getBlue() - 30)
                )
            );
            g2d.setPaint(gradient);
            g2d.fillRect(0, 0, config.getWidth(), config.getHeight());
            
            // 타이틀 텍스트
            if (!config.getTitle().isEmpty()) {
                Font titleFont = new Font(config.getFontName(), Font.BOLD, config.getTitleFontSize());
                g2d.setFont(titleFont);
                g2d.setColor(config.getTitleColor());
                
                // 텍스트 크기 계산 및 중앙 정렬
                FontMetrics titleMetrics = g2d.getFontMetrics();
                List<String> titleLines = wrapText(config.getTitle(), titleMetrics, config.getWidth() - 100);
                
                int totalHeight = titleLines.size() * titleMetrics.getHeight();
                int startY = (config.getHeight() - totalHeight) / 2;
                
                for (int i = 0; i < titleLines.size(); i++) {
                    String line = titleLines.get(i);
                    int textWidth = titleMetrics.stringWidth(line);
                    int x = (config.getWidth() - textWidth) / 2;
                    int y = startY + (i + 1) * titleMetrics.getHeight();
                    
                    // 텍스트 그림자 효과
                    g2d.setColor(Color.BLACK);
                    g2d.drawString(line, x + 3, y + 3);
                    
                    // 메인 텍스트
                    g2d.setColor(config.getTitleColor());
                    g2d.drawString(line, x, y);
                }
            }
            
            // 서브타이틀 텍스트
            if (!config.getSubtitle().isEmpty()) {
                Font subtitleFont = new Font(config.getFontName(), Font.PLAIN, config.getSubtitleFontSize());
                g2d.setFont(subtitleFont);
                g2d.setColor(config.getSubtitleColor());
                
                FontMetrics subtitleMetrics = g2d.getFontMetrics();
                List<String> subtitleLines = wrapText(config.getSubtitle(), subtitleMetrics, config.getWidth() - 100);
                
                int startY = (config.getHeight() * 3) / 4; // 하단 1/4 지점
                
                for (int i = 0; i < subtitleLines.size(); i++) {
                    String line = subtitleLines.get(i);
                    int textWidth = subtitleMetrics.stringWidth(line);
                    int x = (config.getWidth() - textWidth) / 2;
                    int y = startY + i * subtitleMetrics.getHeight();
                    
                    // 텍스트 그림자
                    g2d.setColor(new Color(0, 0, 0, 128));
                    g2d.drawString(line, x + 2, y + 2);
                    
                    // 메인 텍스트
                    g2d.setColor(config.getSubtitleColor());
                    g2d.drawString(line, x, y);
                }
            }
            
            // 장식 요소 (선택사항)
            drawDecorativeElements(g2d, config);
            
        } finally {
            g2d.dispose();
        }
        
        // PNG로 저장
        ImageIO.write(image, "PNG", imagePath.toFile());
        
        logger.info("타이틀 이미지 생성 완료: {}", imagePath);
        return imagePath;
    }
    
    /**
     * 텍스트 줄바꿈 처리
     */
    private List<String> wrapText(String text, FontMetrics metrics, int maxWidth) {
        List<String> lines = new ArrayList<>();
        String[] words = text.split(" ");
        StringBuilder currentLine = new StringBuilder();
        
        for (String word : words) {
            String testLine = currentLine.length() > 0 ? 
                currentLine + " " + word : word;
            
            if (metrics.stringWidth(testLine) <= maxWidth) {
                currentLine = new StringBuilder(testLine);
            } else {
                if (currentLine.length() > 0) {
                    lines.add(currentLine.toString());
                    currentLine = new StringBuilder(word);
                } else {
                    lines.add(word); // 단어가 너무 긴 경우
                }
            }
        }
        
        if (currentLine.length() > 0) {
            lines.add(currentLine.toString());
        }
        
        return lines;
    }
    
    /**
     * 장식 요소 그리기
     */
    private void drawDecorativeElements(Graphics2D g2d, SafeModeConfig config) {
        // 상단/하단 라인
        g2d.setColor(new Color(255, 255, 255, 60));
        g2d.setStroke(new BasicStroke(3));
        
        int margin = 50;
        int lineY1 = config.getHeight() / 6;
        int lineY2 = config.getHeight() * 5 / 6;
        
        g2d.drawLine(margin, lineY1, config.getWidth() - margin, lineY1);
        g2d.drawLine(margin, lineY2, config.getWidth() - margin, lineY2);
        
        // 중앙 포인트
        g2d.setColor(new Color(255, 255, 255, 80));
        int centerX = config.getWidth() / 2;
        int centerY = config.getHeight() / 2;
        g2d.fillOval(centerX - 5, centerY - 5, 10, 10);
    }
    
    /**
     * 2단계: 배경 비디오 생성 (이미지 + 오디오)
     */
    private Path createBackgroundVideo(Path titleImage, Path audioPath, SafeModeConfig config, Path workDir) throws IOException {
        Path outputVideo = workDir.resolve("background_video.mp4");
        
        // 오디오 길이 확인
        double audioDuration = getAudioDuration(audioPath);
        
        List<String> cmd = Arrays.asList(
            "ffmpeg", "-y",
            "-loop", "1",
            "-i", titleImage.toString(),
            "-i", audioPath.toString(),
            "-c:v", "libx264",
            "-tune", "stillimage",
            "-c:a", "aac", "-b:a", "128k",
            "-pix_fmt", "yuv420p",
            "-shortest",
            "-t", String.valueOf(audioDuration),
            "-r", String.valueOf(config.getFps()),
            outputVideo.toString()
        );
        
        executeFFmpegCommand(cmd, "배경 비디오 생성");
        return outputVideo;
    }
    
    /**
     * 3단계: 자막 번인 (SRT 파일 사용)
     */
    private Path burnInSubtitles(Path videoPath, Path subtitlePath, SafeModeConfig config, Path workDir) throws IOException {
        Path outputVideo = workDir.resolve("with_subtitles.mp4");
        
        // 자막 스타일 설정
        String subtitleStyle = String.format(
            "FontName=%s,FontSize=%d,PrimaryColour=&Hffffff,SecondaryColour=&Hffffff,OutlineColour=&H000000,BackColour=&H000000," +
            "Bold=0,Italic=0,Underline=0,StrikeOut=0,ScaleX=100,ScaleY=100,Spacing=0,Angle=0,BorderStyle=1,Outline=2,Shadow=1," +
            "Alignment=2,MarginL=50,MarginR=50,MarginV=80",
            config.getFontName(), 32
        );
        
        List<String> cmd = Arrays.asList(
            "ffmpeg", "-y",
            "-i", videoPath.toString(),
            "-vf", String.format("subtitles=%s:force_style='%s'", 
                subtitlePath.toString().replace("\\", "/"), subtitleStyle),
            "-c:a", "copy",
            outputVideo.toString()
        );
        
        executeFFmpegCommand(cmd, "자막 번인");
        return outputVideo;
    }
    
    /**
     * 4단계: 최종 포스트프로세싱
     */
    private Path applyFinalPostProcessing(Path inputVideo, SafeModeConfig config, Path workDir, Long sessionId) throws IOException {
        Path outputVideo = workDir.resolve(String.format("safe_mode_final_%s.%s", sessionId, config.getOutputFormat()));
        
        List<String> cmd = Arrays.asList(
            "ffmpeg", "-y",
            "-i", inputVideo.toString(),
            "-vf", "scale=" + config.getWidth() + ":" + config.getHeight() + ",format=yuv420p",
            "-c:v", "libx264",
            "-preset", "medium", 
            "-crf", "23",
            "-c:a", "aac", "-b:a", "128k",
            "-movflags", "+faststart", // 웹 스트리밍 최적화
            outputVideo.toString()
        );
        
        executeFFmpegCommand(cmd, "최종 포스트프로세싱");
        return outputVideo;
    }
    
    /**
     * 오디오 길이 가져오기
     */
    private double getAudioDuration(Path audioPath) throws IOException {
        List<String> cmd = Arrays.asList(
            "ffprobe", "-v", "quiet",
            "-show_entries", "format=duration",
            "-print_format", "json",
            "-i", audioPath.toString()
        );
        
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        
        try {
            Process process = pb.start();
            
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }
            
            boolean finished = process.waitFor(10, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return 30.0; // 기본값
            }
            
            // JSON 파싱
            var jsonNode = objectMapper.readTree(output.toString());
            if (jsonNode.has("format") && jsonNode.get("format").has("duration")) {
                return jsonNode.get("format").get("duration").asDouble();
            }
            
        } catch (Exception e) {
            logger.warn("오디오 길이 확인 실패: {}", e.getMessage());
        }
        
        return 30.0; // 기본값
    }
    
    /**
     * FFmpeg 명령 실행
     */
    private void executeFFmpegCommand(List<String> cmd, String operation) throws IOException {
        logger.info("실행 중: {} - {}", operation, String.join(" ", cmd));
        
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        
        Process process = pb.start();
        
        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
                if (line.contains("Error") || line.contains("error")) {
                    logger.warn("FFmpeg 경고/에러: {}", line);
                }
            }
        }
        
        try {
            boolean finished = process.waitFor(120, TimeUnit.SECONDS); // 2분 타임아웃
            if (!finished) {
                process.destroyForcibly();
                throw new IOException(operation + " 타임아웃 (120초)");
            }
            
            int exitCode = process.exitValue();
            if (exitCode != 0) {
                throw new IOException(String.format("%s 실패 (종료코드: %d) - %s", operation, exitCode, output));
            }
            
            logger.info("{} 완료", operation);
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
            throw new IOException(operation + " 중단됨", e);
        }
    }
    
    /**
     * 사전 정의된 세이프모드 설정들
     */
    public static SafeModeConfig createDefaultConfig(String title, String subtitle) {
        SafeModeConfig config = new SafeModeConfig();
        config.setTitle(title);
        config.setSubtitle(subtitle);
        return config;
    }
    
    public static SafeModeConfig createYouTubeConfig(String title, String subtitle) {
        SafeModeConfig config = new SafeModeConfig();
        config.setTitle(title);
        config.setSubtitle(subtitle);
        config.setWidth(1920);
        config.setHeight(1080); // 가로형
        config.setTitleFontSize(96);
        config.setSubtitleFontSize(56);
        return config;
    }
    
    public static SafeModeConfig createInstagramConfig(String title, String subtitle) {
        SafeModeConfig config = new SafeModeConfig();
        config.setTitle(title);
        config.setSubtitle(subtitle);
        config.setWidth(1080);
        config.setHeight(1080); // 정사각형
        config.setTitleFontSize(72);
        config.setSubtitleFontSize(44);
        return config;
    }
    
    public static SafeModeConfig createTikTokConfig(String title, String subtitle) {
        SafeModeConfig config = new SafeModeConfig();
        config.setTitle(title);
        config.setSubtitle(subtitle);
        config.setWidth(1080);
        config.setHeight(1920); // 세로형
        config.setTitleFontSize(88);
        config.setSubtitleFontSize(52);
        config.setBackgroundColor(new Color(15, 25, 35)); // 더 어두운 배경
        return config;
    }
    
    // 이벤트 로깅 헬퍼 메서드들
    private void logEvent(Long sessionId, String stage, String status, int progress, String message) {
        VideoJobEventEntity event = VideoJobEventEntity.createProgressEvent(sessionId, stage, progress, message);
        event.setStatus(status);
        eventRepo.save(event);
    }
    
    private void logEventWithDuration(Long sessionId, String stage, String status, int progress, String message, long durationMs) {
        VideoJobEventEntity event = VideoJobEventEntity.createProgressEvent(sessionId, stage, progress, message);
        event.setStatus(status);
        event.setDurationMs(durationMs);
        eventRepo.save(event);
    }
    
    private void logErrorEvent(Long sessionId, String stage, String errorCode, String errorMessage, long durationMs) {
        VideoJobEventEntity event = VideoJobEventEntity.createErrorEvent(sessionId, stage, errorCode, errorMessage);
        event.setDurationMs(durationMs);
        eventRepo.save(event);
    }
}