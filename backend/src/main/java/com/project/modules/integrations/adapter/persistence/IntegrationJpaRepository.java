package com.project.modules.integrations.adapter.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface IntegrationJpaRepository extends JpaRepository<IntegrationEntity, Long> {
  Optional<IntegrationEntity> findFirstByNameOrDriver(String name, String driver);
  Optional<IntegrationEntity> findFirstByName(String name);
  Optional<IntegrationEntity> findFirstByDriver(String driver);
}