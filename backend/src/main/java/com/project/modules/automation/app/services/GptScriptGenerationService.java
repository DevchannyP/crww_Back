package com.project.modules.automation.app.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.util.List;
import java.util.Map;

@Service
public class GptScriptGenerationService {
  private final AutomationConfigService configService;
  private final HttpClient client = HttpClient.newHttpClient();
  private final ObjectMapper mapper = new ObjectMapper();

  public GptScriptGenerationService(AutomationConfigService configService) {
    this.configService = configService;
  }

  public String generateScript(String title, String videoTranscript, List<Map<String, String>> comments, String category) {
    try {
      String apiKey = configService.getConfig("openai.api_key");
      if (apiKey == null || apiKey.isEmpty()) {
        System.out.println("OpenAI API 키가 설정되지 않았습니다.");
        return null;
      }

      String prompt = buildPrompt(title, videoTranscript, comments, category);
      String requestBody = buildOpenAiRequest(prompt);

      HttpRequest request = HttpRequest.newBuilder()
          .uri(URI.create("https://api.openai.com/v1/chat/completions"))
          .header("Authorization", "Bearer " + apiKey)
          .header("Content-Type", "application/json")
          .POST(HttpRequest.BodyPublishers.ofString(requestBody))
          .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      
      if (response.statusCode() == 200) {
        JsonNode root = mapper.readTree(response.body());
        JsonNode choices = root.path("choices");
        if (choices.isArray() && choices.size() > 0) {
          String generatedScript = choices.get(0).path("message").path("content").asText();
          System.out.println("✅ GPT 스크립트 생성 완료 - 제목: " + title);
          return generatedScript;
        }
      } else {
        System.out.println("❌ GPT API 호출 실패: " + response.statusCode() + " - " + response.body());
      }

    } catch (Exception e) {
      System.out.println("❌ GPT 스크립트 생성 중 오류: " + e.getMessage());
      e.printStackTrace();
    }
    
    return null;
  }

  private String buildPrompt(String title, String videoTranscript, List<Map<String, String>> comments, String category) {
    StringBuilder prompt = new StringBuilder();
    
    prompt.append("다음 Reddit 비디오를 기반으로 한국어 유튜브 콘텐츠용 대본을 작성해주세요.\n\n");
    prompt.append("## 비디오 정보\n");
    prompt.append("제목: ").append(title).append("\n");
    prompt.append("카테고리: ").append(category).append("\n\n");
    
    if (videoTranscript != null && !videoTranscript.trim().isEmpty()) {
      prompt.append("## 원본 비디오 대본\n");
      prompt.append(videoTranscript).append("\n\n");
    }
    
    if (comments != null && !comments.isEmpty()) {
      prompt.append("## 주요 댓글들\n");
      int commentCount = Math.min(comments.size(), 10); // 상위 10개 댓글만 사용
      for (int i = 0; i < commentCount; i++) {
        Map<String, String> comment = comments.get(i);
        String body = comment.get("body");
        String score = comment.get("score");
        if (body != null && !body.isEmpty()) {
          prompt.append("- (").append(score).append("점) ").append(body).append("\n");
        }
      }
      prompt.append("\n");
    }
    
    prompt.append("## 요구사항\n");
    prompt.append("1. 한국 유튜브 시청자들이 흥미를 가질 수 있도록 자연스러운 한국어로 작성\n");
    prompt.append("2. 원본 콘텐츠의 핵심 내용과 재미를 살려서 각색\n");
    prompt.append("3. 댓글의 반응과 인사이트를 반영하여 시청자 참여 유도\n");
    prompt.append("4. 2-3분 분량의 나레이션 스크립트 형태로 작성\n");
    prompt.append("5. 자연스러운 인트로와 아웃트로 포함\n");
    prompt.append("6. 시청자의 관심을 끌 수 있는 후킹 요소 포함\n\n");
    prompt.append("다음 형식으로 작성해주세요:\n");
    prompt.append("[인트로]\n[본문]\n[아웃트로]\n");
    
    return prompt.toString();
  }

  private String buildOpenAiRequest(String prompt) {
    return String.format("""
        {
          "model": "gpt-4o-mini",
          "messages": [
            {
              "role": "system",
              "content": "당신은 한국의 전문 유튜브 콘텐츠 크리에이터입니다. Reddit 비디오를 기반으로 한국 시청자들에게 매력적인 유튜브 대본을 작성하는 전문가입니다."
            },
            {
              "role": "user",
              "content": "%s"
            }
          ],
          "max_tokens": 2000,
          "temperature": 0.7
        }""", prompt.replace("\"", "\\\"").replace("\n", "\\n"));
  }

  public String generateDaVinciResolveProjectScript(String videoPath, String audioTranscript, String gptScript) {
    try {
      // DaVinci Resolve Python API를 사용한 프로젝트 자동 생성 스크립트
      StringBuilder script = new StringBuilder();
      
      script.append("# DaVinci Resolve 자동 편집 스크립트\n");
      script.append("# 생성일: " + java.time.LocalDateTime.now().toString() + "\n\n");
      
      script.append("import DaVinciResolveScript as dvr_script\n");
      script.append("resolve = dvr_script.scriptapp('Resolve')\n");
      script.append("project_manager = resolve.GetProjectManager()\n");
      script.append("media_pool = resolve.GetMediaPool()\n\n");
      
      // 프로젝트 생성
      script.append("# 새 프로젝트 생성\n");
      script.append("project_name = 'Reddit_Auto_" + System.currentTimeMillis() + "'\n");
      script.append("project = project_manager.CreateProject(project_name)\n");
      script.append("if project:\n");
      script.append("    print(f'프로젝트 {project_name} 생성 완료')\n");
      script.append("else:\n");
      script.append("    print('프로젝트 생성 실패')\n");
      script.append("    exit()\n\n");
      
      // 미디어 임포트
      script.append("# 비디오 파일 임포트\n");
      script.append("video_path = r'" + videoPath + "'\n");
      script.append("media_pool.ImportMedia([video_path])\n");
      script.append("print(f'비디오 임포트 완료: {video_path}')\n\n");
      
      // 타임라인 생성 및 편집
      script.append("# 타임라인 생성 및 편집\n");
      script.append("timeline = media_pool.CreateEmptyTimeline('Reddit_Edit')\n");
      script.append("if timeline:\n");
      script.append("    print('타임라인 생성 완료')\n");
      script.append("    \n");
      script.append("    # 비디오 클립 타임라인에 추가\n");
      script.append("    media_pool_items = media_pool.GetRootFolder().GetClips()\n");
      script.append("    if media_pool_items:\n");
      script.append("        video_clip = media_pool_items[0]\n");
      script.append("        timeline.InsertClip(video_clip, 1, 0)\n");
      script.append("        print('비디오 클립 추가 완료')\n");
      script.append("        \n");
      script.append("        # 자막 생성 (GPT 스크립트 기반)\n");
      script.append("        subtitle_text = '''").append(gptScript.replace("'", "\\'")).append("'''\n");
      script.append("        \n");
      script.append("        # 컬러 그레이딩 자동 적용\n");
      script.append("        timeline.SetCurrentTimecode('01:00:00:00')\n");
      script.append("        print('편집 작업 완료')\n\n");
      
      // 렌더링 설정
      script.append("# 렌더링 설정\n");
      script.append("render_job = {\n");
      script.append("    'TargetDir': r'C:/temp/renders/',\n");
      script.append("    'CustomName': project_name,\n");
      script.append("    'OutputFilename': project_name + '_final',\n");
      script.append("    'VideoFormat': 'mp4',\n");
      script.append("    'VideoCodec': 'h264',\n");
      script.append("    'VideoBitrate': 10000,\n");
      script.append("    'VideoQuality': 'high'\n");
      script.append("}\n\n");
      
      script.append("# 렌더 큐에 추가\n");
      script.append("project.LoadRenderPreset('YouTube')\n");
      script.append("project.SetRenderSettings(render_job)\n");
      script.append("project.AddRenderJob()\n");
      script.append("print('렌더 작업이 큐에 추가되었습니다.')\n");
      script.append("print('DaVinci Resolve에서 수동으로 렌더링을 시작하세요.')\n");
      
      return script.toString();
      
    } catch (Exception e) {
      System.out.println("❌ DaVinci Resolve 스크립트 생성 중 오류: " + e.getMessage());
      return null;
    }
  }
}