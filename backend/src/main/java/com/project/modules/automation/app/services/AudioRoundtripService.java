package com.project.modules.automation.app.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.automation.adapter.persistence.VideoJobEventJpaRepository;
import com.project.modules.automation.adapter.persistence.VideoJobEventEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * 오디오 라운드트립 서비스 - 완전한 오디오 처리 파이프라인
 * HPF → 디에서 → 노이즈 게이트 → 컴프레서 → loudnorm → 사이드체인 듀킹 → 믹스
 */
@Service
public class AudioRoundtripService {
    
    private static final Logger logger = LoggerFactory.getLogger(AudioRoundtripService.class);
    
    private final VideoJobEventJpaRepository eventRepo;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    public AudioRoundtripService(VideoJobEventJpaRepository eventRepo) {
        this.eventRepo = eventRepo;
    }
    
    /**
     * AudioPolicy 데이터 클래스
     */
    public static class AudioPolicy {
        private double voiceLufs = -16.0;
        private double truePeak = -1.5;
        private double musicDuckDb = -14.0;
        private boolean duckDynamic = true;
        private double deEsserFreq = 6500.0;
        private double deEsserRatio = 3.0;
        private double noiseGateThresh = -40.0;
        private double noiseGateReleaseMs = 180.0;
        private double hpfFreq = 100.0;
        private double lpfFreq = 14000.0;
        private double compRatio = 4.0;
        private double compThresh = -18.0;
        private double compAttack = 5.0;
        private double compRelease = 200.0;
        
        // Getters and setters
        public double getVoiceLufs() { return voiceLufs; }
        public void setVoiceLufs(double voiceLufs) { this.voiceLufs = voiceLufs; }
        
        public double getTruePeak() { return truePeak; }
        public void setTruePeak(double truePeak) { this.truePeak = truePeak; }
        
        public double getMusicDuckDb() { return musicDuckDb; }
        public void setMusicDuckDb(double musicDuckDb) { this.musicDuckDb = musicDuckDb; }
        
        public boolean isDuckDynamic() { return duckDynamic; }
        public void setDuckDynamic(boolean duckDynamic) { this.duckDynamic = duckDynamic; }
        
        public double getDeEsserFreq() { return deEsserFreq; }
        public void setDeEsserFreq(double deEsserFreq) { this.deEsserFreq = deEsserFreq; }
        
        public double getDeEsserRatio() { return deEsserRatio; }
        public void setDeEsserRatio(double deEsserRatio) { this.deEsserRatio = deEsserRatio; }
        
        public double getNoiseGateThresh() { return noiseGateThresh; }
        public void setNoiseGateThresh(double noiseGateThresh) { this.noiseGateThresh = noiseGateThresh; }
        
        public double getNoiseGateReleaseMs() { return noiseGateReleaseMs; }
        public void setNoiseGateReleaseMs(double noiseGateReleaseMs) { this.noiseGateReleaseMs = noiseGateReleaseMs; }
        
        public double getHpfFreq() { return hpfFreq; }
        public void setHpfFreq(double hpfFreq) { this.hpfFreq = hpfFreq; }
        
        public double getLpfFreq() { return lpfFreq; }
        public void setLpfFreq(double lpfFreq) { this.lpfFreq = lpfFreq; }
        
        public double getCompRatio() { return compRatio; }
        public void setCompRatio(double compRatio) { this.compRatio = compRatio; }
        
        public double getCompThresh() { return compThresh; }
        public void setCompThresh(double compThresh) { this.compThresh = compThresh; }
        
        public double getCompAttack() { return compAttack; }
        public void setCompAttack(double compAttack) { this.compAttack = compAttack; }
        
        public double getCompRelease() { return compRelease; }
        public void setCompRelease(double compRelease) { this.compRelease = compRelease; }
    }
    
    /**
     * 완전한 음성 처리 파이프라인 실행
     */
    public Path processVoice(Path voiceInWav, Optional<Path> musicWav, AudioPolicy policy, Long sessionId) throws IOException {
        long startTime = System.currentTimeMillis();
        
        logEvent(sessionId, "AUDIO_PROCESSING_START", "INFO", 0, "오디오 라운드트립 처리 시작");
        
        Path workDir = Paths.get("tmp", "audio", String.valueOf(sessionId));
        Files.createDirectories(workDir);
        
        try {
            // 1. HPF + LPF (High-pass & Low-pass Filter)
            logEvent(sessionId, "AUDIO_HPF_LPF", "INFO", 10, "주파수 필터링 적용 중...");
            Path filtered = applyFrequencyFilter(voiceInWav, workDir, policy);
            
            // 2. De-esser (치찰음 제거)
            logEvent(sessionId, "AUDIO_DEESSER", "INFO", 20, "디에서 적용 중...");
            Path deessed = applyDeEsser(filtered, workDir, policy);
            
            // 3. Noise Gate (저레벨 노이즈 컷)
            logEvent(sessionId, "AUDIO_NOISE_GATE", "INFO", 30, "노이즈 게이트 적용 중...");
            Path gated = applyNoiseGate(deessed, workDir, policy);
            
            // 4. Compressor (다이나믹 레인지 압축)
            logEvent(sessionId, "AUDIO_COMPRESSOR", "INFO", 40, "컴프레서 적용 중...");
            Path compressed = applyCompressor(gated, workDir, policy);
            
            // 5. Loudness Normalization (EBU R128 표준)
            logEvent(sessionId, "AUDIO_LOUDNORM", "INFO", 60, "Loudness 정규화 적용 중...");
            Path normalized = applyLoudnessNormalization(compressed, workDir, policy);
            
            Path finalMix = normalized;
            
            // 6. 음악이 있다면 사이드체인 듀킹 + 믹싱
            if (musicWav.isPresent()) {
                logEvent(sessionId, "AUDIO_DUCKING_MIX", "INFO", 80, "사이드체인 듀킹 및 믹싱 중...");
                finalMix = applySidechainDuckingAndMix(normalized, musicWav.get(), workDir, policy);
            }
            
            // 7. 최종 마스터링 (리미터)
            logEvent(sessionId, "AUDIO_MASTERING", "INFO", 90, "최종 마스터링 적용 중...");
            Path mastered = applyFinalMastering(finalMix, workDir, policy);
            
            long duration = System.currentTimeMillis() - startTime;
            logEventWithDuration(sessionId, "AUDIO_PROCESSING_COMPLETE", "OK", 100, "오디오 라운드트립 완료", duration);
            
            return mastered;
            
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            logErrorEvent(sessionId, "AUDIO_PROCESSING_ERROR", "AUDIO_PROC_001", e.getMessage(), duration);
            throw new IOException("오디오 처리 실패: " + e.getMessage(), e);
        }
    }
    
    /**
     * 1단계: 주파수 필터링 (HPF + LPF)
     */
    private Path applyFrequencyFilter(Path input, Path workDir, AudioPolicy policy) throws IOException {
        Path output = workDir.resolve("01_filtered.wav");
        
        List<String> cmd = Arrays.asList(
            "ffmpeg", "-y",
            "-i", input.toString(),
            "-af", String.format("highpass=f=%.1f,lowpass=f=%.1f", policy.getHpfFreq(), policy.getLpfFreq()),
            "-ar", "48000",
            "-c:a", "pcm_s16le",
            output.toString()
        );
        
        executeFFmpegCommand(cmd, "주파수 필터링");
        return output;
    }
    
    /**
     * 2단계: De-esser (치찰음 제거)
     */
    private Path applyDeEsser(Path input, Path workDir, AudioPolicy policy) throws IOException {
        Path output = workDir.resolve("02_deessed.wav");
        
        List<String> cmd = Arrays.asList(
            "ffmpeg", "-y",
            "-i", input.toString(),
            "-af", String.format("deesser=f=%.1f:ratio=%.1f", policy.getDeEsserFreq(), policy.getDeEsserRatio()),
            "-ar", "48000",
            "-c:a", "pcm_s16le",
            output.toString()
        );
        
        executeFFmpegCommand(cmd, "De-esser");
        return output;
    }
    
    /**
     * 3단계: 노이즈 게이트
     */
    private Path applyNoiseGate(Path input, Path workDir, AudioPolicy policy) throws IOException {
        Path output = workDir.resolve("03_gated.wav");
        
        List<String> cmd = Arrays.asList(
            "ffmpeg", "-y",
            "-i", input.toString(),
            "-af", String.format("agate=threshold=%.1fdB:release=%.0fms", 
                policy.getNoiseGateThresh(), policy.getNoiseGateReleaseMs()),
            "-ar", "48000",
            "-c:a", "pcm_s16le",
            output.toString()
        );
        
        executeFFmpegCommand(cmd, "노이즈 게이트");
        return output;
    }
    
    /**
     * 4단계: 컴프레서
     */
    private Path applyCompressor(Path input, Path workDir, AudioPolicy policy) throws IOException {
        Path output = workDir.resolve("04_compressed.wav");
        
        List<String> cmd = Arrays.asList(
            "ffmpeg", "-y",
            "-i", input.toString(),
            "-af", String.format("acompressor=threshold=%.1fdB:ratio=%.1f:attack=%.1f:release=%.1f", 
                policy.getCompThresh(), policy.getCompRatio(), policy.getCompAttack(), policy.getCompRelease()),
            "-ar", "48000",
            "-c:a", "pcm_s16le",
            output.toString()
        );
        
        executeFFmpegCommand(cmd, "컴프레서");
        return output;
    }
    
    /**
     * 5단계: Loudness 정규화 (EBU R128 표준)
     */
    private Path applyLoudnessNormalization(Path input, Path workDir, AudioPolicy policy) throws IOException {
        Path output = workDir.resolve("05_normalized.wav");
        
        // 2-pass loudnorm 적용
        List<String> cmd = Arrays.asList(
            "ffmpeg", "-y",
            "-i", input.toString(),
            "-af", String.format("loudnorm=I=%.1f:TP=%.1f:LRA=11:print_format=summary", 
                policy.getVoiceLufs(), policy.getTruePeak()),
            "-ar", "48000",
            "-c:a", "pcm_s16le",
            output.toString()
        );
        
        executeFFmpegCommand(cmd, "Loudness 정규화");
        return output;
    }
    
    /**
     * 6단계: 사이드체인 듀킹 및 믹싱
     */
    private Path applySidechainDuckingAndMix(Path voice, Path music, Path workDir, AudioPolicy policy) throws IOException {
        Path duckedMusic = workDir.resolve("06_ducked_music.wav");
        Path finalMix = workDir.resolve("06_final_mix.wav");
        
        // 음악에 사이드체인 듀킹 적용
        List<String> duckCmd = Arrays.asList(
            "ffmpeg", "-y",
            "-i", music.toString(),
            "-i", voice.toString(),
            "-filter_complex", 
            String.format("[0:a][1:a]sidechaincompress=threshold=0.015:ratio=6:attack=5:release=200:makeup=%.1f[ducked]",
                Math.abs(policy.getMusicDuckDb())),
            "-map", "[ducked]",
            "-ar", "48000",
            "-c:a", "pcm_s16le",
            duckedMusic.toString()
        );
        
        executeFFmpegCommand(duckCmd, "사이드체인 듀킹");
        
        // 음성과 듀킹된 음악 믹싱
        List<String> mixCmd = Arrays.asList(
            "ffmpeg", "-y",
            "-i", voice.toString(),
            "-i", duckedMusic.toString(),
            "-filter_complex", "amix=inputs=2:normalize=0",
            "-ar", "48000",
            "-c:a", "pcm_s16le",
            finalMix.toString()
        );
        
        executeFFmpegCommand(mixCmd, "최종 믹싱");
        return finalMix;
    }
    
    /**
     * 7단계: 최종 마스터링 (리미터)
     */
    private Path applyFinalMastering(Path input, Path workDir, AudioPolicy policy) throws IOException {
        Path output = workDir.resolve("07_mastered.wav");
        
        List<String> cmd = Arrays.asList(
            "ffmpeg", "-y",
            "-i", input.toString(),
            "-af", String.format("alimiter=level_in=1:level_out=0.95:limit=%.3f", 
                Math.pow(10, policy.getTruePeak() / 20)),
            "-ar", "48000",
            "-c:a", "pcm_s16le",
            output.toString()
        );
        
        executeFFmpegCommand(cmd, "최종 마스터링");
        return output;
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
            boolean finished = process.waitFor(60, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new IOException(operation + " 타임아웃 (60초)");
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
     * 기본 AudioPolicy 생성
     */
    public static AudioPolicy createDefaultPolicy() {
        return new AudioPolicy();
    }
    
    /**
     * 한국어 TTS에 최적화된 AudioPolicy 생성
     */
    public static AudioPolicy createKoreanTtsPolicy() {
        AudioPolicy policy = new AudioPolicy();
        policy.setVoiceLufs(-18.0); // 한국어는 약간 낮게
        policy.setDeEsserFreq(7000.0); // 한국어 치찰음 주파수
        policy.setNoiseGateThresh(-45.0); // 더 민감한 게이트
        policy.setCompThresh(-20.0); // 부드러운 압축
        policy.setCompRatio(3.0);
        return policy;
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