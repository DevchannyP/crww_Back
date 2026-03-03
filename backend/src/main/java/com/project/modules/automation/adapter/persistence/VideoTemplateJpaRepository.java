package com.project.modules.automation.adapter.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VideoTemplateJpaRepository extends JpaRepository<VideoTemplateEntity, Long> {
    Optional<VideoTemplateEntity> findByName(String name);
    Optional<VideoTemplateEntity> findByNameAndActiveTrue(String name);
    List<VideoTemplateEntity> findByActiveTrueOrderByPriorityDesc();
    List<VideoTemplateEntity> findByPlatform(String platform);
    List<VideoTemplateEntity> findByPlatformAndActiveTrue(String platform);
    List<VideoTemplateEntity> findByResolution(String resolution);
    List<VideoTemplateEntity> findByAspectRatio(String aspectRatio);
    List<VideoTemplateEntity> findByPlatformAndResolution(String platform, String resolution);
    List<VideoTemplateEntity> findByKindAndActiveTrue(String kind);
    boolean existsByName(String name);
}