package com.project.modules.crawl.adapter.persistence;

import jakarta.persistence.*;

@Entity
@Table(name="crawl_limits", uniqueConstraints = @UniqueConstraint(name="uniq_scope", columnNames = {"scopeType","scopeKey"}))
public class LimitEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  private String scopeType; // source | model | domain
  private String scopeKey;
  private Integer rps;
  private Integer concurrency;

  public Long getId() { return id; } public void setId(Long id) { this.id = id; }
  public String getScopeType() { return scopeType; } public void setScopeType(String scopeType) { this.scopeType = scopeType; }
  public String getScopeKey() { return scopeKey; } public void setScopeKey(String scopeKey) { this.scopeKey = scopeKey; }
  public Integer getRps() { return rps; } public void setRps(Integer rps) { this.rps = rps; }
  public Integer getConcurrency() { return concurrency; } public void setConcurrency(Integer concurrency) { this.concurrency = concurrency; }
}