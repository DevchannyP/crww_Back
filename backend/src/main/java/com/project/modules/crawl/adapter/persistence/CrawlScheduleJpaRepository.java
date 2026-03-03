package com.project.modules.crawl.adapter.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
public interface CrawlScheduleJpaRepository extends JpaRepository<CrawlScheduleEntity, Long> {
  List<CrawlScheduleEntity> findByEnabledTrueAndNextRunAtBefore(Instant now);
}