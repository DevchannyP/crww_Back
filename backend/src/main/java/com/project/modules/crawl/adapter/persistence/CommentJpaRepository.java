package com.project.modules.crawl.adapter.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface CommentJpaRepository extends JpaRepository<CommentEntity, String> {
  List<CommentEntity> findByItemIdOrderByCreatedAtDesc(String itemId);
}