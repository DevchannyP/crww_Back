package com.project.modules.crawl.adapter.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface CrawlJobJpaRepository extends JpaRepository<CrawlJobEntity, Long> {
  List<CrawlJobEntity> findTop50ByOrderByCreatedAtDesc();
}