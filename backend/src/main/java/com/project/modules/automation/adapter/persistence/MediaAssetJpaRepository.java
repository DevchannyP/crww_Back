package com.project.modules.automation.adapter.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MediaAssetJpaRepository extends JpaRepository<MediaAssetEntity, Long> {
    
    List<MediaAssetEntity> findByKindAndActiveTrue(String kind);
    
    List<MediaAssetEntity> findByActiveTrue();
    
    @Query("SELECT m FROM MediaAssetEntity m WHERE m.tags LIKE %:tag% AND m.active = true ORDER BY m.qualityRating DESC, m.usageCount DESC")
    List<MediaAssetEntity> findByTagsContainingAndActiveTrue(@Param("tag") String tag);
    
    @Query("SELECT m FROM MediaAssetEntity m WHERE m.kind = :kind AND m.tags LIKE %:tag% AND m.active = true ORDER BY m.qualityRating DESC")
    List<MediaAssetEntity> findByKindAndTagsContainingAndActiveTrue(@Param("kind") String kind, @Param("tag") String tag);
    
    Optional<MediaAssetEntity> findByFileHashAndActiveTrue(String fileHash);
    
    @Query("SELECT m FROM MediaAssetEntity m WHERE m.kind = :kind AND m.durationMs BETWEEN :minDuration AND :maxDuration AND m.active = true ORDER BY m.qualityRating DESC")
    List<MediaAssetEntity> findByKindAndDurationRange(@Param("kind") String kind, @Param("minDuration") Integer minDuration, @Param("maxDuration") Integer maxDuration);
    
    @Query("SELECT DISTINCT m.tags FROM MediaAssetEntity m WHERE m.kind = :kind AND m.active = true")
    List<String> findDistinctTagsByKind(@Param("kind") String kind);
    
    @Query("SELECT m FROM MediaAssetEntity m WHERE m.active = true ORDER BY m.usageCount DESC")
    List<MediaAssetEntity> findMostUsed();
    
    @Query("SELECT m FROM MediaAssetEntity m WHERE m.qualityRating >= :minRating AND m.active = true ORDER BY m.qualityRating DESC")
    List<MediaAssetEntity> findByQualityRatingGreaterThanEqual(@Param("minRating") Integer minRating);
}