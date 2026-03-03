package com.project.modules.script.tts.domain;
import com.project.modules.crawl.domain.JobStatus;
import java.time.Instant;
import java.util.Map;

public class SttJob {
  public Long id;
  public Long crawlJobId;
  public String engine;
  public String lang;
  public String outputFormat;
  public JobStatus status;
  public Instant startedAt;
  public Instant finishedAt;
  public Map<String,Object> metrics;
  public String logPath;
  public String outputPath;
}