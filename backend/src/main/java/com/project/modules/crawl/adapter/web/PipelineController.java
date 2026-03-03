package com.project.modules.crawl.adapter.web;

import com.project.modules.crawl.adapter.persistence.CrawlJobEntity;
import com.project.modules.crawl.adapter.persistence.CrawlJobJpaRepository;
import com.project.modules.crawl.app.services.CrawlExecutor;
import com.project.modules.crawl.domain.JobStatus;
import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/pipelines")
public class PipelineController {
  private final CrawlExecutor executor;
  private final CrawlJobJpaRepository jobs;

  public PipelineController(CrawlExecutor executor, CrawlJobJpaRepository jobs){ this.executor = executor; this.jobs = jobs; }

  @PostMapping("/run")
  public ApiResponse<Map<String,Object>> run(@RequestBody Map<String,Object> body){
    var st = (Map<String,Object>) ((java.util.List<?>) body.get("stages")).get(0);
    var p = (Map<String,Object>) st.get("params");
    var e = new CrawlJobEntity();
    e.setSource((String)p.getOrDefault("source","youtube"));
    e.setModel((String)p.getOrDefault("model","official-api"));
    e.setQuery((String)p.get("query"));
    e.setStatus(JobStatus.QUEUED);
    e.setOptionsJson("{\"stt\":{\"enabled\":true}}");
    var saved = executor.enqueue(e);
    return ApiResponse.of(Map.of("pipelineId","p-"+saved.getId(),"status","QUEUED","crawlJobId",saved.getId()));
  }

  @PostMapping("/schedules")
  public ApiResponse<Map<String,Object>> schedule(@RequestBody Map<String,Object> body){
    // MVP: echo
    return ApiResponse.of(Map.of("ok", true, "message", "schedule saved"));
  }
}