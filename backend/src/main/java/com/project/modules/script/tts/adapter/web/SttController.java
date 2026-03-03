package com.project.modules.script.tts.adapter.web;

import com.project.modules.script.tts.adapter.persistence.SttJobJpaRepository;
import com.project.modules.script.tts.app.SttService;
import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/stt")
public class SttController {
  private final SttService service;
  private final SttJobJpaRepository repo;
  public SttController(SttService service, SttJobJpaRepository repo){ this.service = service; this.repo = repo; }

  @GetMapping("/engines")
  public ApiResponse<Map<String, Object>> engines(){ 
    return ApiResponse.of(Map.of("data", service.listEngines())); 
  }

  @GetMapping("/jobs/{id}")
  public ApiResponse<Object> get(@PathVariable Long id){ 
    try {
      var job = repo.findById(id)
        .orElseThrow(() -> new RuntimeException("STT job not found: " + id));
      return ApiResponse.of(Map.of("success", true, "data", job));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @PostMapping("/jobs/{id}/retry")
  public ApiResponse<Object> retry(@PathVariable Long id){
    try {
      var e = service.retry(id);
      return ApiResponse.of(Map.of("success", true, "data", Map.of("id", e.getId(), "status", e.getStatus().name())));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }
}