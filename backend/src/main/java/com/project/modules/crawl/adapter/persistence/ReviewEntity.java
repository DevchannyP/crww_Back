package com.project.modules.crawl.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="crawl_reviews", indexes = {@Index(name="idx_review_item", columnList="itemId")})
public class ReviewEntity {
  @Id
  private String id; // r_web_001
  private String itemId;
  private String source;
  private String title;
  @Column(length=4000) private String text;
  private String authorName;
  private Integer rating;
  private Instant createdAt;
  private String lang;
  private Boolean verifiedPurchase;

  public String getId() { return id; } public void setId(String id) { this.id = id; }
  public String getItemId() { return itemId; } public void setItemId(String itemId) { this.itemId = itemId; }
  public String getSource() { return source; } public void setSource(String source) { this.source = source; }
  public String getTitle() { return title; } public void setTitle(String title) { this.title = title; }
  public String getText() { return text; } public void setText(String text) { this.text = text; }
  public String getAuthorName() { return authorName; } public void setAuthorName(String authorName) { this.authorName = authorName; }
  public Integer getRating() { return rating; } public void setRating(Integer rating) { this.rating = rating; }
  public Instant getCreatedAt() { return createdAt; } public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
  public String getLang() { return lang; } public void setLang(String lang) { this.lang = lang; }
  public Boolean getVerifiedPurchase() { return verifiedPurchase; } public void setVerifiedPurchase(Boolean verifiedPurchase) { this.verifiedPurchase = verifiedPurchase; }
}