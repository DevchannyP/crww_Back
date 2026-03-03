package com.project.modules.crawl.adapter.persistence;

import jakarta.persistence.*;

@Entity
@Table(name="crawl_driver_options")
public class DriverOptionEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  private String model;
  @Column(length=8000) private String optionsJson;

  public Long getId() { return id; } public void setId(Long id) { this.id = id; }
  public String getModel() { return model; } public void setModel(String model) { this.model = model; }
  public String getOptionsJson() { return optionsJson; } public void setOptionsJson(String optionsJson) { this.optionsJson = optionsJson; }
}