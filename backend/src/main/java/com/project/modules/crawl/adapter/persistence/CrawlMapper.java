package com.project.modules.crawl.adapter.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.crawl.domain.JobStatus;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class CrawlMapper {
  private final ObjectMapper om = new ObjectMapper();

  public Map<String,Object> toMap(CrawlJobEntity j){
    var m = new java.util.LinkedHashMap<String,Object>();
    m.put("id", j.getId()); m.put("source", j.getSource()); m.put("model", j.getModel());
    m.put("url", j.getUrl()); m.put("query", j.getQuery()); m.put("folder", j.getFolder());
    m.put("status", j.getStatus().name()); m.put("createdAt", j.getCreatedAt()); m.put("updatedAt", j.getUpdatedAt());
    m.put("itemId", j.getItemId()); m.put("sttJobId", j.getSttJobId());
    m.put("options", fromJson(j.getOptionsJson()));
    return m;
  }

  public Map<String,Object> logsOf(CrawlJobEntity e){ return fromJson(e.getLogsJson()); }
  public void setLogs(CrawlJobEntity e, Map<String,Object> logs){ e.setLogsJson(toJson(logs)); }
  public Map<String,Object> materialsOf(CrawlJobEntity e){ return fromJson(e.getMaterialsJson()); }
  public void setMaterials(CrawlJobEntity e, Map<String,Object> mats){ e.setMaterialsJson(toJson(mats)); }

  public String toJson(Map<String,Object> m){
    try { return (m==null||m.isEmpty())? null: om.writeValueAsString(m); }
    catch(Exception ex){ return null; }
  }
  public Map<String,Object> fromJson(String j){
    try { return j==null? Map.of() : om.readValue(j, new TypeReference<Map<String,Object>>(){}); }
    catch(Exception ex){ return Map.of(); }
  }

  @SuppressWarnings("unchecked")
  public boolean sttEnabled(CrawlJobEntity e){
    try {
      var n = om.readTree(e.getOptionsJson());
      return n!=null && n.path("stt").path("enabled").asBoolean(false);
    } catch(Exception ex){ return false; }
  }

  public static Map<String,Object> mkEngagement(int view, int like, int reply){
    return Map.of("view", view, "like", like, "reply", reply);
  }
}