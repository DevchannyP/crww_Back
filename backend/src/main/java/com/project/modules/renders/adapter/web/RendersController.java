package com.project.modules.renders.adapter.web;

import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/renders")
public class RendersController {

    @PostMapping("/preview")
    public ApiResponse<Map<String, Object>> preview(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("preview", "generated", "success", true));
    }

    @PostMapping("/final")
    public ApiResponse<Map<String, Object>> finalRender(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("render", "completed", "success", true));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<Map<String, Object>> cancel(@PathVariable Long id) {
        return ApiResponse.of(Map.of("cancelled", true, "id", id));
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> getRender(@PathVariable Long id) {
        return ApiResponse.of(Map.of("id", id, "status", "completed"));
    }

    @GetMapping("/{id}/log")
    public ApiResponse<Map<String, Object>> getLog(@PathVariable Long id) {
        return ApiResponse.of(Map.of("id", id, "log", "Render completed successfully"));
    }

    @GetMapping("/{id}/output")
    public ApiResponse<Map<String, Object>> getOutput(@PathVariable Long id) {
        return ApiResponse.of(Map.of("id", id, "output", "output.mp4"));
    }
}