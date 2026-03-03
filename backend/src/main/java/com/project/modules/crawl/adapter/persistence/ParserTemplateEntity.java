package com.project.modules.crawl.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="crawl_parser_templates")
public class ParserTemplateEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  private String name;
  private String source; // youtube|tiktok|reddit|x|web-embed
  @Column(length=8000) private String selectorJson; // CSS/JSONPath/regex config
  @Column(length=8000) private String mappingJson;  // field mappings
  private Instant createdAt;

  public Long getId() { return id; } public void setId(Long id) { this.id = id; }
  public String getName() { return name; } public void setName(String name) { this.name = name; }
  public String getSource() { return source; } public void setSource(String source) { this.source = source; }
  public String getSelectorJson() { return selectorJson; } public void setSelectorJson(String selectorJson) { this.selectorJson = selectorJson; }
  public String getMappingJson() { return mappingJson; } public void setMappingJson(String mappingJson) { this.mappingJson = mappingJson; }
  public Instant getCreatedAt() { return createdAt; } public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}