package com.project.modules.publish.youtube.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="yt_audit")
public class YtAuditEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
  private Long channelId; private Long accountId; private String action;
  private Long finalId; private String videoId;
  private Instant at = Instant.now();
  public Long getId(){return id;} public void setId(Long id){this.id=id;}
  public Long getChannelId(){return channelId;} public void setChannelId(Long channelId){this.channelId=channelId;}
  public Long getAccountId(){return accountId;} public void setAccountId(Long accountId){this.accountId=accountId;}
  public String getAction(){return action;} public void setAction(String action){this.action=action;}
  public Long getFinalId(){return finalId;} public void setFinalId(Long finalId){this.finalId=finalId;}
  public String getVideoId(){return videoId;} public void setVideoId(String videoId){this.videoId=videoId;}
  public Instant getAt(){return at;} public void setAt(Instant at){this.at=at;}
}