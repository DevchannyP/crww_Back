package com.project.modules.audio.adapter.web;

import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/audio")
public class AudioController {

    @GetMapping("/packs")
    public ApiResponse<List<Map<String, Object>>> getPacks() {
        return ApiResponse.of(List.of());
    }

    @GetMapping("/packs/{id}")
    public ApiResponse<Map<String, Object>> getPack(@PathVariable String id) {
        return ApiResponse.of(Map.of("id", id, "name", "Sample Pack"));
    }

    @GetMapping("/bgms")
    public ApiResponse<List<Map<String, Object>>> getBgms() {
        return ApiResponse.of(List.of());
    }

    @PostMapping("/bgms")
    public ApiResponse<Map<String, Object>> saveBgm(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("success", true, "id", 1));
    }

    @GetMapping("/sfx")
    public ApiResponse<List<Map<String, Object>>> getSfx() {
        return ApiResponse.of(List.of());
    }

    @PostMapping("/sfx")
    public ApiResponse<Map<String, Object>> saveSfx(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("success", true, "id", 1));
    }

    @PostMapping("/analysis/beat")
    public ApiResponse<Map<String, Object>> analysisBeat(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("beats", List.of(), "success", true));
    }

    @PostMapping("/analysis/vad")
    public ApiResponse<Map<String, Object>> analysisVad(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("segments", List.of(), "success", true));
    }

    @PostMapping("/placement/apply")
    public ApiResponse<Map<String, Object>> placementApply(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("applied", true, "success", true));
    }

    @PostMapping("/loudness/normalize")
    public ApiResponse<Map<String, Object>> loudnessNormalize(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("normalized", true, "success", true));
    }

    @PostMapping("/preview")
    public ApiResponse<Map<String, Object>> preview(@RequestBody Map<String, Object> body) {
        return ApiResponse.of(Map.of("preview", "generated", "success", true));
    }

    @GetMapping("/mix/logs")
    public ApiResponse<List<Map<String, Object>>> getMixLogs() {
        return ApiResponse.of(List.of());
    }
}