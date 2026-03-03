package com.project.modules.crawl.adapter.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ReviewJpaRepository extends JpaRepository<ReviewEntity, String> {
  List<ReviewEntity> findByItemIdOrderByCreatedAtDesc(String itemId);
}