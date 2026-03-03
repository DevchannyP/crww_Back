package com.project.modules.automation.app.services;

import com.project.modules.automation.adapter.persistence.*;
import com.project.config.TemplateConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
public class VideoTemplateService {
    
    private final VideoTemplateJpaRepository templateRepo;
    private final ObjectMapper objectMapper;
    private final TemplateConfig templateConfig;

    public VideoTemplateService(VideoTemplateJpaRepository templateRepo, ObjectMapper objectMapper, TemplateConfig templateConfig) {
        this.templateRepo = templateRepo;
        this.objectMapper = objectMapper;
        this.templateConfig = templateConfig;
    }

    public List<VideoTemplateEntity> getAllTemplates() {
        return templateRepo.findAll();
    }
    
    /**
     * 중복된 VideoTemplate을 정리합니다 (가장 최근 것만 남기고 나머지 삭제)
     * 주의: 이 메서드는 개발/테스트 환경에서만 사용하세요
     */
    public void cleanupDuplicateTemplates() {
        System.out.println("🧹 VideoTemplate 중복 정리 시작...");
        
        List<VideoTemplateEntity> allTemplates = templateRepo.findAll();
        Map<String, List<VideoTemplateEntity>> groupedByName = allTemplates.stream()
            .filter(template -> template.getName() != null)
            .collect(java.util.stream.Collectors.groupingBy(VideoTemplateEntity::getName));
            
        int duplicatesRemoved = 0;
        
        for (Map.Entry<String, List<VideoTemplateEntity>> entry : groupedByName.entrySet()) {
            String name = entry.getKey();
            List<VideoTemplateEntity> templates = entry.getValue();
            
            if (templates.size() > 1) {
                System.out.println("중복된 VideoTemplate 발견: name='" + name + "', 개수=" + templates.size());
                
                // 가장 최신 것을 찾아서 제외하고 나머지 삭제
                VideoTemplateEntity latest = templates.stream()
                    .max((t1, t2) -> t1.getUpdatedAt().compareTo(t2.getUpdatedAt()))
                    .orElse(templates.get(0));
                    
                for (VideoTemplateEntity template : templates) {
                    if (!template.getId().equals(latest.getId())) {
                        System.out.println("중복 VideoTemplate 삭제: id=" + template.getId() + ", name=" + template.getName());
                        templateRepo.deleteById(template.getId());
                        duplicatesRemoved++;
                    }
                }
            }
        }
        
        System.out.println("🧹 VideoTemplate 중복 정리 완료: " + duplicatesRemoved + "개 삭제됨");
    }

    public Optional<VideoTemplateEntity> getTemplateByName(String name) {
        try {
            return templateRepo.findByName(name);
        } catch (org.springframework.dao.IncorrectResultSizeDataAccessException e) {
            System.err.println("경고: VideoTemplate name='" + name + "'에 대해 중복 결과 발견. 첫 번째 결과 반환");
            // 중복 데이터가 있는 경우 findAll로 가져와서 첫 번째 것 반환
            List<VideoTemplateEntity> allTemplates = templateRepo.findAll();
            return allTemplates.stream()
                .filter(template -> name.equals(template.getName()))
                .findFirst();
        }
    }

    public VideoTemplateEntity createTemplate(VideoTemplateEntity template) {
        try {
            if (templateRepo.existsByName(template.getName())) {
                throw new IllegalArgumentException("Template with name already exists: " + template.getName());
            }
            return templateRepo.save(template);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            // 동시성 문제로 중복 생성된 경우 기존 것 반환
            System.err.println("중복 VideoTemplate 생성 시도 감지: " + template.getName() + ", 기존 템플릿 반환");
            return templateRepo.findByName(template.getName())
                .orElseThrow(() -> new IllegalArgumentException("Template creation failed and existing template not found: " + template.getName()));
        }
    }

    public VideoTemplateEntity updateTemplate(Long id, VideoTemplateEntity template) {
        VideoTemplateEntity existing = templateRepo.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Template not found: " + id));
        
        existing.setTemplateJson(template.getTemplateJson());
        existing.setDescription(template.getDescription());
        existing.setResolution(template.getResolution());
        existing.setPlatform(template.getPlatform());
        existing.setAspectRatio(template.getAspectRatio());
        existing.setTargetDuration(template.getTargetDuration());
        existing.setRenderPreset(template.getRenderPreset());
        existing.setCodecPreset(template.getCodecPreset());
        existing.setBitrate(template.getBitrate());
        existing.setHasSubtitles(template.getHasSubtitles());
        existing.setFontFamily(template.getFontFamily());
        existing.setFontSize(template.getFontSize());
        existing.setCaptionStyle(template.getCaptionStyle());
        
        return templateRepo.save(existing);
    }

    public void deleteTemplate(Long id) {
        templateRepo.deleteById(id);
    }

    /**
     * DaVinci Resolve 프로젝트 생성
     */
    public VideoAssemblyResult assembleVideo(VideoAssemblyRequest request) {
        try {
            // 템플릿 로드
            VideoTemplateEntity template = getTemplateByName(request.templateName)
                .orElseThrow(() -> new IllegalArgumentException("Video template not found: " + request.templateName));

            // 작업 디렉토리 생성
            Path workDir = Paths.get(templateConfig.getPaths().getResolve(), request.jobId);
            Files.createDirectories(workDir);
            
            // Resolve 설정 JSON 생성
            Map<String, Object> resolveConfig = createResolveConfig(template, request, workDir);
            Path configPath = workDir.resolve("resolve_config.json");
            
            String configJson = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(resolveConfig);
            Files.writeString(configPath, configJson);
            
            // Resolve 스크립트 실행
            String scriptPath = generateResolveScript(resolveConfig, workDir);
            boolean success = executeResolveScript(configPath.toString());
            
            if (success) {
                return new VideoAssemblyResult(
                    scriptPath,
                    resolveConfig.get("project_name").toString(),
                    "completed",
                    null
                );
            } else {
                return new VideoAssemblyResult(
                    null,
                    null,
                    "failed",
                    "Resolve script execution failed"
                );
            }
            
        } catch (Exception e) {
            e.printStackTrace();
            return new VideoAssemblyResult(
                null,
                null,
                "failed",
                e.getMessage()
            );
        }
    }

    private Map<String, Object> createResolveConfig(VideoTemplateEntity template, VideoAssemblyRequest request, Path workDir) {
        Map<String, Object> config = new HashMap<>();
        
        // 기본 설정
        config.put("project_name", "AutoEdit_" + request.jobId);
        config.put("timeline_name", "Main_Timeline");
        
        // 미디어 파일 경로
        if (request.audioPath != null) {
            config.put("audio_path", request.audioPath);
        }
        if (request.videoPath != null) {
            config.put("video_path", request.videoPath);
        }
        if (request.subtitlePath != null) {
            config.put("subtitle_path", request.subtitlePath);
        }
        
        // 출력 설정
        config.put("output_dir", workDir.resolve("output").toString());
        config.put("output_name", request.jobId + "_final");
        
        // 템플릿 설정 적용
        config.put("render_preset", template.getRenderPreset());
        config.put("resolution", template.getResolution());
        config.put("platform", template.getPlatform());
        config.put("aspect_ratio", template.getAspectRatio());
        config.put("has_subtitles", template.getHasSubtitles());
        config.put("font_family", template.getFontFamily());
        config.put("font_size", template.getFontSize());
        config.put("caption_style", template.getCaptionStyle());
        
        // JSON 설정 병합
        if (template.getTemplateJson() != null) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> templateConfig = objectMapper.readValue(template.getTemplateJson(), Map.class);
                config.putAll(templateConfig);
            } catch (Exception e) {
                System.err.println("템플릿 JSON 파싱 실패: " + e.getMessage());
            }
        }
        
        return config;
    }

    private String generateResolveScript(Map<String, Object> config, Path workDir) throws IOException {
        // 동적 Python 스크립트 생성
        Path scriptPath = workDir.resolve("generated_resolve_script.py");
        
        StringBuilder scriptContent = new StringBuilder();
        scriptContent.append("#!/usr/bin/env python3\n");
        scriptContent.append("# 자동 생성된 DaVinci Resolve 스크립트\n\n");
        scriptContent.append("import json\nimport sys\nimport os\n\n");
        
        // 설정 로드 부분
        scriptContent.append("def main():\n");
        scriptContent.append("    try:\n");
        scriptContent.append("        print('DaVinci Resolve 프로젝트 시작...')\n");
        scriptContent.append("        \n");
        scriptContent.append("        # 실제 DaVinci Resolve API 호출 위치\n");
        scriptContent.append("        # import DaVinciResolveScript as dvr_script\n");
        scriptContent.append("        # resolve = dvr_script.scriptapp('Resolve')\n");
        scriptContent.append("        \n");
        
        // 프로젝트 생성 로직
        scriptContent.append("        project_name = '").append(config.get("project_name")).append("'\n");
        scriptContent.append("        print(f'프로젝트 생성: {project_name}')\n");
        scriptContent.append("        \n");
        
        // 미디어 임포트
        if (config.containsKey("audio_path")) {
            scriptContent.append("        audio_path = '").append(config.get("audio_path")).append("'\n");
            scriptContent.append("        print(f'오디오 임포트: {audio_path}')\n");
        }
        
        if (config.containsKey("subtitle_path")) {
            scriptContent.append("        subtitle_path = '").append(config.get("subtitle_path")).append("'\n");
            scriptContent.append("        print(f'자막 처리: {subtitle_path}')\n");
        }
        
        // 렌더 설정
        scriptContent.append("        render_preset = '").append(config.get("render_preset")).append("'\n");
        scriptContent.append("        print(f'렌더 프리셋: {render_preset}')\n");
        scriptContent.append("        \n");
        scriptContent.append("        print('프로젝트 생성 완료 (시뮬레이션)')\n");
        scriptContent.append("        return True\n");
        scriptContent.append("        \n");
        scriptContent.append("    except Exception as e:\n");
        scriptContent.append("        print(f'오류: {e}', file=sys.stderr)\n");
        scriptContent.append("        return False\n");
        scriptContent.append("\n");
        scriptContent.append("if __name__ == '__main__':\n");
        scriptContent.append("    success = main()\n");
        scriptContent.append("    sys.exit(0 if success else 1)\n");
        
        Files.writeString(scriptPath, scriptContent.toString());
        System.out.println("Resolve 스크립트 생성: " + scriptPath);
        
        return scriptPath.toString();
    }

    private boolean executeResolveScript(String configPath) {
        try {
            ProcessBuilder pb = new ProcessBuilder(
                templateConfig.getPaths().getPython(),
                "tools/resolve/resolve_project_template.py",
                "--config", configPath
            );
            
            pb.redirectErrorStream(true);
            Process process = pb.start();
            
            // 출력 로그 읽기
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    System.out.println("Resolve: " + line);
                }
            }
            
            boolean finished = process.waitFor(600, TimeUnit.SECONDS); // 10분 타임아웃
            
            if (finished && process.exitValue() == 0) {
                System.out.println("Resolve 스크립트 실행 성공");
                return true;
            } else {
                System.err.println("Resolve 스크립트 실행 실패, exit code: " + process.exitValue());
                return false;
            }
            
        } catch (Exception e) {
            System.err.println("Resolve 스크립트 실행 오류: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    public static class VideoAssemblyRequest {
        public String jobId;
        public String templateName;
        public String audioPath;
        public String videoPath;
        public String subtitlePath;
        public String outputDir;
    }

    public static class VideoAssemblyResult {
        public final String scriptPath;
        public final String projectName;
        public final String status;
        public final String error;

        public VideoAssemblyResult(String scriptPath, String projectName, String status, String error) {
            this.scriptPath = scriptPath;
            this.projectName = projectName;
            this.status = status;
            this.error = error;
        }
    }
}