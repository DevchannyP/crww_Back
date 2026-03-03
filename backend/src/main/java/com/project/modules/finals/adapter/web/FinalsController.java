package com.project.modules.finals.adapter.web;

import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/finals")
public class FinalsController {

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> list() {
        return ApiResponse.of(List.of());
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> get(@PathVariable Long id) {
        return ApiResponse.of(Map.of("id", id, "status", "completed"));
    }

    @PatchMapping("/{id}")
    public ApiResponse<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("id", id, "updated", true));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Map<String, Object>> delete(@PathVariable Long id) {
        return ApiResponse.of(Map.of("id", id, "deleted", true));
    }

    @GetMapping("/{id}/download")
    public ApiResponse<Map<String, Object>> download(@PathVariable Long id) {
        return ApiResponse.of(Map.of("id", id, "downloadUrl", "/files/final_" + id + ".mp4"));
    }

    @GetMapping("/scheduler")
    public ApiResponse<Map<String, Object>> getScheduler() {
        return ApiResponse.of(Map.of("status", "active", "pipelines", List.of()));
    }

    @PatchMapping("/scheduler")
    public ApiResponse<Map<String, Object>> updateScheduler(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("updated", true));
    }

    @PostMapping("/scheduler/pipelines/{id}/pause")
    public ApiResponse<Map<String, Object>> pausePipeline(@PathVariable String id) {
        return ApiResponse.of(Map.of("id", id, "status", "paused"));
    }

    @PostMapping("/scheduler/pipelines/{id}/resume")
    public ApiResponse<Map<String, Object>> resumePipeline(@PathVariable String id) {
        return ApiResponse.of(Map.of("id", id, "status", "running"));
    }

    @PostMapping("/scheduler/pipelines/{id}/stop")
    public ApiResponse<Map<String, Object>> stopPipeline(@PathVariable String id) {
        return ApiResponse.of(Map.of("id", id, "status", "stopped"));
    }
}