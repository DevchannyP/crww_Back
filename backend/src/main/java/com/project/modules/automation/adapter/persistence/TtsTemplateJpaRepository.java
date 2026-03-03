package com.project.modules.automation.adapter.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TtsTemplateJpaRepository extends JpaRepository<TtsTemplateEntity, Long> {
    Optional<TtsTemplateEntity> findByName(String name);
    List<TtsTemplateEntity> findByLanguage(String language);
    List<TtsTemplateEntity> findByGender(String gender);
    List<TtsTemplateEntity> findByLanguageAndGender(String language, String gender);
    boolean existsByName(String name);
}