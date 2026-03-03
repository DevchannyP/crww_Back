package com.project.modules.automation.adapter.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RedditPostJpaRepository extends JpaRepository<RedditPostEntity, Long> {
  List<RedditPostEntity> findByCategoryOrderByCreatedAtDesc(String category);
  List<RedditPostEntity> findByHasVideoTrueOrderByCreatedAtDesc();
  Optional<RedditPostEntity> findByPostUrl(String postUrl);
  List<RedditPostEntity> findByFolderDateOrderByCreatedAtDesc(String folderDate);
  List<RedditPostEntity> findByCategoryAndFolderDateOrderByScoreDesc(String category, String folderDate);
  List<RedditPostEntity> findByTranscriptPathIsNotNullOrderByCreatedAtDesc();
  List<RedditPostEntity> findByGptGeneratedScriptIsNotNullOrderByCreatedAtDesc();
}