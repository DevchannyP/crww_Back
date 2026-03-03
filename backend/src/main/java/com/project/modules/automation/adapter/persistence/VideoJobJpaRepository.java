package com.project.modules.automation.adapter.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VideoJobJpaRepository extends JpaRepository<VideoJobEntity, Long> {
    Optional<VideoJobEntity> findByVideoId(String videoId);
    List<VideoJobEntity> findByStatus(VideoJobEntity.JobStatus status);
    List<VideoJobEntity> findByTtsTemplateName(String ttsTemplateName);
    List<VideoJobEntity> findByVideoTemplateName(String videoTemplateName);
    List<VideoJobEntity> findByStatusOrderByCreatedAtDesc(VideoJobEntity.JobStatus status);
    boolean existsByVideoId(String videoId);
}