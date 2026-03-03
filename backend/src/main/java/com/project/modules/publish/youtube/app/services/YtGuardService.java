package com.project.modules.publish.youtube.app.services;

import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class YtGuardService {
  @SuppressWarnings({"rawtypes","unchecked"})
  public Map<String,Object> runGuards(Map<String,Object> rendered){
    Map<String,Object> report = new LinkedHashMap<>();
    Map status = (Map) rendered.getOrDefault("status", Map.of());
    Map upload = (Map) rendered.getOrDefault("upload", Map.of());
    Map thumbs = (Map) rendered.getOrDefault("thumbnails", Map.of());
    List<Map> captions = (List<Map>) rendered.getOrDefault("captions", List.of());

    String privacy = String.valueOf(status.getOrDefault("privacyStatus","private"));
    String publishAt = (String) status.get("publishAt");
    boolean okPrivacy = (publishAt==null || publishAt.isEmpty()) || "private".equals(privacy);
    report.put("privacy_publishAt", Map.of("ok", okPrivacy, "message", okPrivacy? "OK":"publishAt 설정 시 privacy=private 이어야 함"));

    String thumbPath = (String) thumbs.get("path");
    boolean thumbOk = thumbPath==null || thumbPath.endsWith(".png") || thumbPath.endsWith(".jpg") || thumbPath.endsWith(".jpeg");
    report.put("thumbnail", Map.of("ok", thumbOk, "message", thumbOk? "OK":"png/jpg만 허용, ≤2MB"));

    int capPoints = (captions!=null? captions.size():0) * 400;
    report.put("captions_quota", Map.of("ok", true, "cost", capPoints, "note","captions.insert 400pt/회"));

    boolean notify = Boolean.parseBoolean(String.valueOf(upload.getOrDefault("notifySubscribers", "true")));
    report.put("notifySubscribers", Map.of("ok", true, "value", notify));

    return report;
  }
}