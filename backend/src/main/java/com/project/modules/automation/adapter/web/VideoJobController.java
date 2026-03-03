package com.project.modules.automation.adapter.web;

import com.project.modules.automation.adapter.persistence.*;
import com.project.modules.automation.app.services.*;
import com.project.modules.automation.app.services.TemplateOrchestrationService.CompleteProcessResult;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/video-jobs")
@CrossOrigin(origins = "http://localhost:3000")
public class VideoJobController {

    private final VideoJobJpaRepository videoJobRepo;
    private final TtsTemplateService ttsTemplateService;
    private final VideoTemplateService videoTemplateService;
    private final TemplateOrchestrationService orchestrationService;

    public VideoJobController(
            VideoJobJpaRepository videoJobRepo,
            TtsTemplateService ttsTemplateService,
            VideoTemplateService videoTemplateService,
            TemplateOrchestrationService orchestrationService) {
        this.videoJobRepo = videoJobRepo;
        this.ttsTemplateService = ttsTemplateService;
        this.videoTemplateService = videoTemplateService;
        this.orchestrationService = orchestrationService;
    }

    @GetMapping
    public ResponseEntity<List<VideoJobEntity>> getAllJobs() {
        return ResponseEntity.ok(videoJobRepo.findAll());
    }

    @GetMapping("/{videoId}")
    public ResponseEntity<VideoJobEntity> getJob(@PathVariable String videoId) {
        return videoJobRepo.findByVideoId(videoId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<VideoJobEntity>> getJobsByStatus(@PathVariable String status) {
        try {
            VideoJobEntity.JobStatus jobStatus = VideoJobEntity.JobStatus.valueOf(status.toUpperCase());
            return ResponseEntity.ok(videoJobRepo.findByStatusOrderByCreatedAtDesc(jobStatus));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping
    public ResponseEntity<?> createJob(@RequestBody CreateJobRequest request) {
        try {
            if (videoJobRepo.existsByVideoId(request.videoId)) {
                return ResponseEntity.badRequest().body(Map.of("error", "Job with videoId already exists"));
            }

            VideoJobEntity job = new VideoJobEntity();
            job.setVideoId(request.videoId);
            job.setTitle(request.title);
            job.setScriptText(request.scriptText);
            job.setScriptTemplateName(request.scriptTemplateName);
            job.setTtsTemplateName(request.ttsTemplateName);
            job.setVideoTemplateName(request.videoTemplateName);
            job.setSourceVideoPath(request.sourceVideoPath);
            job.setStatus(VideoJobEntity.JobStatus.PENDING);

            VideoJobEntity saved = videoJobRepo.save(job);
            return ResponseEntity.ok(saved);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{videoId}/process-tts")
    public ResponseEntity<?> processTts(@PathVariable String videoId) {
        try {
            VideoJobEntity job = videoJobRepo.findByVideoId(videoId)
                    .orElseThrow(() -> new IllegalArgumentException("Job not found"));

            if (job.getScriptText() == null || job.getTtsTemplateName() == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "Script text and TTS template required"));
            }

            // TTS 처리 시작
            job.setTtsStatus("processing");
            job.setStatus(VideoJobEntity.JobStatus.PROCESSING);
            videoJobRepo.save(job);

            // 비동기 TTS 처리
            TtsTemplateService.TtsSynthesisResult result = ttsTemplateService.synthesizeText(
                    job.getScriptText(),
                    job.getTtsTemplateName(),
                    job.getVideoId()
            );

            // 결과 업데이트
            job.setTtsWavPath(result.wavPath);
            job.setSubtitlesPath(result.srtPath);
            job.setTtsStatus(result.status);

            if ("completed".equals(result.status)) {
                job.setStatus(VideoJobEntity.JobStatus.TTS_COMPLETED);
            } else {
                job.setStatus(VideoJobEntity.JobStatus.FAILED);
            }

            VideoJobEntity updated = videoJobRepo.save(job);
            return ResponseEntity.ok(updated);

        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{videoId}/process-video")
    public ResponseEntity<?> processVideo(@PathVariable String videoId) {
        try {
            VideoJobEntity job = videoJobRepo.findByVideoId(videoId)
                    .orElseThrow(() -> new IllegalArgumentException("Job not found"));

            if (job.getTtsWavPath() == null || job.getVideoTemplateName() == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "TTS audio and video template required"));
            }

            // 비디오 처리 시작
            job.setResolveStatus("processing");
            videoJobRepo.save(job);

            // Resolve 어셈블리 요청 생성
            VideoTemplateService.VideoAssemblyRequest assemblyRequest = new VideoTemplateService.VideoAssemblyRequest();
            assemblyRequest.jobId = job.getVideoId();
            assemblyRequest.templateName = job.getVideoTemplateName();
            assemblyRequest.audioPath = job.getTtsWavPath();
            assemblyRequest.videoPath = job.getSourceVideoPath();
            assemblyRequest.subtitlePath = job.getSubtitlesPath();

            // 비디오 어셈블리 실행
            VideoTemplateService.VideoAssemblyResult result = videoTemplateService.assembleVideo(assemblyRequest);

            // 결과 업데이트
            job.setResolveScriptPath(result.scriptPath);
            job.setResolveProjectName(result.projectName);
            job.setResolveStatus(result.status);

            if ("completed".equals(result.status)) {
                job.setStatus(VideoJobEntity.JobStatus.VIDEO_COMPLETED);
            } else {
                job.setStatus(VideoJobEntity.JobStatus.FAILED);
            }

            VideoJobEntity updated = videoJobRepo.save(job);
            return ResponseEntity.ok(updated);

        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{videoId}/process-complete")
    public ResponseEntity<?> processComplete(@PathVariable String videoId) {
        try {
            VideoJobEntity job = videoJobRepo.findByVideoId(videoId)
                    .orElseThrow(() -> new IllegalArgumentException("Job not found"));

            // 전체 파이프라인 실행
            CompleteProcessResult result = orchestrationService.processCompleteJob(job);

            return ResponseEntity.ok(Map.of(
                "status", result.status,
                "ttsPath", result.ttsPath,
                "subtitlesPath", result.subtitlesPath,
                "resolveScript", result.resolveScript,
                "error", result.error
            ));

        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/{videoId}")
    public ResponseEntity<?> deleteJob(@PathVariable String videoId) {
        VideoJobEntity job = videoJobRepo.findByVideoId(videoId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found"));

        videoJobRepo.delete(job);
        return ResponseEntity.ok(Map.of("message", "Job deleted"));
    }

    // DTOs
    public static class CreateJobRequest {
        public String videoId;
        public String title;
        public String scriptText;
        public String scriptTemplateName;
        public String ttsTemplateName;
        public String videoTemplateName;
        public String sourceVideoPath;
    }
}