package com.project.modules.automation.adapter.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface WorkflowSessionJpaRepository extends JpaRepository<WorkflowSessionEntity, Long> {
    
    List<WorkflowSessionEntity> findByUserIdOrderByCreatedAtDesc(String userId);
    
    List<WorkflowSessionEntity> findByUserIdAndStatusOrderByCreatedAtDesc(String userId, String status);
    
    Optional<WorkflowSessionEntity> findByUserIdAndPostIdAndStatus(String userId, Long postId, String status);
    
    // 중복 세션 문제 해결: 가장 최신 세션만 반환 (찜하기 해제-재찜시 중복 DRAFT 세션 방지)
    Optional<WorkflowSessionEntity> findFirstByUserIdAndPostIdAndStatusOrderByCreatedAtDesc(String userId, Long postId, String status);
    
    List<WorkflowSessionEntity> findByPostIdOrderByCreatedAtDesc(Long postId);
    
    @Query("SELECT s FROM WorkflowSessionEntity s WHERE s.userId = :userId AND s.status IN :statuses ORDER BY s.updatedAt DESC")
    List<WorkflowSessionEntity> findByUserIdAndStatusIn(@Param("userId") String userId, @Param("statuses") List<String> statuses);
    
    @Query("SELECT COUNT(s) FROM WorkflowSessionEntity s WHERE s.userId = :userId AND s.status = :status")
    Long countByUserIdAndStatus(@Param("userId") String userId, @Param("status") String status);
    
    @Query("""
        SELECT s FROM WorkflowSessionEntity s 
        JOIN RedditPostEntity p ON s.postId = p.id 
        WHERE s.userId = :userId 
        ORDER BY s.updatedAt DESC
        """)
    List<WorkflowSessionEntity> findSessionsWithPostDetails(@Param("userId") String userId);
    
    Optional<WorkflowSessionEntity> findFirstByUserIdAndPostIdOrderByCreatedAtDesc(String userId, Long postId);
}