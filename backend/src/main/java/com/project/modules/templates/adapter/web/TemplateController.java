package com.project.modules.templates.adapter.web;

import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/templates")
public class TemplateController {

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> listTemplates() {
        // Minimal implementation - returns empty list to prevent 404
        return ApiResponse.of(List.of());
    }

    @PostMapping("/{id}/validate")
    public ApiResponse<Map<String, Object>> validate(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("valid", true, "id", id));
    }

    @PostMapping("/{id}/bind")
    public ApiResponse<Map<String, Object>> bind(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("success", true, "id", id));
    }

    @PostMapping("/{id}/materialize")
    public ApiResponse<Map<String, Object>> materialize(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("success", true, "id", id));
    }
}