package com.project.modules.library.adapter.persistence;

import jakarta.persistence.*;

@Entity @Table(name="download_snapshot_items", indexes = {
  @Index(name="idx_snap_items_snapshot", columnList="snapshotId")
})
public class SnapshotItemEntity {
  @Id
  @Column(name = "`key`")
  private String key; // snapshotId#videoId
  private String snapshotId;
  private Long videoId;

  private String title;
  private String tagsCsv;
  private String checksum;
  private Long fileSize;
  private Double duration;

  public String getKey(){ return key; } public void setKey(String key){ this.key=key; }
  public String getSnapshotId(){ return snapshotId; } public void setSnapshotId(String snapshotId){ this.snapshotId=snapshotId; }
  public Long getVideoId(){ return videoId; } public void setVideoId(Long videoId){ this.videoId=videoId; }
  public String getTitle(){ return title; } public void setTitle(String title){ this.title=title; }
  public String getTagsCsv(){ return tagsCsv; } public void setTagsCsv(String tagsCsv){ this.tagsCsv=tagsCsv; }
  public String getChecksum(){ return checksum; } public void setChecksum(String checksum){ this.checksum=checksum; }
  public Long getFileSize(){ return fileSize; } public void setFileSize(Long fileSize){ this.fileSize=fileSize; }
  public Double getDuration(){ return duration; } public void setDuration(Double duration){ this.duration=duration; }
}