package com.project.modules.publish.youtube.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="yt_accounts")
public class YtAccountEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
  private String name;  // display
  private String type;  // oauth | service
  private String status; // OK | EXPIRED
  private Instant createdAt = Instant.now();
  public Long getId(){ return id; } public void setId(Long id){ this.id=id; }
  public String getName(){ return name; } public void setName(String name){ this.name=name; }
  public String getType(){ return type; } public void setType(String type){ this.type=type; }
  public String getStatus(){ return status; } public void setStatus(String status){ this.status=status; }
  public Instant getCreatedAt(){ return createdAt; } public void setCreatedAt(Instant createdAt){ this.createdAt=createdAt; }
}