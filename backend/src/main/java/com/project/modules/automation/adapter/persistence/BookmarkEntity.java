package com.project.modules.automation.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "bookmarks", 
    indexes = {
        @Index(name = "idx_bookmark_user_post", columnList = "userId, postId"),
        @Index(name = "idx_bookmark_created", columnList = "createdAt")
    },
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_bookmark_user_post", 
                         columnNames = {"userId", "postId"})
    }
)
public class BookmarkEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private String userId; // 향후 사용자 시스템 확장을 위해
    
    @Column(nullable = false)
    private Long postId; // RedditPostEntity의 ID
    
    @Column(length = 500)
    private String notes; // 사용자가 추가한 메모
    
    @Column(length = 100)
    private String category; // 사용자 정의 카테고리
    
    @Column(nullable = false)
    private Integer priority = 0; // 우선순위 (0-10)
    
    @Column(nullable = false)
    private Boolean isActive = true; // 활성 상태
    
    @Column(nullable = false)
    private Instant createdAt = Instant.now();
    
    private Instant updatedAt;
    
    // 파일 이동 관련 필드들
    @Column(length = 2000)
    private String originalPaths; // 원본 파일 경로들 (세미콜론 구분)
    
    @Column(length = 2000)
    private String bookmarkPaths; // 찜하기 폴더 파일 경로들 (세미콜론 구분)
    
    // Constructors
    public BookmarkEntity() {}
    
    public BookmarkEntity(Long postId, String userId) {
        this.postId = postId;
        this.userId = userId;
    }
    
    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    
    public Long getPostId() { return postId; }
    public void setPostId(Long postId) { this.postId = postId; }
    
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    
    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }
    
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
    
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    
    public String getOriginalPaths() { return originalPaths; }
    public void setOriginalPaths(String originalPaths) { this.originalPaths = originalPaths; }
    
    public String getBookmarkPaths() { return bookmarkPaths; }
    public void setBookmarkPaths(String bookmarkPaths) { this.bookmarkPaths = bookmarkPaths; }
    
    @PrePersist
    public void prePersist() {
        if (this.createdAt == null) this.createdAt = Instant.now();
    }
    
    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }
}