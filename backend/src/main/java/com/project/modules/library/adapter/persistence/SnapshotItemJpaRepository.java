package com.project.modules.library.adapter.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface SnapshotItemJpaRepository extends JpaRepository<SnapshotItemEntity, String> {
  List<SnapshotItemEntity> findBySnapshotIdOrderByVideoIdAsc(String snapshotId);
}