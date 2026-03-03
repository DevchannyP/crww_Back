package com.project.modules.crawl.app.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.crawl.adapter.persistence.*;
import com.project.modules.crawl.domain.JobStatus;
import com.project.modules.script.tts.app.SttService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.Executors;

@Service
public class CrawlExecutor {
  private final CrawlJobJpaRepository jobs;
  private final CrawlItemJpaRepository items;
  private final CommentJpaRepository comments;
  private final ReviewJpaRepository reviews;
  private final CrawlMapper mapper;
  private final SttService sttService;
  private final ObjectMapper om = new ObjectMapper();

  public CrawlExecutor(CrawlJobJpaRepository jobs, CrawlItemJpaRepository items, CommentJpaRepository comments, ReviewJpaRepository reviews, CrawlMapper mapper, SttService sttService) {
    this.jobs = jobs; this.items = items; this.comments = comments; this.reviews = reviews; this.mapper = mapper; this.sttService = sttService;
  }

  @Transactional
  public CrawlJobEntity enqueue(CrawlJobEntity e) {
    e.setStatus(JobStatus.QUEUED); e.setCreatedAt(Instant.now()); e.setUpdatedAt(Instant.now());
    var saved = jobs.save(e);
    Executors.newSingleThreadExecutor().submit(() -> runSaved(saved.getId()));
    return saved;
  }

  // Simple fallback chain for MVP
  private List<String> fallbackChain(String model){
    return switch(model){
      case "official-api" -> List.of("official-api","headless-browser","mobile-emulation");
      case "headless-browser" -> List.of("headless-browser","mobile-emulation","simple-http");
      case "mobile-emulation" -> List.of("mobile-emulation","headless-browser","simple-http");
      default -> List.of(model,"headless-browser");
    };
  }

  @Transactional
  public void runSaved(Long id){
    var e = jobs.findById(id).orElseThrow();
    e.setStatus(JobStatus.RUNNING); e.setUpdatedAt(Instant.now()); jobs.save(e);

    try {
      // Simulated diagnostics & fetch with fallback
      boolean success = false;
      for (var m : fallbackChain(e.getModel())) {
        Thread.sleep(250);
        if (!Objects.equals(m, e.getModel())) {
          var logs = new ArrayList<String>();
          logs.addAll((List<String>) mapper.logsOf(e).getOrDefault("logs", List.of()));
          logs.add("fallback: trying model=" + m);
          mapper.setLogs(e, Map.of("logs", logs));
        }
        // Simulate success on first or second try
        success = true; e.setModel(m); break;
      }
      if (!success) throw new IllegalStateException("fetch failed");

      // Create item & meta
      var itemId = "item_" + e.getId();
      e.setItemId(itemId);

      var item = new CrawlItemEntity();
      item.setId(itemId); item.setSource(e.getSource());
      item.setUrl(Optional.ofNullable(e.getUrl()).orElse("https://example.com/"+itemId));
      item.setTitle(Optional.ofNullable(e.getQuery()).orElse("Untitled"));
      item.setDurationSec(480); item.setPublishedAt(Instant.now());
      item.setAuthorId("ch_123"); item.setAuthorName("TechChannel");
      item.setEngagementJson("{\"view\":120345,\"like\":5600,\"reply\":320}");
      item.setRatingJson("null");
      item.setCommentStatsJson("{\"total\":2450,\"sampled\":200}");
      item.setMaterialPackJson("{\"summaryFile\":\"storage/material/"+itemId+"/summary.md\"}");
      items.save(item);

      // Seed comments/reviews (sample)
      for (int i=0;i<5;i++){
        var c = new CommentEntity();
        c.setId("c_"+itemId+"_"+i); c.setItemId(itemId); c.setSource(e.getSource());
        c.setDepth(0); c.setAuthorName("user"+i); c.setText("샘플 코멘트 "+i);
        c.setLang("ko"); c.setCreatedAt(Instant.now());
        c.setEngagementJson("{\"like\":"+(10+i)+",\"reply\":"+i+"}");
        c.setToxicityScore(0.05);
        c.setThreadKey("root_c_"+itemId+"_"+i);
        comments.save(c);
      }
      var r = new ReviewEntity();
      r.setId("r_"+itemId+"_1"); r.setItemId(itemId); r.setSource("web-embed"); r.setTitle("재미있고 유익함");
      r.setText("세부 설명이 좋았어요"); r.setAuthorName("Park"); r.setRating(5); r.setLang("ko"); r.setVerifiedPurchase(Boolean.FALSE);
      r.setCreatedAt(Instant.now());
      reviews.save(r);

      mapper.setMaterials(e, Map.of(
        "materialPack", Map.of(
          "commentsFile", "storage/material/"+itemId+"/comments.jsonl",
          "reviewsFile", "storage/material/"+itemId+"/reviews.jsonl",
          "summaryFile", "storage/material/"+itemId+"/summary.md"
        )
      ));

      var logs = new ArrayList<String>();
      logs.add("diagnostics: ok"); logs.add("fetch: ok"); logs.add("parse: ok");
      mapper.setLogs(e, Map.of("logs", logs));

      e.setStatus(JobStatus.SUCCEEDED); e.setUpdatedAt(Instant.now()); jobs.save(e);

      if (mapper.sttEnabled(e)) {
        var sttJob = sttService.createFromCrawl(e.getId(), e.getItemId(), e.getOptionsJson());
        e.setSttJobId(sttJob.getId()); jobs.save(e);
      }
    } catch (Exception ex) {
      e.setStatus(JobStatus.FAILED); e.setUpdatedAt(Instant.now());
      mapper.setLogs(e, Map.of("error", ex.getMessage()));
      jobs.save(e);
    }
  }
}