package com.project.modules.crawl.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="crawl_proxies")
public class ProxyEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  private String name;
  private String url; // http://host:port
  @Column(length=8000) private String authJson; // {username,password} (MVP)
  private Instant createdAt;

  public Long getId() { return id; } public void setId(Long id) { this.id = id; }
  public String getName() { return name; } public void setName(String name) { this.name = name; }
  public String getUrl() { return url; } public void setUrl(String url) { this.url = url; }
  public String getAuthJson() { return authJson; } public void setAuthJson(String authJson) { this.authJson = authJson; }
  public Instant getCreatedAt() { return createdAt; } public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}