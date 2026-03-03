package com.project.modules.crawl.adapter.persistence;

import jakarta.persistence.*;

@Entity
@Table(name="crawl_adapter_options")
public class AdapterOptionEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  private String source;
  @Column(length=8000) private String optionsJson;

  public Long getId() { return id; } public void setId(Long id) { this.id = id; }
  public String getSource() { return source; } public void setSource(String source) { this.source = source; }
  public String getOptionsJson() { return optionsJson; } public void setOptionsJson(String optionsJson) { this.optionsJson = optionsJson; }
}