package com.project.modules.crawl.adapter.persistence;

import com.project.modules.crawl.domain.JobStatus;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="crawl_jobs", indexes = {@Index(name="idx_crawl_created", columnList="createdAt")})
public class CrawlJobEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  private String source;
  private String model;
  @Column(length=2000) private String url;
  @Column(length=1000) private String query;
  private String folder;
  @Enumerated(EnumType.STRING) private JobStatus status;
  private Instant createdAt;
  private Instant updatedAt;
  private String itemId;
  private Long sttJobId;
  @Column(length=8000) private String optionsJson;
  @Column(length=8000) private String logsJson;
  @Column(length=8000) private String materialsJson;

  public Long getId() { return id; } public void setId(Long id) { this.id = id; }
  public String getSource() { return source; } public void setSource(String source) { this.source = source; }
  public String getModel() { return model; } public void setModel(String model) { this.model = model; }
  public String getUrl() { return url; } public void setUrl(String url) { this.url = url; }
  public String getQuery() { return query; } public void setQuery(String query) { this.query = query; }
  public String getFolder() { return folder; } public void setFolder(String folder) { this.folder = folder; }
  public JobStatus getStatus() { return status; } public void setStatus(JobStatus status) { this.status = status; }
  public Instant getCreatedAt() { return createdAt; } public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
  public Instant getUpdatedAt() { return updatedAt; } public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
  public String getItemId() { return itemId; } public void setItemId(String itemId) { this.itemId = itemId; }
  public Long getSttJobId() { return sttJobId; } public void setSttJobId(Long sttJobId) { this.sttJobId = sttJobId; }
  public String getOptionsJson() { return optionsJson; } public void setOptionsJson(String optionsJson) { this.optionsJson = optionsJson; }
  public String getLogsJson() { return logsJson; } public void setLogsJson(String logsJson) { this.logsJson = logsJson; }
  public String getMaterialsJson() { return materialsJson; } public void setMaterialsJson(String materialsJson) { this.materialsJson = materialsJson; }
}