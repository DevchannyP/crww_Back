package com.project.modules.publish.youtube.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="yt_tasks")
public class YtPublishTaskEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
  private Long finalId; private Long accountId; private Long channelId;
  private String templateId; private String status; private String stage;
  private String videoId; private String sessionUri;
  private String scheduleAt; // RFC3339 string
  private String logPath;
  private Instant createdAt = Instant.now();
  public Long getId(){return id;} public void setId(Long id){this.id=id;}
  public Long getFinalId(){return finalId;} public void setFinalId(Long finalId){this.finalId=finalId;}
  public Long getAccountId(){return accountId;} public void setAccountId(Long accountId){this.accountId=accountId;}
  public Long getChannelId(){return channelId;} public void setChannelId(Long channelId){this.channelId=channelId;}
  public String getTemplateId(){return templateId;} public void setTemplateId(String templateId){this.templateId=templateId;}
  public String getStatus(){return status;} public void setStatus(String status){this.status=status;}
  public String getStage(){return stage;} public void setStage(String stage){this.stage=stage;}
  public String getVideoId(){return videoId;} public void setVideoId(String videoId){this.videoId=videoId;}
  public String getSessionUri(){return sessionUri;} public void setSessionUri(String sessionUri){this.sessionUri=sessionUri;}
  public String getScheduleAt(){return scheduleAt;} public void setScheduleAt(String scheduleAt){this.scheduleAt=scheduleAt;}
  public String getLogPath(){return logPath;} public void setLogPath(String logPath){this.logPath=logPath;}
  public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant createdAt){this.createdAt=createdAt;}
}