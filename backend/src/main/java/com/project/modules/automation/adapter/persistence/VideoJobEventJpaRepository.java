package com.project.modules.automation.adapter.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface VideoJobEventJpaRepository extends JpaRepository<VideoJobEventEntity, Long> {
    
    List<VideoJobEventEntity> findBySessionIdOrderByTimestampAsc(Long sessionId);
    
    List<VideoJobEventEntity> findBySessionIdAndStageOrderByTimestampDesc(Long sessionId, String stage);
    
    @Query("SELECT v FROM VideoJobEventEntity v WHERE v.sessionId = :sessionId AND v.status = 'ERR' ORDER BY v.timestamp DESC")
    List<VideoJobEventEntity> findErrorsBySessionId(@Param("sessionId") Long sessionId);
    
    @Query("SELECT v FROM VideoJobEventEntity v WHERE v.sessionId = :sessionId ORDER BY v.timestamp DESC LIMIT 1")
    VideoJobEventEntity findLatestBySessionId(@Param("sessionId") Long sessionId);
    
    @Query("SELECT DISTINCT v.stage FROM VideoJobEventEntity v WHERE v.sessionId = :sessionId ORDER BY v.timestamp ASC")
    List<String> findStagesBySessionId(@Param("sessionId") Long sessionId);
    
    @Query("SELECT v FROM VideoJobEventEntity v WHERE v.status = 'ERR' AND v.timestamp >= :since ORDER BY v.timestamp DESC")
    List<VideoJobEventEntity> findRecentErrors(@Param("since") Instant since);
    
    @Query("SELECT COUNT(v) FROM VideoJobEventEntity v WHERE v.sessionId = :sessionId AND v.status = 'ERR'")
    long countErrorsBySessionId(@Param("sessionId") Long sessionId);
    
    @Query("SELECT v FROM VideoJobEventEntity v WHERE v.sessionId = :sessionId AND v.progress IS NOT NULL ORDER BY v.timestamp DESC LIMIT 1")
    VideoJobEventEntity findLatestProgressBySessionId(@Param("sessionId") Long sessionId);
    
    void deleteBySessionId(Long sessionId);
}