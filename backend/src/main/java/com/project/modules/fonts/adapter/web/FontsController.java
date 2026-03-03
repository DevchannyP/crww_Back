package com.project.modules.fonts.adapter.web;

import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/fonts")
public class FontsController {

    @GetMapping("/status")
    public ApiResponse<Map<String, Object>> getStatus() {
        return ApiResponse.of(Map.of("status", "ready", "available", true));
    }
}