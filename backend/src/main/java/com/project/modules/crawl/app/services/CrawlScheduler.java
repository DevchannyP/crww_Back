package com.project.modules.crawl.app.services;

import com.project.modules.crawl.adapter.persistence.*;
import com.project.modules.crawl.domain.JobStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class CrawlScheduler {
  private final CrawlScheduleJpaRepository schedules;
  private final CrawlJobJpaRepository jobs;
  private final CrawlExecutor executor;

  public CrawlScheduler(CrawlScheduleJpaRepository schedules, CrawlJobJpaRepository jobs, CrawlExecutor executor) {
    this.schedules = schedules; this.jobs = jobs; this.executor = executor;
  }

  @Scheduled(fixedDelay = 60_000)
  @Transactional
  public void tick(){
    var due = schedules.findByEnabledTrueAndNextRunAtBefore(Instant.now());
    for (var sc: due) {
      var e = new CrawlJobEntity();
      e.setSource("youtube"); e.setModel("official-api"); e.setQuery("daily");
      e.setStatus(JobStatus.QUEUED);
      e.setOptionsJson("{\"stt\":{\"enabled\":"+sc.isIncludeStt()+"}}");
      executor.enqueue(e);
      sc.setNextRunAt(Instant.now().plusSeconds(24*3600));
      schedules.save(sc);
    }
  }
}