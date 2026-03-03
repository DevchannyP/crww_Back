package com.project.modules.analysis.adapter.web;

import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/analysis")
public class AnalysisController {

    @GetMapping("/scene-detect")
    public ApiResponse<Map<String, Object>> sceneDetect() {
        return ApiResponse.of(Map.of("scenes", List.of(), "success", true));
    }

    @PostMapping("/beat-detect")
    public ApiResponse<Map<String, Object>> beatDetect(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("beats", List.of(), "success", true));
    }
}