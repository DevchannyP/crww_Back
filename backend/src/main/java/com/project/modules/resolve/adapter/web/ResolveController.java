package com.project.modules.resolve.adapter.web;

import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/resolve")
public class ResolveController {

    @PostMapping("/local/run")
    public ApiResponse<Map<String, Object>> resolveLocalRun(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("resolved", true, "success", true));
    }
}