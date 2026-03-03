package com.project.modules.automation.app.services;

import com.project.modules.automation.adapter.persistence.*;
import org.springframework.stereotype.Service;

@Service
public class TemplateOrchestrationService {
    
    private final VideoJobJpaRepository videoJobRepo;
    private final TtsTemplateService ttsTemplateService;
    private final VideoTemplateService videoTemplateService;

    public TemplateOrchestrationService(
            VideoJobJpaRepository videoJobRepo,
            TtsTemplateService ttsTemplateService,
            VideoTemplateService videoTemplateService) {
        this.videoJobRepo = videoJobRepo;
        this.ttsTemplateService = ttsTemplateService;
        this.videoTemplateService = videoTemplateService;
    }

    /**
     * 전체 템플릿 파이프라인 실행
     * 1. TTS 합성
     * 2. 비디오 어셈블리
     * 3. 결과 업데이트
     */
    public CompleteProcessResult processCompleteJob(VideoJobEntity job) {
        try {
            System.out.println("전체 파이프라인 시작: " + job.getVideoId());
            
            // 1. TTS 처리
            job.setTtsStatus("processing");
            job.setStatus(VideoJobEntity.JobStatus.PROCESSING);
            videoJobRepo.save(job);
            
            TtsTemplateService.TtsSynthesisResult ttsResult = ttsTemplateService.synthesizeText(
                    job.getScriptText(),
                    job.getTtsTemplateName(),
                    job.getVideoId()
            );
            
            if (!"completed".equals(ttsResult.status)) {
                job.setStatus(VideoJobEntity.JobStatus.FAILED);
                videoJobRepo.save(job);
                return new CompleteProcessResult(
                        "failed", null, null, null, "TTS synthesis failed: " + ttsResult.error
                );
            }
            
            // TTS 결과 저장
            job.setTtsWavPath(ttsResult.wavPath);
            job.setSubtitlesPath(ttsResult.srtPath);
            job.setTtsStatus("completed");
            job.setStatus(VideoJobEntity.JobStatus.TTS_COMPLETED);
            videoJobRepo.save(job);
            
            System.out.println("TTS 완료: " + ttsResult.wavPath);
            
            // 2. 비디오 어셈블리 처리
            if (job.getVideoTemplateName() != null) {
                job.setResolveStatus("processing");
                videoJobRepo.save(job);
                
                VideoTemplateService.VideoAssemblyRequest assemblyRequest = new VideoTemplateService.VideoAssemblyRequest();
                assemblyRequest.jobId = job.getVideoId();
                assemblyRequest.templateName = job.getVideoTemplateName();
                assemblyRequest.audioPath = ttsResult.wavPath;
                assemblyRequest.videoPath = job.getSourceVideoPath();
                assemblyRequest.subtitlePath = ttsResult.srtPath;
                
                VideoTemplateService.VideoAssemblyResult videoResult = videoTemplateService.assembleVideo(assemblyRequest);
                
                if (!"completed".equals(videoResult.status)) {
                    job.setStatus(VideoJobEntity.JobStatus.FAILED);
                    videoJobRepo.save(job);
                    return new CompleteProcessResult(
                            "failed", ttsResult.wavPath, ttsResult.srtPath, null, 
                            "Video assembly failed: " + videoResult.error
                    );
                }
                
                // 비디오 결과 저장
                job.setResolveScriptPath(videoResult.scriptPath);
                job.setResolveProjectName(videoResult.projectName);
                job.setResolveStatus("completed");
                job.setStatus(VideoJobEntity.JobStatus.VIDEO_COMPLETED);
                videoJobRepo.save(job);
                
                System.out.println("비디오 어셈블리 완료: " + videoResult.scriptPath);
                
                return new CompleteProcessResult(
                        "completed", 
                        ttsResult.wavPath, 
                        ttsResult.srtPath, 
                        videoResult.scriptPath, 
                        null
                );
            } else {
                // 비디오 템플릿이 없는 경우 TTS만 완료
                return new CompleteProcessResult(
                        "tts_only", 
                        ttsResult.wavPath, 
                        ttsResult.srtPath, 
                        null, 
                        null
                );
            }
            
        } catch (Exception e) {
            System.err.println("파이프라인 처리 실패: " + e.getMessage());
            e.printStackTrace();
            
            job.setStatus(VideoJobEntity.JobStatus.FAILED);
            videoJobRepo.save(job);
            
            return new CompleteProcessResult(
                    "failed", null, null, null, e.getMessage()
            );
        }
    }

    /**
     * 비디오 편집만 수행 (기존 TTS 산출물 사용)
     */
    public CompleteProcessResult processVideoOnly(VideoJobEntity job, String wavPath, String subtitlePath) {
        try {
            System.out.println("비디오 편집만 처리 시작: " + job.getVideoId());

            // 사전 상태 업데이트
            job.setStatus(VideoJobEntity.JobStatus.PROCESSING);
            job.setResolveStatus("processing");
            videoJobRepo.save(job);

            // 조립 요청 구성
            VideoTemplateService.VideoAssemblyRequest req = new VideoTemplateService.VideoAssemblyRequest();
            req.jobId = job.getVideoId();
            req.templateName = job.getVideoTemplateName();
            req.audioPath = wavPath;
            req.videoPath = job.getSourceVideoPath();
            req.subtitlePath = subtitlePath;

            VideoTemplateService.VideoAssemblyResult videoResult = videoTemplateService.assembleVideo(req);
            if (!"completed".equals(videoResult.status)) {
                job.setStatus(VideoJobEntity.JobStatus.FAILED);
                videoJobRepo.save(job);
                return new CompleteProcessResult(
                        "failed", wavPath, subtitlePath, null,
                        "Video assembly failed: " + videoResult.error
                );
            }

            job.setResolveScriptPath(videoResult.scriptPath);
            job.setResolveProjectName(videoResult.projectName);
            job.setResolveStatus("completed");
            job.setStatus(VideoJobEntity.JobStatus.VIDEO_COMPLETED);
            videoJobRepo.save(job);

            System.out.println("비디오 편집만 처리 완료: " + videoResult.scriptPath);

            return new CompleteProcessResult(
                    "completed",
                    wavPath,
                    subtitlePath,
                    videoResult.scriptPath,
                    null
            );
        } catch (Exception e) {
            System.err.println("비디오 편집만 처리 실패: " + e.getMessage());
            e.printStackTrace();
            job.setStatus(VideoJobEntity.JobStatus.FAILED);
            videoJobRepo.save(job);
            return new CompleteProcessResult("failed", null, null, null, e.getMessage());
        }
    }

    /**
     * Reddit 포스트를 비디오 잡으로 변환
     */
    public VideoJobEntity createJobFromRedditPost(RedditPostEntity post, String scriptText, 
                                                  String ttsTemplateName, String videoTemplateName) {
        try {
            VideoJobEntity job = new VideoJobEntity();
            job.setVideoId(post.getRedditId() != null ? post.getRedditId() : "reddit_" + post.getId());
            job.setTitle(post.getTitle());
            job.setScriptText(scriptText);
            job.setTtsTemplateName(ttsTemplateName);
            job.setVideoTemplateName(videoTemplateName);
            job.setSourceVideoPath(post.getDownloadPath());
            job.setStatus(VideoJobEntity.JobStatus.PENDING);

            return videoJobRepo.save(job);
            
        } catch (Exception e) {
            System.err.println("Reddit 포스트 변환 실패: " + e.getMessage());
            throw new RuntimeException("Failed to create job from Reddit post", e);
        }
    }

    /**
     * 템플릿 조합 검증
     */
    public boolean validateTemplateCombo(String scriptTemplate, String ttsTemplate, String videoTemplate) {
        try {
            // 기본 존재 여부 확인
            if (ttsTemplate != null && ttsTemplateService.getTemplateByName(ttsTemplate).isEmpty()) {
                return false;
            }
            
            if (videoTemplate != null && videoTemplateService.getTemplateByName(videoTemplate).isEmpty()) {
                return false;
            }
            
            // 추가 검증 로직 (예: 호환성 확인)
            // 예: 숏폼 스크립트 + 롱폼 비디오 템플릿 조합 방지 등
            
            return true;
            
        } catch (Exception e) {
            System.err.println("템플릿 조합 검증 실패: " + e.getMessage());
            return false;
        }
    }

    public static class CompleteProcessResult {
        public final String status;
        public final String ttsPath;
        public final String subtitlesPath;
        public final String resolveScript;
        public final String error;

        public CompleteProcessResult(String status, String ttsPath, String subtitlesPath, String resolveScript, String error) {
            this.status = status;
            this.ttsPath = ttsPath;
            this.subtitlesPath = subtitlesPath;
            this.resolveScript = resolveScript;
            this.error = error;
        }
    }
}
