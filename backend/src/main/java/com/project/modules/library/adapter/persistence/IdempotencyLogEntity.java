package com.project.modules.library.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="idempotency_log")
public class IdempotencyLogEntity {
  @Id private String keyHash; // hash(Idempotency-Key + bodyHash)
  private String requestKey;
  @Column(length=4000) private String requestBodyHash;
  @Column(length=8000) private String responseJson;
  private Instant createdAt;

  public String getKeyHash(){ return keyHash; } public void setKeyHash(String keyHash){ this.keyHash=keyHash; }
  public String getRequestKey(){ return requestKey; } public void setRequestKey(String requestKey){ this.requestKey=requestKey; }
  public String getRequestBodyHash(){ return requestBodyHash; } public void setRequestBodyHash(String requestBodyHash){ this.requestBodyHash=requestBodyHash; }
  public String getResponseJson(){ return responseJson; } public void setResponseJson(String responseJson){ this.responseJson=responseJson; }
  public Instant getCreatedAt(){ return createdAt; } public void setCreatedAt(Instant createdAt){ this.createdAt=createdAt; }
}