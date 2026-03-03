package com.project.modules.effects.adapter.web;

import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/effects")
public class EffectsController {

    @GetMapping("/templates")
    public ApiResponse<List<Map<String, Object>>> listTemplates() {
        return ApiResponse.of(List.of());
    }

    @PostMapping("/templates")
    public ApiResponse<Map<String, Object>> createTemplate(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("success", true, "id", 1));
    }

    @PostMapping("/instances")
    public ApiResponse<Map<String, Object>> createInstance(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("success", true, "instance", "created"));
    }
}