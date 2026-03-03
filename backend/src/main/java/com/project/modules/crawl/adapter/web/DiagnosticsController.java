package com.project.modules.crawl.adapter.web;

import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/crawl/diagnostics")
public class DiagnosticsController {
  @PostMapping("/run")
  public ApiResponse<Map<String,Object>> run(@RequestBody(required=false) Map<String,Object> req){
    // MVP: static diagnostics
    return ApiResponse.of(Map.of(
      "connectivity", "ok",
      "render", "ok",
      "login", req!=null && Boolean.TRUE.equals(req.get("useLogin"))? "required" : "skip",
      "robots", "ok",
      "recommendedModel", "official-api",
      "warnings", new String[]{"respect-rate-limits"}
    ));
  }
}