package com.project.modules.library.adapter.web;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.library.adapter.persistence.*;
import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/downloads/snapshots")
public class SnapshotController {
  private final SnapshotJpaRepository snapshots;
  private final SnapshotItemJpaRepository snapItems;
  private final VideoItemJpaRepository videos;
  private final ObjectMapper om = new ObjectMapper();

  public SnapshotController(SnapshotJpaRepository snapshots, SnapshotItemJpaRepository snapItems, VideoItemJpaRepository videos){
    this.snapshots = snapshots; this.snapItems = snapItems; this.videos = videos;
  }

  @GetMapping
  public ApiResponse<List<Map<String,Object>>> list(){
    var list = snapshots.findAll().stream()
      .sorted(Comparator.comparing(SnapshotEntity::getCreatedAt).reversed())
      .map(s -> {
        Map<String,Object> filters = Map.of();
        try { filters = om.readValue(Optional.ofNullable(s.getFiltersJson()).orElse("{}"), new TypeReference<Map<String,Object>>(){}); } catch(Exception ignore){}
        return Map.of(
          "id", s.getId(), "createdAt", s.getCreatedAt().toString(),
          "totalCount", s.getTotalCount(), "filters", filters, "hash", s.getHash()
        );
      }).toList();
    return ApiResponse.of(list);
  }

  @PostMapping
  public ApiResponse<Map<String,Object>> create(@RequestBody(required=false) Map<String,Object> body){
    Map<String,Object> filters = body==null? Map.of() : (Map<String,Object>)body.getOrDefault("filters", Map.of());
    var e = new SnapshotEntity();
    var id = "snap-"+ java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
      .withZone(java.time.ZoneOffset.UTC).format(Instant.now());
    e.setId(id); e.setCreatedAt(Instant.now()); e.setFiltersJson(writeJSON(filters)); e.setHash("sha256:mock");

    var all = videos.findAll();
    e.setTotalCount(all.size());
    snapshots.save(e);

    // 스냅샷 항목 저장
    for (var v : all){
      var si = new SnapshotItemEntity();
      si.setSnapshotId(id);
      si.setVideoId(v.getId());
      si.setKey(id + "#" + v.getId());
      si.setTitle(v.getTitle());
      si.setTagsCsv(v.getTagsCsv());
      si.setChecksum(v.getChecksum());
      si.setFileSize(v.getFileSize());
      si.setDuration(v.getDuration());
      snapItems.save(si);
    }

    return ApiResponse.of(Map.of(
      "id", e.getId(), "createdAt", e.getCreatedAt().toString(),
      "totalCount", e.getTotalCount(), "filters", filters, "hash", "sha256:mock"
    ));
  }

  private String writeJSON(Object o){
    try { return om.writeValueAsString(o); } catch(Exception e){ return "{}"; }
  }
}