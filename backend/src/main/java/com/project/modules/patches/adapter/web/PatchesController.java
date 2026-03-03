package com.project.modules.patches.adapter.web;

import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/patches")
public class PatchesController {

    @PostMapping
    public ApiResponse<Map<String, Object>> createPatch(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("success", true, "id", 1));
    }

    @PostMapping("/apply")
    public ApiResponse<Map<String, Object>> applyPatch(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("applied", true, "success", true));
    }

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> listPatches(@RequestParam(required = false) Long finalId) {
        return ApiResponse.of(List.of());
    }
}