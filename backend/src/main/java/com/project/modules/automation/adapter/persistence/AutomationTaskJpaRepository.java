package com.project.modules.automation.adapter.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface AutomationTaskJpaRepository extends JpaRepository<AutomationTaskEntity, Long> {
  List<AutomationTaskEntity> findByStatusOrderByCreatedAtDesc(String status);
  List<AutomationTaskEntity> findByStatus(String status);
  List<AutomationTaskEntity> findByCategoryOrderByCreatedAtDesc(String category);
}