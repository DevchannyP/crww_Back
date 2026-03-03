package com.project.modules.crawl.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="crawl_credentials")
public class CredentialEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  private String name;
  private String type; // oauth|api_key|cookie
  @Column(length=8000) private String secretJson; // ⚠️ MVP: plain JSON. Prod: KMS/Vault
  private Instant createdAt;

  public Long getId() { return id; } public void setId(Long id) { this.id = id; }
  public String getName() { return name; } public void setName(String name) { this.name = name; }
  public String getType() { return type; } public void setType(String type) { this.type = type; }
  public String getSecretJson() { return secretJson; } public void setSecretJson(String secretJson) { this.secretJson = secretJson; }
  public Instant getCreatedAt() { return createdAt; } public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}