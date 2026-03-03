package com.project.modules.publish.youtube.adapter.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface YtAuditJpaRepository extends JpaRepository<YtAuditEntity, Long> {
  List<YtAuditEntity> findByChannelIdOrderByIdDesc(Long channelId);
}