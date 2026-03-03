package com.project.modules.publish.youtube.adapter.web;

import com.project.modules.publish.youtube.app.services.YtTemplateRegistryService;
import com.project.modules.publish.youtube.app.services.YtGuardService;
import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
public class YoutubeTemplatesController {
  private final YtTemplateRegistryService reg;
  private final YtGuardService guard;

  public YoutubeTemplatesController(YtTemplateRegistryService reg, YtGuardService guard){
    this.reg = reg; this.guard = guard;
  }

  @GetMapping("/yt/templates") public ApiResponse<Object> list(){ return ApiResponse.of(reg.list()); }
  @GetMapping("/yt/templates/{id}") public ApiResponse<Object> get(@PathVariable String id){ return ApiResponse.of(reg.get(id)); }
  @PostMapping("/yt/templates") public ApiResponse<Object> create(@RequestBody Map<String,Object> b){ reg.create(b); return ApiResponse.of(Map.of("ok", true)); }
  @PostMapping("/yt/templates/{id}/release") public ApiResponse<Object> release(@PathVariable String id){ reg.release(id); return ApiResponse.of(Map.of("ok", true)); }
  @PostMapping("/yt/templates/{id}/rollback") public ApiResponse<Object> rollback(@PathVariable String id){ reg.rollback(id); return ApiResponse.of(Map.of("ok", true)); }

  @PostMapping("/yt/templates/{id}/preview")
  public ApiResponse<Object> preview(@PathVariable String id, @RequestBody Map<String,Object> body){
    @SuppressWarnings("unchecked")
    Map<String,Object> vars = (Map<String,Object>) body.getOrDefault("vars", new LinkedHashMap<>());
    @SuppressWarnings("unchecked")
    Map<String,Object> schedule = (Map<String,Object>) vars.getOrDefault("schedule", new LinkedHashMap<>());
    String rfc = null;
    if(Boolean.valueOf(String.valueOf(schedule.getOrDefault("enabled", Boolean.TRUE))) && schedule.get("localDateTime")!=null){
      String tz = String.valueOf(schedule.getOrDefault("channelTimeZone","Asia/Seoul"));
      rfc = com.project.global.util.DateTimeUtils.toRfc3339(String.valueOf(schedule.get("localDateTime")), tz);
    }
    Map<String,Object> rendered = new LinkedHashMap<>();
    Map<String,Object> statusMap = new LinkedHashMap<>();
    statusMap.put("privacyStatus", vars.getOrDefault("privacy", "private"));
    statusMap.put("publishAt", rfc);
    rendered.put("status", statusMap);
    rendered.put("upload", Map.of("notifySubscribers", vars.getOrDefault("notifySubscribers", true)));
    rendered.put("thumbnails", Map.of("path", vars.get("thumbPath")));
    rendered.put("captions", vars.getOrDefault("captionFiles", new ArrayList<>()));
    rendered.put("localizations", vars.getOrDefault("localizations", new LinkedHashMap<>()));
    rendered.put("playlists", vars.getOrDefault("playlists", new ArrayList<>()));

    // very-light schema check (required only)
    @SuppressWarnings("unchecked")
    Map<String,Object> templateInfo = (Map<String,Object>)reg.get(id);
    Object schemaObj = templateInfo.get("schema");
    if (schemaObj!=null){
      try{
        String schemaStr = String.valueOf(schemaObj);
        if (schemaStr.contains("\"required\"")){
          int idx = schemaStr.indexOf("\"required\"");
          int arrStart = schemaStr.indexOf("[", idx);
          int arrEnd = schemaStr.indexOf("]", arrStart);
          if (arrStart>0 && arrEnd>arrStart){
            String arr = schemaStr.substring(arrStart+1, arrEnd);
            String[] reqs = arr.replace("\"","").split(",");
            List<String> missing = new ArrayList<>();
            for(String r : reqs){
              String k = r.trim();
              if(k.isEmpty()) continue;
              if (!vars.containsKey(k)) missing.add(k);
            }
            if(!missing.isEmpty()){
              return ApiResponse.of(Map.of("ok", false, "error", "schema.required 누락: "+missing));
            }
          }
        }
      }catch(Exception ignore){}
    }

    Map<String,Object> report = guard.runGuards(rendered);
    return ApiResponse.of(Map.of("render", rendered, "guard", report));
  }
}