package com.project.modules.integrations.adapter.web;
import com.project.modules.integrations.app.services.HealthcheckService; import com.project.modules.integrations.app.services.IntegrationService; import com.project.modules.integrations.app.services.TestCallService;
import com.project.modules.integrations.domain.HealthcheckResult; import com.project.modules.integrations.domain.Integration; import com.project.shared.dto.ApiResponse;
import jakarta.validation.Valid; import org.springframework.http.*; import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/integrations")
public class IntegrationController {
  private final IntegrationService service; private final HealthcheckService health; private final TestCallService test;
  public IntegrationController(IntegrationService service, HealthcheckService health, TestCallService test) { this.service = service; this.health = health; this.test = test; }

  @GetMapping
  public ApiResponse<List<Integration>> list(@RequestParam Optional<String> q, @RequestParam Optional<String> driver, @RequestParam Optional<String> status, @RequestParam Optional<String> sort) {
    return ApiResponse.of(service.list(q, driver, status, sort));
  }

  @PostMapping
  public ResponseEntity<ApiResponse<Integration>> create(@RequestBody @Valid Integration body) {
    var created = service.create(body);
    return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of(created));
  }

  @PatchMapping("/{id}")
  public ApiResponse<Integration> update(@PathVariable Long id, @RequestBody Map<String,Object> patch) { return ApiResponse.of(service.update(id, patch)); }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(@PathVariable Long id) { service.delete(id); return ResponseEntity.noContent().build(); }

  @PostMapping("/{id}/healthcheck")
  public ApiResponse<HealthcheckResult> healthcheck(@PathVariable Long id, @RequestHeader(value = "X-Token", required = false) String overrideToken) {
    return ApiResponse.of(health.run(id, overrideToken));
  }

  @PostMapping("/{id}/test")
  public ApiResponse<Map<String,Object>> test(@PathVariable Long id, @RequestHeader(value = "X-Token", required = false) String overrideToken) {
    return ApiResponse.of(test.run(id, overrideToken));
  }

  @GetMapping("/export")
  public ResponseEntity<byte[]> exportAll() {
    var bytes = service.exportAll();
    var headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=integrations.json");
    return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
  }

  @PostMapping("/import")
  public ApiResponse<Map<String,Object>> importAll(@RequestBody Map<String,Object> body) { return ApiResponse.of(service.importAll(body)); }
}