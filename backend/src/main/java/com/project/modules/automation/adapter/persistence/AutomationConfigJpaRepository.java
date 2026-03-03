package com.project.modules.automation.adapter.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface AutomationConfigJpaRepository extends JpaRepository<AutomationConfigEntity, Long> {
  Optional<AutomationConfigEntity> findByConfigKey(String configKey);
}