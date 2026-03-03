package com.project.modules.crawl.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="crawl_schedules")
public class CrawlScheduleEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  private String name;
  private String cron;
  private boolean enabled;
  private boolean includeStt;
  private Instant nextRunAt;

  public Long getId() { return id; } public void setId(Long id) { this.id = id; }
  public String getName() { return name; } public void setName(String name) { this.name = name; }
  public String getCron() { return cron; } public void setCron(String cron) { this.cron = cron; }
  public boolean isEnabled() { return enabled; } public void setEnabled(boolean enabled) { this.enabled = enabled; }
  public boolean isIncludeStt() { return includeStt; } public void setIncludeStt(boolean includeStt) { this.includeStt = includeStt; }
  public Instant getNextRunAt() { return nextRunAt; } public void setNextRunAt(Instant nextRunAt) { this.nextRunAt = nextRunAt; }
}