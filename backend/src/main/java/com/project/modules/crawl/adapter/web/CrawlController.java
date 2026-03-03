package com.project.modules.crawl.adapter.web;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.crawl.adapter.persistence.*;
import com.project.modules.crawl.app.services.CrawlExecutor;
import com.project.modules.crawl.domain.JobStatus;
import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/crawl")
public class CrawlController {
  private final CrawlJobJpaRepository jobs;
  private final CrawlMapper mapper;
  private final CrawlScheduleJpaRepository schedules;
  private final CrawlExecutor executor;
  private final ObjectMapper om = new ObjectMapper();

  public CrawlController(CrawlJobJpaRepository jobs, CrawlMapper mapper, CrawlScheduleJpaRepository schedules, CrawlExecutor executor) {
    this.jobs = jobs; this.mapper = mapper; this.schedules = schedules; this.executor = executor;
  }

  @GetMapping("/models")
  public ApiResponse<Object> models(){
    try {
      var list = List.of(
        Map.of("id","simple-http","label","Simple HTTP","sources", List.of("reddit","web-embed"), "sttSupported", true),
        Map.of("id","headless-browser","label","Headless Browser","sources", List.of("reddit","tiktok","x","web-embed"), "sttSupported", true),
        Map.of("id","mobile-emulation","label","Mobile Emulation","sources", List.of("tiktok","x"), "sttSupported", true),
        Map.of("id","official-api","label","Official API","sources", List.of("youtube","reddit"), "sttSupported", true),
        Map.of("id","rss-feed","label","RSS Feed","sources", List.of("web-embed","youtube"), "sttSupported", false)
      );
      return ApiResponse.of(Map.of("success", true, "data", list));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @PostMapping("/jobs")
  public ApiResponse<Object> createJob(@RequestBody Map<String,Object> body){
    try {
      var e = new CrawlJobEntity();
      e.setSource((String)body.getOrDefault("source","youtube"));
      e.setModel((String)body.getOrDefault("model","official-api"));
      e.setUrl((String)body.get("url"));
      e.setQuery((String)body.get("query"));
      e.setFolder((String)body.get("folder"));
      e.setOptionsJson(toJson((Map<String,Object>)body.get("options")));
      e.setStatus(JobStatus.QUEUED);
      var saved = executor.enqueue(e);
      return ApiResponse.of(Map.of("success", true, "data", Map.of("id", saved.getId(), "status", saved.getStatus().name())));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @GetMapping("/jobs")
  public ApiResponse<Object> listJobs(){
    try {
      var list = jobs.findTop50ByOrderByCreatedAtDesc().stream().map(mapper::toMap).toList();
      return ApiResponse.of(Map.of("success", true, "data", list));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @GetMapping("/jobs/{id}")
  public ApiResponse<Object> getJob(@PathVariable Long id){
    try {
      var j = jobs.findById(id)
        .orElseThrow(() -> new RuntimeException("Crawl job not found: " + id));
      var map = new java.util.LinkedHashMap<String,Object>();
      map.put("id", j.getId()); map.put("status", j.getStatus().name()); map.put("itemId", j.getItemId()); map.put("sttJobId", j.getSttJobId());
      map.put("logs", mapper.fromJson(j.getLogsJson()).getOrDefault("logs", List.of()));
      map.put("materials", mapper.fromJson(j.getMaterialsJson()));
      return ApiResponse.of(Map.of("success", true, "data", map));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @PostMapping("/jobs/{id}/retry")
  public ApiResponse<Object> retry(@PathVariable Long id){
    try {
      var j = jobs.findById(id)
        .orElseThrow(() -> new RuntimeException("Crawl job not found: " + id));
      j.setStatus(JobStatus.QUEUED); j.setUpdatedAt(Instant.now()); jobs.save(j);
      executor.runSaved(j.getId());
      return ApiResponse.of(Map.of("success", true, "data", Map.of("id", j.getId(), "status", j.getStatus().name())));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @PostMapping("/schedules/presets")
  public ApiResponse<Object> presetDaily(@RequestBody Map<String,Object> body){
    try {
      int hour = ((Number)body.getOrDefault("hour", 3)).intValue();
      int minute = ((Number)body.getOrDefault("minute", 0)).intValue();
      boolean includeStt = (Boolean) body.getOrDefault("includeStt", Boolean.TRUE);
      var e = new CrawlScheduleEntity();
      e.setName("daily"); e.setCron("0 "+minute+" "+hour+" * * *"); e.setEnabled(true);
      e.setIncludeStt(includeStt); e.setNextRunAt(Instant.now().plusSeconds(60)); // start next minute
      var saved = schedules.save(e);
      var data = Map.of("id", saved.getId(), "cron", saved.getCron(), "enabled", saved.isEnabled(), "includeStt", saved.isIncludeStt());
      return ApiResponse.of(Map.of("success", true, "data", data));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  private String toJson(Map<String,Object> m){ try { return m==null? null: om.writeValueAsString(m); } catch(Exception e){ return null; } }
}