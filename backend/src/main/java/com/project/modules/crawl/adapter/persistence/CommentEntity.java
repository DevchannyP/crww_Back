package com.project.modules.crawl.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="crawl_comments", indexes = {@Index(name="idx_comment_item", columnList="itemId")})
public class CommentEntity {
  @Id
  private String id; // c_yt_abc123
  private String itemId;
  private String source;
  private String parentId;
  private Integer depth;
  private String authorId;
  private String authorName;
  @Column(length=4000) private String text;
  private String lang;
  private Instant createdAt;
  private Instant editedAt;
  @Column(length=2000) private String engagementJson;
  private Double toxicityScore;
  private String threadKey;

  public String getId() { return id; } public void setId(String id) { this.id = id; }
  public String getItemId() { return itemId; } public void setItemId(String itemId) { this.itemId = itemId; }
  public String getSource() { return source; } public void setSource(String source) { this.source = source; }
  public String getParentId() { return parentId; } public void setParentId(String parentId) { this.parentId = parentId; }
  public Integer getDepth() { return depth; } public void setDepth(Integer depth) { this.depth = depth; }
  public String getAuthorId() { return authorId; } public void setAuthorId(String authorId) { this.authorId = authorId; }
  public String getAuthorName() { return authorName; } public void setAuthorName(String authorName) { this.authorName = authorName; }
  public String getText() { return text; } public void setText(String text) { this.text = text; }
  public String getLang() { return lang; } public void setLang(String lang) { this.lang = lang; }
  public Instant getCreatedAt() { return createdAt; } public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
  public Instant getEditedAt() { return editedAt; } public void setEditedAt(Instant editedAt) { this.editedAt = editedAt; }
  public String getEngagementJson() { return engagementJson; } public void setEngagementJson(String engagementJson) { this.engagementJson = engagementJson; }
  public Double getToxicityScore() { return toxicityScore; } public void setToxicityScore(Double toxicityScore) { this.toxicityScore = toxicityScore; }
  public String getThreadKey() { return threadKey; } public void setThreadKey(String threadKey) { this.threadKey = threadKey; }
}