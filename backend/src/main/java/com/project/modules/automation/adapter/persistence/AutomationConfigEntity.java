package com.project.modules.automation.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="automation_config")
public class AutomationConfigEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
  private String configKey; // reddit.client_id, reddit.client_secret, ytdlp.path, ffmpeg.path, etc.
  private String configValue;
  private String description;
  private Boolean isEncrypted;
  private Instant updatedAt = Instant.now();

  public Long getId(){return id;} public void setId(Long id){this.id=id;}
  public String getConfigKey(){return configKey;} public void setConfigKey(String configKey){this.configKey=configKey;}
  public String getConfigValue(){return configValue;} public void setConfigValue(String configValue){this.configValue=configValue;}
  public String getDescription(){return description;} public void setDescription(String description){this.description=description;}
  public Boolean getIsEncrypted(){return isEncrypted;} public void setIsEncrypted(Boolean isEncrypted){this.isEncrypted=isEncrypted;}
  public Instant getUpdatedAt(){return updatedAt;} public void setUpdatedAt(Instant updatedAt){this.updatedAt=updatedAt;}
}