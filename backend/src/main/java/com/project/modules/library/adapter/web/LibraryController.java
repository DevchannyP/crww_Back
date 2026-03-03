package com.project.modules.library.adapter.web;

import com.project.modules.library.adapter.persistence.VideoItemEntity;
import com.project.modules.library.adapter.persistence.VideoItemJpaRepository;
import com.project.modules.library.app.services.DiffService;
import com.project.shared.dto.ApiResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@RestController
public class LibraryController {
  private final VideoItemJpaRepository videos;
  private final DiffService diffService;

  public LibraryController(VideoItemJpaRepository videos, DiffService diffService){
    this.videos = videos; this.diffService = diffService; seedIfEmpty();
  }

  private void seedIfEmpty(){
    if(videos.count()==0){
      for(int i=1; i<=60; i++){
        var v = new VideoItemEntity();
        v.setTitle("Sample Video "+i); v.setFolderId( (i%5)+1 ); v.setDuration( 30.0 + (i%300) );
        v.setResolution("1920x1080"); v.setPath("assets/raw/sample_"+i+".mp4"); v.setFileSize(10_000_000L + i*1_000);
        v.setChecksum("sha256:"+i); v.setSourceUrl("https://example.com/"+i); v.setDownloadedAt(Instant.now().minusSeconds(i*1000L));
        v.setSttConfidence( (i%3==0)? null : 0.7 + (i%20)/100.0 ); v.setRating((i%5)); v.setDuplicateGroupId( (i%10==0)?"dup-g"+(i/10): null );
        v.setIsCorrupted(i%37==0); v.setCreatedAt(Instant.now()); v.setLastSeenAt(Instant.now());
        v.setTagsCsv((i%2==0?"cats":"dogs") + (i%3==0?",shorts":""));
        videos.save(v);
      }
    }
  }

  @GetMapping("/videos")
  public ApiResponse<Object> list(@RequestParam Map<String,String> q){
    try {
      var page = Integer.parseInt(q.getOrDefault("page","1"));
      var pageSize = Integer.parseInt(q.getOrDefault("pageSize","40"));
      var sort = q.getOrDefault("sort","recent");
      var sinceSnap = q.get("sinceSnapshot");
      var diff = q.get("diff");
      var folderFilter = q.get("folders"); // "1,2"
      var search = q.getOrDefault("q","");

      // Legacy diff 기능은 기존 방식 유지
      if(sinceSnap != null && diff != null) {
        // 기존 diff 로직 유지 (대안 필요)
        var tagFilter = q.get("tags");
        var tagSet = tagFilter==null? List.<String>of() : Arrays.asList(tagFilter.split(","));
        var folderSet = folderFilter==null? List.<String>of() : Arrays.asList(folderFilter.split(","));
        
        java.util.function.Predicate<VideoItemEntity> baseFilter = (v) -> {
          boolean passTags = tagSet.isEmpty() || tagSet.stream()
            .allMatch(t -> Arrays.asList(Optional.ofNullable(v.getTagsCsv()).orElse("").split(",")).contains(t));
          boolean passFolders = folderSet.isEmpty() || folderSet.stream()
            .anyMatch(f -> Objects.equals(String.valueOf(v.getFolderId()), f));
          boolean passSearch = search.isBlank() || Optional.ofNullable(v.getTitle()).orElse("").toLowerCase().contains(search.toLowerCase());
          return passTags && passFolders && passSearch;
        };
        
        var dtoItems = diffService.diff(sinceSnap, diff, baseFilter);
        return ApiResponse.of(Map.of("success", true, "data", Map.of("items", dtoItems, "total", dtoItems.size())));
      }
      
      // 최적화된 데이터베이스 쿼리 사용
      List<Integer> folderIds = null;
      if (folderFilter != null && !folderFilter.isEmpty()) {
        folderIds = Arrays.stream(folderFilter.split(","))
                         .map(Integer::parseInt)
                         .collect(Collectors.toList());
      }
      
      String searchTerm = search.isBlank() ? null : search;
      Pageable pageable = PageRequest.of(page - 1, pageSize);
      
      Page<VideoItemEntity> videoPage = videos.findVideosWithFilters(
          folderIds, searchTerm, null, sort, pageable);
      
      List<Map<String,Object>> dtoItems = videoPage.getContent()
          .stream()
          .map(this::toDtoNoDiff)
          .collect(Collectors.toList());
      
      return ApiResponse.of(Map.of(
          "success", true,
          "data", Map.of(
              "items", dtoItems,
              "total", videoPage.getTotalElements(),
              "totalPages", videoPage.getTotalPages(),
              "currentPage", page
          )
      ));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @GetMapping("/videos/{id}")
  public ApiResponse<Map<String,Object>> get(@PathVariable Long id){
    try {
      var v = videos.findById(id)
        .orElseThrow(() -> new RuntimeException("Video not found: " + id));
      return ApiResponse.of(toDtoNoDiff(v));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @PatchMapping("/videos/{id}")
  public ApiResponse<Map<String,Object>> patch(@PathVariable Long id, @RequestBody Map<String,Object> body){
    try {
      var v = videos.findById(id)
        .orElseThrow(() -> new RuntimeException("Video not found: " + id));
      if(body.containsKey("rating")) {
        int r = Math.max(0, Math.min(5, ((Number)body.get("rating")).intValue()));
        v.setRating(r);
      }
      if(body.containsKey("tags")){
        @SuppressWarnings("unchecked") var tags = (java.util.List<String>) body.get("tags");
        v.setTagsCsv(String.join(",", tags));
      }
      videos.save(v);
      return ApiResponse.of(toDtoNoDiff(v));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @DeleteMapping("/videos/{id}")
  public ApiResponse<Object> delete(@PathVariable Long id){
    try {
      if (!videos.existsById(id)) {
        return ApiResponse.of(Map.of("success", false, "message", "Video not found: " + id));
      }
      videos.deleteById(id);
      return ApiResponse.of(Map.of("success", true, "message", "Video deleted successfully"));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @PostMapping("/videos/{id}/analyze")
  public ApiResponse<Object> analyze(@PathVariable Long id){
    try {
      var v = videos.findById(id)
        .orElseThrow(() -> new RuntimeException("Video not found: " + id));
      v.setDuration(Optional.ofNullable(v.getDuration()).orElse(0.0) + 0.1); // mock
      videos.save(v);
      return ApiResponse.of(Map.of("success", true, "message", "Video analyzed successfully"));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @GetMapping("/folders")
  public ApiResponse<List<Map<String,Object>>> folders(){
    return ApiResponse.of(java.util.List.of(1,2,3,4,5).stream().map(i -> {
      Map<String,Object> map = new java.util.HashMap<>();
      map.put("id", i);
      map.put("name", "Folder "+i);
      return map;
    }).toList());
  }

  @GetMapping("/tags")
  public ApiResponse<List<String>> tags(){
    return ApiResponse.of(List.of("cats","dogs","shorts","longform","tech","music"));
  }

  @GetMapping("/videos/clusters")
  public ApiResponse<List<Map<String,Object>>> clusters(){
    try {
      Map<String, List<Long>> map = new LinkedHashMap<>();
      // 데이터베이스에서 중복 그룹이 있는 것만 조회하여 메모리 사용량 최적화
      var duplicateVideos = videos.findAllWithDuplicateGroups();
      
      for (var v : duplicateVideos) {
        map.computeIfAbsent(v.getDuplicateGroupId(), k-> new ArrayList<>()).add(v.getId());
      }
      var list = map.entrySet().stream().map(e -> Map.of("id", e.getKey(), "items", e.getValue())).toList();
      return ApiResponse.of(list);
    } catch (Exception e) {
      return ApiResponse.of(List.of());
    }
  }

  @PostMapping("/videos/dedup")
  public ApiResponse<Map<String,Object>> dedup(@RequestBody Map<String,Object> body){
    return ApiResponse.of(Map.of("strategy", body.get("strategy"), "clusters", 3));
  }

  @PostMapping("/videos/smart-preview")
  public ApiResponse<Map<String,Object>> smartPreview(@RequestBody Map<String,Object> body){
    var rules = (Map<String,Object>) body.getOrDefault("rules", Map.of());
    int ratingGte = ((Number) rules.getOrDefault("ratingGte", 4)).intValue();
    double sttGte = ((Number) rules.getOrDefault("sttConfidenceGte", 0.8)).doubleValue();
    var range = (java.util.List<?>)rules.getOrDefault("durationSecBetween", java.util.List.of(0, 100000));
    int minDur = ((Number)range.get(0)).intValue();
    int maxDur = ((Number)range.get(1)).intValue();

    Pageable pageable = PageRequest.of(0, 1000);
    var filteredVideos = videos.findVideosBySmartPreviewCriteria(ratingGte, sttGte, (double)minDur, (double)maxDur, pageable);
    var ids = filteredVideos.stream().map(VideoItemEntity::getId).toList();

    return ApiResponse.of(Map.of("ids", ids));
  }

  private Map<String,Object> toDtoNoDiff(VideoItemEntity v){
    String csv = Optional.ofNullable(v.getTagsCsv()).orElse("");
    return new LinkedHashMap<>() {{
      put("id", v.getId()); put("title", v.getTitle()); put("folderId", v.getFolderId());
      put("duration", v.getDuration()); put("resolution", v.getResolution()); put("path", v.getPath());
      put("fileSize", v.getFileSize()); put("checksum", v.getChecksum()); put("sourceUrl", v.getSourceUrl());
      put("downloadedAt", v.getDownloadedAt()!=null? v.getDownloadedAt().toString(): null);
      put("sttConfidence", v.getSttConfidence()); put("rating", v.getRating()); put("duplicateGroupId", v.getDuplicateGroupId());
      put("isCorrupted", v.getIsCorrupted()); put("createdAt", v.getCreatedAt()!=null? v.getCreatedAt().toString(): null);
      put("lastSeenAt", v.getLastSeenAt()!=null? v.getLastSeenAt().toString(): null);
      put("tags", csv.isBlank()? java.util.List.of() : java.util.Arrays.asList(csv.split(",")));
    }};
  }
}