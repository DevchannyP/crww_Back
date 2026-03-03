package com.project.modules.script.tts.adapter.persistence;

import com.project.modules.crawl.domain.JobStatus;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="stt_jobs", indexes = {@Index(name="idx_stt_started", columnList="startedAt")})
public class SttJobEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  private Long crawlJobId;
  private String engine;
  private String lang;
  private String outputFormat;
  @Enumerated(EnumType.STRING) private JobStatus status;
  private Instant startedAt;
  private Instant finishedAt;
  @Column(length=4000) private String metricsJson;
  @Column(length=2000) private String errorMessage;
  private String logPath;
  private String outputPath;

  public Long getId() { return id; } public void setId(Long id) { this.id = id; }
  public Long getCrawlJobId() { return crawlJobId; } public void setCrawlJobId(Long crawlJobId) { this.crawlJobId = crawlJobId; }
  public String getEngine() { return engine; } public void setEngine(String engine) { this.engine = engine; }
  public String getLang() { return lang; } public void setLang(String lang) { this.lang = lang; }
  public String getOutputFormat() { return outputFormat; } public void setOutputFormat(String outputFormat) { this.outputFormat = outputFormat; }
  public JobStatus getStatus() { return status; } public void setStatus(JobStatus status) { this.status = status; }
  public Instant getStartedAt() { return startedAt; } public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
  public Instant getFinishedAt() { return finishedAt; } public void setFinishedAt(Instant finishedAt) { this.finishedAt = finishedAt; }
  public String getMetricsJson() { return metricsJson; } public void setMetricsJson(String metricsJson) { this.metricsJson = metricsJson; }
  public String getErrorMessage() { return errorMessage; } public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
  public String getLogPath() { return logPath; } public void setLogPath(String logPath) { this.logPath = logPath; }
  public String getOutputPath() { return outputPath; } public void setOutputPath(String outputPath) { this.outputPath = outputPath; }
}