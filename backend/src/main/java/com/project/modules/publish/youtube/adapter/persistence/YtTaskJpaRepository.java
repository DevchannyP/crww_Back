package com.project.modules.publish.youtube.adapter.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface YtTaskJpaRepository extends JpaRepository<YtPublishTaskEntity, Long> {
  List<YtPublishTaskEntity> findByChannelIdOrderByIdDesc(Long channelId);
}