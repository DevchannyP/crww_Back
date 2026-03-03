package com.project.modules.automation.app.services;

import com.project.modules.automation.adapter.persistence.AutomationConfigEntity;
import com.project.modules.automation.adapter.persistence.AutomationConfigJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class AutomationConfigService {
  private final AutomationConfigJpaRepository repo;

  public AutomationConfigService(AutomationConfigJpaRepository repo){ 
    this.repo = repo; 
    initializeDefaultConfigs();
  }

  @Transactional
  private void initializeDefaultConfigs() {
    // 현재 작업 디렉토리를 기준으로 안전한 기본 경로 설정
    String currentDir = System.getProperty("user.dir");
    String envBase = System.getenv("DOWNLOAD_BASE_PATH");
    String defaultBasePath;
    if (envBase != null && !envBase.trim().isEmpty()) {
      defaultBasePath = envBase.trim();
    } else {
      String os = System.getProperty("os.name", "").toLowerCase();
      java.io.File dDrive = new java.io.File("D:" + java.io.File.separator);
      if (os.contains("win") && dDrive.exists()) {
        defaultBasePath = "D:" + java.io.File.separator + "CrawlingSaas" + java.io.File.separator + "downloads";
      } else {
        defaultBasePath = currentDir + java.io.File.separator + "data" + java.io.File.separator + "downloads";
      }
    }
    if (!defaultBasePath.endsWith(java.io.File.separator)) {
      defaultBasePath = defaultBasePath + java.io.File.separator;
    }
    try { java.nio.file.Files.createDirectories(java.nio.file.Paths.get(defaultBasePath)); } catch (Exception ignore) {}
    
    Map<String, String> defaults = Map.of(
      "reddit.client_id", "pUsDUAmv0Qn71On-EN6GKA",
      "reddit.client_secret", "I0P2mleewkreD7XDTtsDA4z2cPtNVA",
      "reddit.user_agent", "JavaRedditCrawler/1.0 (by /u/crawling_saas)",
      "ytdlp.path", "C:\\Tools\\yt-dlp\\yt-dlp.exe",
      "ffmpeg.path", "ffmpeg",
      "python.path", "python",
      "download.base_path", defaultBasePath,
      "google.tts.api_key", "YOUR_GOOGLE_API_KEY"
    );
    
    System.out.println("🔧 AutomationConfigService 초기화: 기본 다운로드 경로 = " + defaultBasePath);

    for (Map.Entry<String, String> entry : defaults.entrySet()) {
      if (!repo.findByConfigKey(entry.getKey()).isPresent()) {
        var config = new AutomationConfigEntity();
        config.setConfigKey(entry.getKey());
        config.setConfigValue(entry.getValue());
        config.setDescription("Default configuration for " + entry.getKey());
        config.setIsEncrypted(entry.getKey().contains("secret") || entry.getKey().contains("api_key"));
        repo.save(config);
      }
    }
  }

  public String getConfig(String key) {
    return repo.findByConfigKey(key)
      .map(AutomationConfigEntity::getConfigValue)
      .orElse("");
  }

  public String getConfigOrDefault(String key, String defaultValue) {
    String value = getConfig(key);
    return (value != null && !value.trim().isEmpty()) ? value : defaultValue;
  }

  @Transactional
  public void setConfig(String key, String value) {
    var config = repo.findByConfigKey(key).orElse(new AutomationConfigEntity());
    config.setConfigKey(key);
    config.setConfigValue(value);
    repo.save(config);
  }

  public List<Map<String, Object>> getAllConfigs() {
    return repo.findAll().stream().map(this::toDto).toList();
  }

  /**
   * 북마크 파일 저장을 위한 기본 디렉토리 경로 반환
   */
  public String getBookmarkBaseDir() {
    String baseDir = getConfig("download.base_path");
    if (baseDir == null || baseDir.trim().isEmpty()) {
      // 기본값으로 현재 작업 디렉토리 하위 사용
      baseDir = System.getProperty("user.dir") + java.io.File.separator + "data" + java.io.File.separator + "downloads";
    }
    if (!baseDir.endsWith(java.io.File.separator)) {
      baseDir = baseDir + java.io.File.separator;
    }
    try { java.nio.file.Files.createDirectories(java.nio.file.Paths.get(baseDir)); } catch (Exception ignore) {}
    return baseDir;
  }

  /**
   * 다운로드 베이스 경로 표준화/보장 (트레일링 구분자 + 디렉터리 생성)
   */
  public String getDownloadBasePath() {
    String base = getConfig("download.base_path");
    if (base == null || base.trim().isEmpty()) {
      String current = System.getProperty("user.dir");
      String os = System.getProperty("os.name", "").toLowerCase();
      java.io.File dDrive = new java.io.File("D:" + java.io.File.separator);
      if (os.contains("win") && dDrive.exists()) {
        base = "D:" + java.io.File.separator + "CrawlingSaas" + java.io.File.separator + "downloads";
      } else {
        base = current + java.io.File.separator + "data" + java.io.File.separator + "downloads";
      }
    }
    if (!base.endsWith(java.io.File.separator)) {
      base = base + java.io.File.separator;
    }
    try { java.nio.file.Files.createDirectories(java.nio.file.Paths.get(base)); } catch (Exception ignore) {}
    return base;
  }

  private Map<String, Object> toDto(AutomationConfigEntity e) {
    Map<String, Object> dto = new LinkedHashMap<>();
    dto.put("id", e.getId());
    dto.put("key", e.getConfigKey());
    dto.put("value", e.getIsEncrypted() ? "***" : e.getConfigValue());
    dto.put("description", e.getDescription());
    dto.put("isEncrypted", e.getIsEncrypted());
    return dto;
  }
}
