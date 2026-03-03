package com.project.modules.library.app.services;

import com.project.modules.library.adapter.persistence.IdempotencyLogEntity;
import com.project.modules.library.adapter.persistence.IdempotencyLogJpaRepository;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

@Service
public class IdempotencyService {
  private final IdempotencyLogJpaRepository repo;
  public IdempotencyService(IdempotencyLogJpaRepository repo){ this.repo = repo; }

  private String sha256(String s) {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      return Base64.getEncoder().encodeToString(md.digest(s.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) { return s; }
  }

  public Optional<String> findCached(String key, String body){
    var keyHash = sha256(key + "::" + sha256(body));
    return repo.findById(keyHash).map(IdempotencyLogEntity::getResponseJson);
  }

  public void save(String key, String body, String responseJson){
    var keyHash = sha256(key + "::" + sha256(body));
    var e = new IdempotencyLogEntity();
    e.setKeyHash(keyHash);
    e.setRequestKey(key);
    e.setRequestBodyHash(sha256(body));
    e.setResponseJson(responseJson);
    e.setCreatedAt(Instant.now());
    repo.save(e);
  }
}