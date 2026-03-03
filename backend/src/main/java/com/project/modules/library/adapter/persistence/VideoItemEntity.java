package com.project.modules.library.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="video_items", indexes = {
  @Index(name="idx_video_downloaded", columnList="downloadedAt DESC"),
  @Index(name="idx_video_checksum", columnList="checksum")
})
public class VideoItemEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  private String title;
  private Integer folderId;
  private Double duration;
  private String resolution;
  private String path;
  private Long fileSize;
  private String checksum;
  @Column(length=1000) private String sourceUrl;
  private Instant downloadedAt;
  private Double sttConfidence;
  private Integer rating;
  private String duplicateGroupId;
  private Boolean isCorrupted;
  private Instant createdAt;
  private Instant lastSeenAt;
  @Column(length=1000) private String tagsCsv;

  public Long getId(){ return id; } public void setId(Long id){ this.id=id; }
  public String getTitle(){ return title; } public void setTitle(String title){ this.title=title; }
  public Integer getFolderId(){ return folderId; } public void setFolderId(Integer folderId){ this.folderId=folderId; }
  public Double getDuration(){ return duration; } public void setDuration(Double duration){ this.duration=duration; }
  public String getResolution(){ return resolution; } public void setResolution(String resolution){ this.resolution=resolution; }
  public String getPath(){ return path; } public void setPath(String path){ this.path=path; }
  public Long getFileSize(){ return fileSize; } public void setFileSize(Long fileSize){ this.fileSize=fileSize; }
  public String getChecksum(){ return checksum; } public void setChecksum(String checksum){ this.checksum=checksum; }
  public String getSourceUrl(){ return sourceUrl; } public void setSourceUrl(String sourceUrl){ this.sourceUrl=sourceUrl; }
  public Instant getDownloadedAt(){ return downloadedAt; } public void setDownloadedAt(Instant downloadedAt){ this.downloadedAt=downloadedAt; }
  public Double getSttConfidence(){ return sttConfidence; } public void setSttConfidence(Double sttConfidence){ this.sttConfidence=sttConfidence; }
  public Integer getRating(){ return rating; } public void setRating(Integer rating){ this.rating=rating; }
  public String getDuplicateGroupId(){ return duplicateGroupId; } public void setDuplicateGroupId(String duplicateGroupId){ this.duplicateGroupId=duplicateGroupId; }
  public Boolean getIsCorrupted(){ return isCorrupted; } public void setIsCorrupted(Boolean isCorrupted){ this.isCorrupted=isCorrupted; }
  public Instant getCreatedAt(){ return createdAt; } public void setCreatedAt(Instant createdAt){ this.createdAt=createdAt; }
  public Instant getLastSeenAt(){ return lastSeenAt; } public void setLastSeenAt(Instant lastSeenAt){ this.lastSeenAt=lastSeenAt; }
  public String getTagsCsv(){ return tagsCsv; } public void setTagsCsv(String tagsCsv){ this.tagsCsv=tagsCsv; }
}