package com.project.modules.automation.adapter.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ScriptTemplateJpaRepository extends JpaRepository<ScriptTemplateEntity, Long> {
    Optional<ScriptTemplateEntity> findByName(String name);
    List<ScriptTemplateEntity> findByStyle(String style);
    List<ScriptTemplateEntity> findByLength(String length);
    List<ScriptTemplateEntity> findByStyleAndLength(String style, String length);
    boolean existsByName(String name);
}