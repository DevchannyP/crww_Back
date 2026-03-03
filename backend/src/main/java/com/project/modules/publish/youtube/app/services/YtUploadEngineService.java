package com.project.modules.publish.youtube.app.services;

import com.project.modules.publish.youtube.adapter.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@Transactional(readOnly = true)
public class YtUploadEngineService {
  private final YtTaskJpaRepository tasks;
  private final YtChannelJpaRepository channels;
  private final YtAuditJpaRepository audits;

  public YtUploadEngineService(YtTaskJpaRepository tasks, YtChannelJpaRepository channels, YtAuditJpaRepository audits){
    this.tasks = tasks; this.channels = channels; this.audits = audits;
  }

  @SuppressWarnings({"rawtypes"})
  @Transactional
  public YtPublishTaskEntity queue(Map<String,Object> bind){
    Long channelId = ((Number)bind.get("channelId")).longValue();
    Long accountId = ((Number)bind.get("accountId")).longValue();
    String templateId = (String) bind.get("templateId");
    java.util.List<Number> finalIds = (java.util.List<Number>) bind.getOrDefault("finalIds", java.util.List.of());
    Map vars = (Map) bind.get("vars");

    Map schedule = (Map) ((Map)vars.getOrDefault("schedule", Map.of()));
    String tz = (String) schedule.getOrDefault("channelTimeZone", "Asia/Seoul");
    String local = (String) schedule.get("localDateTime");
    Boolean enabled = Boolean.valueOf(String.valueOf(schedule.getOrDefault("enabled", Boolean.TRUE)));
    String rfc = (enabled && local!=null? com.project.global.util.DateTimeUtils.toRfc3339(local, tz): null);

    var t = new YtPublishTaskEntity();
    t.setFinalId(finalIds.isEmpty()? -1L : finalIds.get(0).longValue());
    t.setAccountId(accountId); t.setChannelId(channelId);
    t.setTemplateId(templateId); t.setStatus("QUEUED"); t.setStage("VIDEO");
    t.setSessionUri(null); t.setScheduleAt(rfc); t.setVideoId(null);
    t.setLogPath("logs/publish/"+System.currentTimeMillis()+".log");
    tasks.save(t);

    var a = new YtAuditEntity();
    a.setAction("QUEUE"); a.setAccountId(accountId); a.setChannelId(channelId);
    a.setFinalId(t.getFinalId()); a.setVideoId(null);
    audits.save(a);

    return t;
  }

  public java.util.List<Map<String,Object>> listTasks(Long channelId){
    return (channelId==null? tasks.findAll(): tasks.findByChannelIdOrderByIdDesc(channelId)).stream().map(this::dto).toList();
  }
  public Map<String,Object> getTask(Long id){ return dto(tasks.findById(id).orElseThrow()); }
  @Transactional
  public void retry(Long id){
    var t = tasks.findById(id).orElseThrow();
    t.setStatus("QUEUED"); t.setStage("VIDEO"); t.setSessionUri(null); tasks.save(t);
    var a = new YtAuditEntity(); a.setAction("RETRY"); a.setChannelId(t.getChannelId()); a.setAccountId(t.getAccountId()); a.setFinalId(t.getFinalId()); audits.save(a);
  }
  @Transactional
  public void remove(Long id){
    var t = tasks.findById(id).orElseThrow();
    tasks.deleteById(id);
    var a = new YtAuditEntity(); a.setAction("REMOVE"); a.setChannelId(t.getChannelId()); a.setAccountId(t.getAccountId()); a.setFinalId(t.getFinalId()); audits.save(a);
  }

  @Transactional
  public void setSchedule(String videoId, String rfc3339){ var a = new YtAuditEntity(); a.setAction("SCHEDULE"); a.setVideoId(videoId); audits.save(a); }
  
  @Transactional
  public void reschedule(String videoId, String rfc3339){ var a = new YtAuditEntity(); a.setAction("RESCHEDULE"); a.setVideoId(videoId); audits.save(a); }
  
  @Transactional
  public void cancelSchedule(String videoId){ var a = new YtAuditEntity(); a.setAction("CANCEL_SCHEDULE"); a.setVideoId(videoId); audits.save(a); }

  private Map<String,Object> dto(YtPublishTaskEntity e){
    Map<String,Object> result = new LinkedHashMap<>();
    result.put("id", e.getId());
    result.put("finalId", e.getFinalId());
    result.put("accountId", e.getAccountId());
    result.put("channelId", e.getChannelId());
    result.put("templateId", e.getTemplateId());
    result.put("scheduleAt", e.getScheduleAt());
    result.put("status", e.getStatus());
    result.put("stage", e.getStage());
    result.put("videoId", e.getVideoId());
    result.put("sessionUri", e.getSessionUri());
    result.put("logPath", e.getLogPath());
    return result;
  }
}