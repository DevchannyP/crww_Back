package com.project.modules.schedules.adapter.web;

import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/schedules")
public class SchedulesController {

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> list() {
        return ApiResponse.of(List.of());
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("success", true, "id", 1));
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> get(@PathVariable Long id) {
        return ApiResponse.of(Map.of("id", id, "status", "active"));
    }

    @PatchMapping("/{id}")
    public ApiResponse<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("id", id, "updated", true));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Map<String, Object>> delete(@PathVariable Long id) {
        return ApiResponse.of(Map.of("id", id, "deleted", true));
    }

    @PostMapping("/{id}/trigger")
    public ApiResponse<Map<String, Object>> trigger(@PathVariable Long id) {
        return ApiResponse.of(Map.of("id", id, "triggered", true));
    }

    @PostMapping("/{id}/pause")
    public ApiResponse<Map<String, Object>> pause(@PathVariable Long id) {
        return ApiResponse.of(Map.of("id", id, "status", "paused"));
    }

    @PostMapping("/{id}/resume")
    public ApiResponse<Map<String, Object>> resume(@PathVariable Long id) {
        return ApiResponse.of(Map.of("id", id, "status", "running"));
    }

    @GetMapping("/pipelines")
    public ApiResponse<List<Map<String, Object>>> getPipelines() {
        return ApiResponse.of(List.of());
    }

    @GetMapping("/pipelines/{id}")
    public ApiResponse<Map<String, Object>> getPipelineStatus(@PathVariable String id) {
        return ApiResponse.of(Map.of("id", id, "status", "running"));
    }

    @GetMapping("/pipelines/{id}/logs")
    public ApiResponse<List<Map<String, Object>>> getPipelineLogs(@PathVariable String id) {
        return ApiResponse.of(List.of());
    }
}