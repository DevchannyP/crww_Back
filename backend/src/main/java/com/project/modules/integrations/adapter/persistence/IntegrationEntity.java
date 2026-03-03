package com.project.modules.integrations.adapter.persistence;
import jakarta.persistence.*; import java.time.Instant;

@Entity
@Table(name = "integrations", indexes = { @Index(name="idx_driver", columnList="driver"), @Index(name="idx_name", columnList="name") })
public class IntegrationEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
  private String driver; private String name; private String endpoint; private String authType;
  @Column(length=4000) private String token; @Column(length=4000) private String refreshToken; @Column(length=1000) private String scopesCsv;
  private boolean active = true; private String lastStatus; private Instant lastCheckedAt; private Instant expiresAt;
  @Column(length=2000) private String note; @Column(length=1000) private String tagsCsv; @Column(length=8000) private String metadataJson;

  public Long getId() { return id; } public void setId(Long id) { this.id = id; }
  public String getDriver() { return driver; } public void setDriver(String driver) { this.driver = driver; }
  public String getName() { return name; } public void setName(String name) { this.name = name; }
  public String getEndpoint() { return endpoint; } public void setEndpoint(String endpoint) { this.endpoint = endpoint; }
  public String getAuthType() { return authType; } public void setAuthType(String authType) { this.authType = authType; }
  public String getToken() { return token; } public void setToken(String token) { this.token = token; }
  public String getRefreshToken() { return refreshToken; } public void setRefreshToken(String refreshToken) { this.refreshToken = refreshToken; }
  public String getScopesCsv() { return scopesCsv; } public void setScopesCsv(String scopesCsv) { this.scopesCsv = scopesCsv; }
  public boolean isActive() { return active; } public void setActive(boolean active) { this.active = active; }
  public String getLastStatus() { return lastStatus; } public void setLastStatus(String lastStatus) { this.lastStatus = lastStatus; }
  public Instant getLastCheckedAt() { return lastCheckedAt; } public void setLastCheckedAt(Instant lastCheckedAt) { this.lastCheckedAt = lastCheckedAt; }
  public Instant getExpiresAt() { return expiresAt; } public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
  public String getNote() { return note; } public void setNote(String note) { this.note = note; }
  public String getTagsCsv() { return tagsCsv; } public void setTagsCsv(String tagsCsv) { this.tagsCsv = tagsCsv; }
  public String getMetadataJson() { return metadataJson; } public void setMetadataJson(String metadataJson) { this.metadataJson = metadataJson; }
}