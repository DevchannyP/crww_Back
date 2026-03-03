package com.project.modules.library.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="download_snapshots")
public class SnapshotEntity {
  @Id private String id; // e.g., snap-20250817-0900
  private Instant createdAt;
  private Integer totalCount;
  @Column(length=4000) private String filtersJson;
  private String hash;

  public String getId(){ return id; } public void setId(String id){ this.id=id; }
  public Instant getCreatedAt(){ return createdAt; } public void setCreatedAt(Instant createdAt){ this.createdAt=createdAt; }
  public Integer getTotalCount(){ return totalCount; } public void setTotalCount(Integer totalCount){ this.totalCount=totalCount; }
  public String getFiltersJson(){ return filtersJson; } public void setFiltersJson(String filtersJson){ this.filtersJson=filtersJson; }
  public String getHash(){ return hash; } public void setHash(String hash){ this.hash=hash; }
}