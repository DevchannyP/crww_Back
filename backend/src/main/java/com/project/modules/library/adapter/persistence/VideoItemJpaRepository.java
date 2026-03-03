package com.project.modules.library.adapter.persistence;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface VideoItemJpaRepository extends JpaRepository<VideoItemEntity, Long> {
    
    @Query("""
        SELECT v FROM VideoItemEntity v 
        WHERE (:folderIds IS NULL OR v.folderId IN :folderIds)
        AND (:searchTerm IS NULL OR LOWER(v.title) LIKE LOWER(CONCAT('%', :searchTerm, '%')))
        AND (:hasCorruption IS NULL OR v.isCorrupted = :hasCorruption)
        ORDER BY 
            CASE WHEN :sortType = 'rating' THEN v.rating END DESC,
            CASE WHEN :sortType = 'duration' THEN v.duration END ASC,
            v.downloadedAt DESC
    """)
    Page<VideoItemEntity> findVideosWithFilters(
        @Param("folderIds") List<Integer> folderIds,
        @Param("searchTerm") String searchTerm,
        @Param("hasCorruption") Boolean hasCorruption,
        @Param("sortType") String sortType,
        Pageable pageable
    );
    
    @Query("SELECT DISTINCT v.folderId FROM VideoItemEntity v WHERE v.folderId IS NOT NULL ORDER BY v.folderId")
    List<Integer> findDistinctFolderIds();
    
    @Query("SELECT COUNT(v) FROM VideoItemEntity v WHERE v.duplicateGroupId IS NOT NULL")
    long countDuplicates();
    
    @Query("SELECT v FROM VideoItemEntity v WHERE v.duplicateGroupId IS NOT NULL ORDER BY v.duplicateGroupId")
    List<VideoItemEntity> findAllWithDuplicateGroups();
    
    @Query("""
        SELECT v FROM VideoItemEntity v 
        WHERE (:ratingGte IS NULL OR v.rating >= :ratingGte)
        AND (:sttGte IS NULL OR v.sttConfidence >= :sttGte)
        AND (:minDur IS NULL OR v.duration >= :minDur)
        AND (:maxDur IS NULL OR v.duration <= :maxDur)
        ORDER BY v.rating DESC, v.sttConfidence DESC
    """)
    List<VideoItemEntity> findVideosBySmartPreviewCriteria(
        @Param("ratingGte") Integer ratingGte,
        @Param("sttGte") Double sttGte,
        @Param("minDur") Double minDur,
        @Param("maxDur") Double maxDur,
        Pageable pageable
    );
}