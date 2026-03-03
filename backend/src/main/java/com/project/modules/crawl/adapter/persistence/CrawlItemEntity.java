package com.project.modules.crawl.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="crawl_items")
public class CrawlItemEntity {
  @Id
  private String id; // e.g., item_101
  private String source;
  @Column(length=2000) private String url;
  private String title;
  private Integer durationSec;
  private Instant publishedAt;
  private String authorId;
  private String authorName;
  @Column(length=4000) private String engagementJson;
  @Column(length=4000) private String ratingJson;
  @Column(length=4000) private String commentStatsJson;
  @Column(length=4000) private String materialPackJson;

  public String getId() { return id; } public void setId(String id) { this.id = id; }
  public String getSource() { return source; } public void setSource(String source) { this.source = source; }
  public String getUrl() { return url; } public void setUrl(String url) { this.url = url; }
  public String getTitle() { return title; } public void setTitle(String title) { this.title = title; }
  public Integer getDurationSec() { return durationSec; } public void setDurationSec(Integer durationSec) { this.durationSec = durationSec; }
  public Instant getPublishedAt() { return publishedAt; } public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
  public String getAuthorId() { return authorId; } public void setAuthorId(String authorId) { this.authorId = authorId; }
  public String getAuthorName() { return authorName; } public void setAuthorName(String authorName) { this.authorName = authorName; }
  public String getEngagementJson() { return engagementJson; } public void setEngagementJson(String engagementJson) { this.engagementJson = engagementJson; }
  public String getRatingJson() { return ratingJson; } public void setRatingJson(String ratingJson) { this.ratingJson = ratingJson; }
  public String getCommentStatsJson() { return commentStatsJson; } public void setCommentStatsJson(String commentStatsJson) { this.commentStatsJson = commentStatsJson; }
  public String getMaterialPackJson() { return materialPackJson; } public void setMaterialPackJson(String materialPackJson) { this.materialPackJson = materialPackJson; }
}