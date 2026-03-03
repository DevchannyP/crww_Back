package com.project.modules.crawl.adapter.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.crawl.adapter.persistence.ParserTemplateEntity;
import com.project.modules.crawl.adapter.persistence.ParserTemplateJpaRepository;
import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/crawl/parser-templates")
public class ParserTemplateController {
  private final ParserTemplateJpaRepository repo;
  private final ObjectMapper om = new ObjectMapper();

  public ParserTemplateController(ParserTemplateJpaRepository repo){ this.repo = repo; }

  @PostMapping
  public ApiResponse<ParserTemplateEntity> save(@RequestBody ParserTemplateEntity e){
    e.setCreatedAt(Instant.now()); return ApiResponse.of(repo.save(e));
  }

  @GetMapping
  public ApiResponse<Object> list(){ return ApiResponse.of(repo.findAll()); }

  @PostMapping("/test")
  public ApiResponse<Map<String,Object>> test(@RequestBody Map<String,Object> body){
    // MVP: echo normalized fields
    var sample = Map.of("title","샘플 제목","author","샘플 작성자","ratingValue",4.6,"ratingCount",3120);
    return ApiResponse.of(Map.of("ok", true, "normalized", sample));
  }
}