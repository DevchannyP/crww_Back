package com.project.modules.automation.app.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.automation.adapter.persistence.VideoJobEventJpaRepository;
import com.project.modules.automation.adapter.persistence.VideoJobEventEntity;
import com.project.modules.automation.adapter.persistence.VideoTemplateEntity;
import com.project.modules.automation.adapter.persistence.VideoTemplateJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * DaVinci Resolve 인터프리터 서비스 - Template-DSL을 실행하는 스크립트 생성
 */
@Service
public class DaVinciResolveService {
    
    private static final Logger logger = LoggerFactory.getLogger(DaVinciResolveService.class);
    
    private final VideoJobEventJpaRepository eventRepo;
    private final VideoTemplateJpaRepository templateRepo;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    public DaVinciResolveService(VideoJobEventJpaRepository eventRepo, VideoTemplateJpaRepository templateRepo) {
        this.eventRepo = eventRepo;
        this.templateRepo = templateRepo;
    }
    
    /**
     * Template-DSL JSON을 DaVinci Resolve Python 스크립트로 변환
     */
    public Path generateResolveScript(String templateDslJson, ResolveProjectData projectData, Long sessionId) throws IOException {
        long startTime = System.currentTimeMillis();
        
        logEvent(sessionId, "RESOLVE_SCRIPT_START", "INFO", 0, "DaVinci Resolve 스크립트 생성 시작");
        
        try {
            // Template-DSL 파싱
            JsonNode templateDsl = objectMapper.readTree(templateDslJson);
            
            // 스크립트 생성
            String pythonScript = buildResolveScript(templateDsl, projectData, sessionId);
            
            // 스크립트 파일 저장
            Path scriptPath = Paths.get("tmp", "resolve", sessionId + "_resolve_script.py");
            Files.createDirectories(scriptPath.getParent());
            Files.write(scriptPath, pythonScript.getBytes("UTF-8"));
            
            long duration = System.currentTimeMillis() - startTime;
            logEventWithDuration(sessionId, "RESOLVE_SCRIPT_COMPLETE", "OK", 100, 
                "DaVinci Resolve 스크립트 생성 완료", duration);
            
            return scriptPath;
            
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            logErrorEvent(sessionId, "RESOLVE_SCRIPT_ERROR", "RESOLVE_001", e.getMessage(), duration);
            throw new IOException("DaVinci Resolve 스크립트 생성 실패: " + e.getMessage(), e);
        }
    }
    
    /**
     * ResolveProjectData 클래스
     */
    public static class ResolveProjectData {
        private String title;
        private String category;
        private String videoPath;
        private String audioPath;
        private String subtitlePath;
        private List<String> brollPaths = new ArrayList<>();
        private List<String> musicPaths = new ArrayList<>();
        private Map<String, Object> metadata = new HashMap<>();
        
        // Getters and setters
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        
        public String getVideoPath() { return videoPath; }
        public void setVideoPath(String videoPath) { this.videoPath = videoPath; }
        
        public String getAudioPath() { return audioPath; }
        public void setAudioPath(String audioPath) { this.audioPath = audioPath; }
        
        public String getSubtitlePath() { return subtitlePath; }
        public void setSubtitlePath(String subtitlePath) { this.subtitlePath = subtitlePath; }
        
        public List<String> getBrollPaths() { return brollPaths; }
        public void setBrollPaths(List<String> brollPaths) { this.brollPaths = brollPaths; }
        
        public List<String> getMusicPaths() { return musicPaths; }
        public void setMusicPaths(List<String> musicPaths) { this.musicPaths = musicPaths; }
        
        public Map<String, Object> getMetadata() { return metadata; }
        public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }
    }
    
    /**
     * Template-DSL을 기반으로 Python 스크립트 생성
     */
    private String buildResolveScript(JsonNode templateDsl, ResolveProjectData projectData, Long sessionId) {
        StringBuilder script = new StringBuilder();
        
        // 스크립트 헤더
        script.append("#!/usr/bin/env python3\n");
        script.append("# -*- coding: utf-8 -*-\n");
        script.append("\"\"\"DaVinci Resolve 자동화 스크립트\"\"\"\n");
        script.append("# 생성일: ").append(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)).append("\n");
        script.append("# 세션 ID: ").append(sessionId).append("\n\n");
        
        script.append("import sys\nimport os\nfrom pathlib import Path\n");
        script.append("try:\n    import DaVinciResolveScript as dvr_script\nexcept ImportError:\n    print('DaVinci Resolve API를 찾을 수 없습니다.')\n    sys.exit(1)\n\n");
        
        // Template-DSL 파싱 정보
        JsonNode brand = templateDsl.get("brand");
        JsonNode timeline = templateDsl.get("timeline");
        JsonNode audioPolicy = templateDsl.get("audioPolicy");
        JsonNode scenes = templateDsl.get("scenes");
        JsonNode render = templateDsl.get("render");
        
        // 메인 함수 시작
        script.append("def create_project():\n");
        script.append("    \"\"\"DaVinci Resolve 프로젝트 생성 및 구성\"\"\"\n");
        script.append("    try:\n");
        script.append("        # DaVinci Resolve 연결\n");
        script.append("        resolve = dvr_script.scriptapp('Resolve')\n");
        script.append("        if not resolve:\n");
        script.append("            print('DaVinci Resolve에 연결할 수 없습니다.')\n");
        script.append("            return False\n\n");
        
        // 프로젝트 생성
        String projectName = String.format("%s_%s_%s", 
            projectData.getCategory() != null ? projectData.getCategory() : "Unknown",
            LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")),
            sessionId);
        
        script.append("        # 프로젝트 생성\n");
        script.append("        project_manager = resolve.GetProjectManager()\n");
        script.append("        project_name = '").append(projectName).append("'\n");
        script.append("        project = project_manager.CreateProject(project_name)\n");
        script.append("        if not project:\n");
        script.append("            project = project_manager.LoadProject(project_name)\n");
        script.append("        if not project:\n");
        script.append("            print(f'프로젝트 생성/로드 실패: {project_name}')\n");
        script.append("            return False\n\n");
        
        // 프로젝트 설정
        if (timeline != null) {
            String resolution = timeline.has("res") ? timeline.get("res").asText() : "1080x1920";
            int fps = timeline.has("fps") ? timeline.get("fps").asInt() : 30;
            
            String[] resParts = resolution.split("x");
            script.append("        # 프로젝트 설정\n");
            script.append("        project.SetSetting('timelineResolutionWidth', '").append(resParts[0]).append("')\n");
            script.append("        project.SetSetting('timelineResolutionHeight', '").append(resParts[1]).append("')\n");
            script.append("        project.SetSetting('timelineFrameRate', '").append(fps).append("')\n");
        }
        
        // 미디어 풀 및 타임라인 생성
        script.append("        # 미디어 풀 및 타임라인 생성\n");
        script.append("        media_pool = project.GetMediaPool()\n");
        script.append("        root_folder = media_pool.GetRootFolder()\n");
        
        String timelineName = projectData.getTitle() != null ? 
            sanitizeTimelineName(projectData.getTitle()) + "_Timeline" : 
            "AutoGen_Timeline";
        script.append("        timeline = media_pool.CreateEmptyTimeline('").append(timelineName).append("')\n");
        script.append("        if not timeline:\n");
        script.append("            print('타임라인 생성 실패')\n");
        script.append("            return False\n\n");
        
        // 미디어 임포트
        script.append("        # 미디어 임포트\n");
        script.append("        media_files = []\n");
        
        if (projectData.getVideoPath() != null) {
            script.append("        if os.path.exists('").append(projectData.getVideoPath().replace("\\", "\\\\")).append("'):\n");
            script.append("            media_files.append('").append(projectData.getVideoPath().replace("\\", "\\\\")).append("')\n");
        }
        
        if (projectData.getAudioPath() != null) {
            script.append("        if os.path.exists('").append(projectData.getAudioPath().replace("\\", "\\\\")).append("'):\n");
            script.append("            media_files.append('").append(projectData.getAudioPath().replace("\\", "\\\\")).append("')\n");
        }
        
        for (String brollPath : projectData.getBrollPaths()) {
            script.append("        if os.path.exists('").append(brollPath.replace("\\", "\\\\")).append("'):\n");
            script.append("            media_files.append('").append(brollPath.replace("\\", "\\\\")).append("')\n");
        }
        
        for (String musicPath : projectData.getMusicPaths()) {
            script.append("        if os.path.exists('").append(musicPath.replace("\\", "\\\\")).append("'):\n");
            script.append("            media_files.append('").append(musicPath.replace("\\", "\\\\")).append("')\n");
        }
        
        script.append("        \n");
        script.append("        if media_files:\n");
        script.append("            imported_clips = media_pool.ImportMedia(media_files)\n");
        script.append("            print(f'임포트된 클립 수: {len(imported_clips) if imported_clips else 0}')\n");
        script.append("        else:\n");
        script.append("            print('임포트할 미디어 파일이 없습니다.')\n");
        script.append("            return False\n\n");
        
        // 타임라인에 클립 배치
        script.append("        # 타임라인에 클립 배치\n");
        script.append("        project.SetCurrentTimeline(timeline)\n");
        script.append("        try:\n");
        script.append("            timeline.SetTrackCount('video', 2)\n");
        script.append("            timeline.SetTrackCount('audio', 4)\n");
        script.append("        except Exception as _:\n");
        script.append("            pass\n");
        
        // 메인 비디오/오디오 클립 추가
        if (projectData.getVideoPath() != null) {
            script.append("        # 메인 비디오 클립 추가\n");
            script.append("        video_clips = [clip for clip in imported_clips if clip.GetClipProperty('File Path').endswith('.mp4') or clip.GetClipProperty('File Path').endswith('.mov')]\n");
            script.append("        if video_clips:\n");
            script.append("            timeline.InsertGeneratorIntoTimeline('Solid Color', 'Video 1', 0)\n");
            script.append("            media_pool.AppendToTimeline(video_clips[:1])\n");
            script.append("            print('메인 비디오 클립 추가 완료')\n\n");
        }
        
        if (projectData.getAudioPath() != null) {
            script.append("        # 오디오 클립 추가\n");
            script.append("        audio_clips = [clip for clip in imported_clips if clip.GetClipProperty('File Path').endswith('.wav') or clip.GetClipProperty('File Path').endswith('.mp3')]\n");
            script.append("        if audio_clips:\n");
            script.append("            media_pool.AppendToTimeline(audio_clips[:1])\n");
            script.append("            print('오디오 클립 추가 완료')\n\n");
        }
        
        // 자막 처리
        if (projectData.getSubtitlePath() != null) {
            script.append("        # 자막 임포트\n");
            script.append("        subtitle_path = '").append(projectData.getSubtitlePath().replace("\\", "\\\\")).append("'\n");
            script.append("        if os.path.exists(subtitle_path):\n");
            script.append("            try:\n");
            script.append("                timeline.ImportSubtitle(subtitle_path, 0)\n");
            script.append("                print('자막 임포트 완료')\n");
            script.append("            except Exception as e:\n");
            script.append("                print(f'자막 임포트 실패: {e}')\n\n");
        }
        
        // 씬별 처리 (scenes 배열이 있는 경우)
        if (scenes != null && scenes.isArray()) {
            script.append("        # 씬별 효과 적용\n");
            for (int i = 0; i < scenes.size(); i++) {
                JsonNode scene = scenes.get(i);
                if (scene.has("title")) {
                    JsonNode titleNode = scene.get("title");
                    String titleText = titleNode.has("text") ? titleNode.get("text").asText() : "";
                    String titlePreset = titleNode.has("preset") ? titleNode.get("preset").asText() : "bigPunch";
                    
                    script.append("        # 씬 ").append(i + 1).append(" - 타이틀 추가\n");
                    script.append("        try:\n");
                    script.append("            title_text = '").append(titleText.replace("'", "\\'")).append("'\n");
                    script.append("            # 간단한 텍스트 클립 추가 (실제 구현에서는 Fusion 타이틀 사용)\n");
                    script.append("            timeline.InsertGeneratorIntoTimeline('Text', 'Video 2', ").append(i * 300).append(")\n");
                    script.append("            print(f'타이틀 추가: {title_text}')\n");
                    script.append("        except Exception as e:\n");
                    script.append("            print(f'타이틀 추가 실패: {e}')\n\n");
                }
            }
        }
        
        // 렌더 설정
        if (render != null) {
            String format = render.has("format") ? render.get("format").asText() : "mp4";
            String codec = render.has("codec") ? render.get("codec").asText() : "h264";
            String preset = render.has("preset") ? render.get("preset").asText() : "YouTube";
            String filename = render.has("filename") ? render.get("filename").asText() : "output_{sessionId}.mp4";
            filename = filename.replace("{sessionId}", sessionId.toString());
            
            script.append("        # 렌더 설정\n");
            script.append("        render_settings = {\n");
            script.append("            'TargetDir': os.path.abspath('tmp/renders/").append(sessionId).append("'),\n");
            script.append("            'CustomName': '").append(filename).append("',\n");
            script.append("            'Format': '").append(format).append("',\n");
            script.append("            'Codec': '").append(codec).append("'\n");
            script.append("        }\n");
            script.append("        \n");
            script.append("        # 렌더 디렉토리 생성\n");
            script.append("        os.makedirs(render_settings['TargetDir'], exist_ok=True)\n");
            script.append("        \n");
            script.append("        # 렌더 설정 적용\n");
            script.append("        project.SetRenderSettings(render_settings)\n");
            script.append("        print('렌더 설정 완료')\n\n");
        }
        
        // 렌더 시작 (선택사항)
        script.append("        # 렌더 큐에 추가 (실제 렌더는 수동으로 시작)\n");
        script.append("        project.AddRenderJob()\n");
        script.append("        print('렌더 작업이 큐에 추가되었습니다.')\n");
        script.append("        \n");
        script.append("        # 자동 렌더 시작 (주석 해제하여 활성화)\n");
        script.append("        # project.StartRendering()\n");
        script.append("        # print('렌더 시작됨')\n\n");
        
        script.append("        # 프로젝트 DRP 내보내기\n");
        script.append("        try:\n");
        script.append("            export_dir = os.path.abspath('tmp/resolve_exports/" + sessionId + "')\n");
        script.append("            os.makedirs(export_dir, exist_ok=True)\n");
        script.append("            project_manager.ExportProject(project.GetName(), os.path.join(export_dir, project.GetName() + '.drp'))\n");
        script.append("            print('프로젝트 DRP 내보내기 완료')\n");
        script.append("        except Exception as e:\n");
        script.append("            print('DRP 내보내기 실패:', e)\n");
        script.append("        print(f'✅ DaVinci Resolve 프로젝트 생성 완료: {project_name}')\n");
        script.append("        return True\n\n");
        
        script.append("    except Exception as e:\n");
        script.append("        print(f'❌ DaVinci Resolve 프로젝트 생성 실패: {e}')\n");
        script.append("        import traceback\n");
        script.append("        traceback.print_exc()\n");
        script.append("        return False\n\n");
        
        // 메인 실행부
        script.append("if __name__ == '__main__':\n");
        script.append("    print('🚀 DaVinci Resolve 자동화 스크립트 실행 시작...')\n");
        script.append("    success = create_project()\n");
        script.append("    if success:\n");
        script.append("        print('🎉 스크립트 실행 완료!')\n");
        script.append("        sys.exit(0)\n");
        script.append("    else:\n");
        script.append("        print('❌ 스크립트 실행 실패')\n");
        script.append("        sys.exit(1)\n");
        
        return script.toString();
    }
    
    /**
     * 기본 Template-DSL 생성
     */
    public String createDefaultTemplateDsl(String title, String category) {
        Map<String, Object> template = new HashMap<>();
        template.put("version", "2.0");
        
        // Brand 설정
        Map<String, Object> brand = new HashMap<>();
        brand.put("name", "default");
        brand.put("font", "Noto Sans KR");
        brand.put("colorPrimary", "#08F");
        
        Map<String, Object> captionStyle = new HashMap<>();
        captionStyle.put("fontSize", 62);
        captionStyle.put("stroke", true);
        captionStyle.put("strokeWidth", 3);
        captionStyle.put("shadow", true);
        
        brand.put("captionStyle", captionStyle);
        
        Map<String, Integer> safeMargin = new HashMap<>();
        safeMargin.put("l", 80);
        safeMargin.put("r", 80);
        safeMargin.put("t", 150);
        safeMargin.put("b", 220);
        brand.put("safeMargin", safeMargin);
        
        template.put("brand", brand);
        
        // Timeline 설정
        Map<String, Object> timeline = new HashMap<>();
        timeline.put("name", "auto_" + title);
        timeline.put("res", "1080x1920");
        timeline.put("fps", 30);
        template.put("timeline", timeline);
        
        // Audio Policy 설정
        Map<String, Object> audioPolicy = new HashMap<>();
        audioPolicy.put("voiceLUFS", -16);
        audioPolicy.put("tp", -1.5);
        audioPolicy.put("musicDuckDb", -14);
        audioPolicy.put("duckDynamic", true);
        
        Map<String, Object> deEsser = new HashMap<>();
        deEsser.put("freq", 6500);
        deEsser.put("ratio", 3.0);
        audioPolicy.put("deEsser", deEsser);
        
        Map<String, Object> noiseGate = new HashMap<>();
        noiseGate.put("threshDb", -40);
        noiseGate.put("releaseMs", 180);
        audioPolicy.put("noiseGate", noiseGate);
        
        template.put("audioPolicy", audioPolicy);
        
        // Scenes 설정
        List<Map<String, Object>> scenes = new ArrayList<>();
        
        Map<String, Object> introScene = new HashMap<>();
        introScene.put("id", "intro");
        introScene.put("duration", "auto");
        
        Map<String, Object> broll = new HashMap<>();
        broll.put("keywords", Arrays.asList("topic", "hook"));
        
        Map<String, Object> transition = new HashMap<>();
        transition.put("type", "cross");
        transition.put("frames", 12);
        broll.put("transition", transition);
        
        introScene.put("broll", broll);
        
        Map<String, Object> titleObj = new HashMap<>();
        titleObj.put("preset", "bigPunch");
        titleObj.put("text", "{title}");
        titleObj.put("pos", "start+0.8s");
        titleObj.put("dur", "1.8s");
        introScene.put("title", titleObj);
        
        Map<String, Object> captions = new HashMap<>();
        captions.put("from", "srt");
        introScene.put("captions", captions);
        
        scenes.add(introScene);
        
        Map<String, Object> bodyScene = new HashMap<>();
        bodyScene.put("id", "body");
        bodyScene.put("repeat", "per-paragraph");
        
        Map<String, Object> bodyBroll = new HashMap<>();
        bodyBroll.put("keywords", Arrays.asList("concept", "emotion:uplift"));
        bodyBroll.put("lcut", true);
        bodyBroll.put("jcut", true);
        bodyScene.put("broll", bodyBroll);
        
        scenes.add(bodyScene);
        
        template.put("scenes", scenes);
        
        // Render 설정
        Map<String, Object> render = new HashMap<>();
        render.put("format", "mp4");
        render.put("codec", "h264");
        render.put("preset", "YouTube");
        render.put("filename", "out_{sessionId}.mp4");
        template.put("render", render);
        
        try {
            return objectMapper.writeValueAsString(template);
        } catch (Exception e) {
            logger.error("기본 Template-DSL 생성 실패", e);
            return "{}";
        }
    }
    
    /**
     * 타임라인 이름 정제 (특수문자 제거)
     */
    private String sanitizeTimelineName(String name) {
        return name.replaceAll("[^a-zA-Z0-9가-힣 _-]", "").trim();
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
