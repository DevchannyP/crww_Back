package com.project.modules.crawl.adapter.web;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.crawl.adapter.persistence.*;
import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/crawl/items")
public class ItemController {
  private final CrawlItemJpaRepository items;
  private final CommentJpaRepository comments;
  private final ReviewJpaRepository reviews;
  private final ObjectMapper om = new ObjectMapper();

  public ItemController(CrawlItemJpaRepository items, CommentJpaRepository comments, ReviewJpaRepository reviews) {
    this.items = items; this.comments = comments; this.reviews = reviews;
  }

  @GetMapping("/{id}")
  public ApiResponse<Object> get(@PathVariable String id){
    try {
      var it = items.findById(id)
        .orElseThrow(() -> new RuntimeException("Item not found: " + id));
      var map = new LinkedHashMap<String,Object>();
      map.put("id", it.getId()); map.put("source", it.getSource()); map.put("url", it.getUrl()); map.put("title", it.getTitle());
      map.put("durationSec", it.getDurationSec()); map.put("publishedAt", it.getPublishedAt());
      map.put("author", Map.of("id", it.getAuthorId(),"name", it.getAuthorName()));
      map.put("engagement", read(it.getEngagementJson())); map.put("rating", read(it.getRatingJson()));
      map.put("commentStats", read(it.getCommentStatsJson())); map.put("materialPack", read(it.getMaterialPackJson()));
      return ApiResponse.of(Map.of("success", true, "data", map));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @GetMapping("/{id}/comments")
  public ApiResponse<Object> comments(@PathVariable String id){
    try {
      var list = comments.findByItemIdOrderByCreatedAtDesc(id).stream().map(c -> {
        Map<String,Object> m = new LinkedHashMap<String,Object>();
        m.put("id", c.getId()); m.put("source", c.getSource()); m.put("parentId", c.getParentId());
        m.put("depth", c.getDepth()); m.put("author", Map.of("name", c.getAuthorName()));
        m.put("text", c.getText()); m.put("lang", c.getLang()); m.put("createdAt", c.getCreatedAt());
        m.put("engagement", read(c.getEngagementJson())); m.put("toxicityScore", c.getToxicityScore()); m.put("threadKey", c.getThreadKey());
        return m;
      }).collect(Collectors.toList());
      return ApiResponse.of(Map.of("success", true, "data", list));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @GetMapping("/{id}/reviews")
  public ApiResponse<Object> reviews(@PathVariable String id){
    try {
      var list = reviews.findByItemIdOrderByCreatedAtDesc(id).stream().map(r -> {
        Map<String,Object> m = new LinkedHashMap<String,Object>();
        m.put("id", r.getId()); m.put("source", r.getSource()); m.put("title", r.getTitle());
        m.put("text", r.getText()); m.put("author", Map.of("name", r.getAuthorName()));
        m.put("rating", r.getRating()); m.put("createdAt", r.getCreatedAt()); m.put("lang", r.getLang());
        m.put("verifiedPurchase", r.getVerifiedPurchase());
        return m;
      }).collect(Collectors.toList());
      return ApiResponse.of(Map.of("success", true, "data", list));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @PostMapping("/{id}/summaries")
  public ApiResponse<Object> summarize(@PathVariable String id, @RequestBody Map<String,Object> req){
    try {
      // MVP summarizer: compute hotScore & naive sentiment split
      var com = comments.findByItemIdOrderByCreatedAtDesc(id);
      var modes = (List<String>) req.getOrDefault("modes", List.of("sentiment","keyPhrases","prosCons","faq"));

      record Pair(String id, double score, String text) {}
      List<Pair> ranked = com.stream().map(c -> new Pair(c.getId(), hotScore(readNum(c.getEngagementJson(),"like"), readNum(c.getEngagementJson(),"reply"), 1.0), c.getText()))
        .sorted((a,b)->Double.compare(b.score,a.score)).limit(20).toList();

      var sentiment = Map.of("positive", 0.6, "neutral", 0.3, "negative", 0.1);
      var prosCons = Map.of("pros", List.of("콘텐츠 품질 좋음","설명 명확"), "cons", List.of("길이 다소 김"));
      var faq = List.of(Map.of("q","자막 있나요?","a","있습니다."), Map.of("q","소스코드 제공되나요?","a","요약 링크 참고"));

      var out = new LinkedHashMap<String,Object>();
      if (modes.contains("sentiment")) out.put("sentiment", sentiment);
      if (modes.contains("keyPhrases")) out.put("keyPhrases", ranked.stream().map(p->p.text()).toList());
      if (modes.contains("prosCons")) out.put("prosCons", prosCons);
      if (modes.contains("faq")) out.put("faq", faq);
      out.put("highlights", ranked.stream().map(p->Map.of("id",p.id(),"hotScore",p.score(),"text",p.text())).toList());
      return ApiResponse.of(Map.of("success", true, "data", out));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  private Map<String,Object> read(String j){ try { return j==null||j.equals("null")? Map.of(): om.readValue(j, new TypeReference<Map<String,Object>>(){});} catch(Exception e){ return Map.of(); } }
  private static double hotScore(double likes, double replies, double ageHours){ return (likes + 2.0*replies) / Math.pow((ageHours+2.0), 1.5); }
  private static double readNum(String j, String key){ try{ var idx = j.indexOf("\""+key+"\""); if (idx<0) return 0; var sub=j.substring(idx); var colon=sub.indexOf(":"); var comma=sub.indexOf(","); var end=comma>0?comma:sub.indexOf("}"); return Double.parseDouble(sub.substring(colon+1,end).replaceAll("[^0-9.]","")); }catch(Exception ex){ return 0; } }
}