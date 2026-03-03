package com.project.modules.library.adapter.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
public interface IdempotencyLogJpaRepository extends JpaRepository<IdempotencyLogEntity, String> {}