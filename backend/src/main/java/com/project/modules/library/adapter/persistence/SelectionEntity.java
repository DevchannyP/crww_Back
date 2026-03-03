package com.project.modules.library.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="selections")
public class SelectionEntity {
  @Id private String id; // slug
  private String name;
  private Instant createdAt;
  @Column(length=8000) private String itemIdsCsv;
  @Column(length=4000) private String rulesJson;

  public String getId(){ return id; } public void setId(String id){ this.id=id; }
  public String getName(){ return name; } public void setName(String name){ this.name=name; }
  public Instant getCreatedAt(){ return createdAt; } public void setCreatedAt(Instant createdAt){ this.createdAt=createdAt; }
  public String getItemIdsCsv(){ return itemIdsCsv; } public void setItemIdsCsv(String itemIdsCsv){ this.itemIdsCsv=itemIdsCsv; }
  public String getRulesJson(){ return rulesJson; } public void setRulesJson(String rulesJson){ this.rulesJson=rulesJson; }
}