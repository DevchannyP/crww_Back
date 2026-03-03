package com.project.modules.publish.youtube.adapter.persistence;

import jakarta.persistence.*;

@Entity @Table(name="yt_channels")
public class YtChannelEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
  private Long accountId;
  private String title;
  private String ytChannelId;
  private String timezone; // e.g. Asia/Seoul
  @Column(length=4000) private String presetJson;
  public Long getId(){ return id; } public void setId(Long id){ this.id=id; }
  public Long getAccountId(){ return accountId; } public void setAccountId(Long accountId){ this.accountId=accountId; }
  public String getTitle(){ return title; } public void setTitle(String title){ this.title=title; }
  public String getYtChannelId(){ return ytChannelId; } public void setYtChannelId(String ytChannelId){ this.ytChannelId=ytChannelId; }
  public String getTimezone(){ return timezone; } public void setTimezone(String timezone){ this.timezone=timezone; }
  public String getPresetJson(){ return presetJson; } public void setPresetJson(String presetJson){ this.presetJson=presetJson; }
}