package com.project.modules.automation.adapter.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface BookmarkJpaRepository extends JpaRepository<BookmarkEntity, Long> {
    
    List<BookmarkEntity> findByUserIdAndIsActiveTrueOrderByPriorityDescCreatedAtDesc(String userId);
    
    List<BookmarkEntity> findByUserIdAndCategoryAndIsActiveTrueOrderByPriorityDescCreatedAtDesc(String userId, String category);
    
    Optional<BookmarkEntity> findByUserIdAndPostIdAndIsActiveTrue(String userId, Long postId);
    
    Optional<BookmarkEntity> findByUserIdAndPostId(String userId, Long postId);
    
    List<BookmarkEntity> findByPostIdAndIsActiveTrue(Long postId);
    
    @Query("SELECT DISTINCT b.category FROM BookmarkEntity b WHERE b.userId = :userId AND b.isActive = true AND b.category IS NOT NULL")
    List<String> findDistinctCategoriesByUserId(@Param("userId") String userId);
    
    @Query("SELECT COUNT(b) FROM BookmarkEntity b WHERE b.userId = :userId AND b.isActive = true")
    Long countByUserIdAndIsActiveTrue(@Param("userId") String userId);
    
    @Query("""
        SELECT b FROM BookmarkEntity b
        WHERE b.userId = :userId AND b.isActive = true
          AND (:category IS NULL OR b.category = :category)
        ORDER BY b.priority DESC, b.createdAt DESC
    """)
    List<BookmarkEntity> findBookmarksWithPostDetails(@Param("userId") String userId, @Param("category") String category);
}