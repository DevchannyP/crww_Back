package com.project.modules.library.adapter.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.library.app.services.IdempotencyService;
import com.project.modules.library.app.services.PreflightService;
import com.project.shared.dto.ApiResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/scripts")
public class ScriptsPlanController {
  private final PreflightService preflight;
  private final IdempotencyService idem;
  private final ObjectMapper om = new ObjectMapper();

  public ScriptsPlanController(PreflightService preflight, IdempotencyService idem){ this.preflight = preflight; this.idem = idem; }

  @PostMapping("/plan")
  public ApiResponse<Map<String,Object>> plan(@RequestBody Map<String,Object> body){
    @SuppressWarnings("unchecked") var ids = (java.util.List<Integer>) body.getOrDefault("videoIds", java.util.List.of());
    @SuppressWarnings("unchecked") var options = (java.util.Map<String,Object>) body.getOrDefault("options", java.util.Map.of());
    var res = preflight.plan(ids.stream().map(Long::valueOf).toList(), options);
    return ApiResponse.of(res);
  }

  @PostMapping("/batch")
  public ApiResponse<Map<String,Object>> batch(@RequestHeader HttpHeaders headers, @RequestBody Map<String,Object> body) throws Exception {
    var key = headers.getFirst("Idempotency-Key");
    if(key==null || key.isBlank()) key = java.util.UUID.randomUUID().toString();
    var bodyJson = om.writeValueAsString(body);
    var cached = idem.findCached(key, bodyJson);
    if(cached.isPresent()){
      return ApiResponse.of(om.readValue(cached.get(), new com.fasterxml.jackson.core.type.TypeReference<Map<String,Object>>(){}));
    }
    @SuppressWarnings("unchecked") var ids = (java.util.List<Integer>) body.getOrDefault("videoIds", java.util.List.of());
    var accepted = ids.stream().filter(i -> i%13!=0).toList();
    var skipped = ids.stream().filter(i -> i%13==0).map(i -> Map.of("id", i, "reasonCode","DUPLICATE_CLUSTERED")).toList();
    var result = Map.of("jobId", "job-"+java.util.UUID.randomUUID(), "acceptedIds", accepted, "skipped", skipped);
    idem.save(key, bodyJson, om.writeValueAsString(result));
    return ApiResponse.of(result);
  }
}