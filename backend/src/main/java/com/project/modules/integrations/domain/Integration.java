package com.project.modules.integrations.domain;
import java.time.Instant; import java.util.*;
public class Integration {
  public Long id; public String driver; public String name; public String endpoint; public String authType;
  public String token; public String refreshToken; public List<String> scopes = new ArrayList<>(); public boolean active = true;
  public String lastStatus; public Instant lastCheckedAt; public Instant expiresAt; public String note;
  public List<String> tags = new ArrayList<>(); public Map<String, Object> metadata = new HashMap<>();
}