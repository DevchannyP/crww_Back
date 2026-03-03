package com.project.modules.publish.youtube.adapter.web;

import com.project.modules.publish.youtube.adapter.persistence.*;
import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
public class YoutubeAuditQuotaController {
  private final YtAuditJpaRepository audits;
  private final YtTaskJpaRepository tasks;

  public YoutubeAuditQuotaController(YtAuditJpaRepository audits, YtTaskJpaRepository tasks){
    this.audits = audits; this.tasks = tasks;
  }

  @GetMapping("/publish/audit")
  public ApiResponse<Object> audit(@RequestParam(required=false) Long channelId){
    var list = (channelId==null? audits.findAll(): audits.findByChannelIdOrderByIdDesc(channelId));
    return ApiResponse.of(list);
  }

  @GetMapping("/publish/quota")
  public ApiResponse<Object> quota(@RequestParam(required=false) Long channelId){
    int daily = 10000;
    int used = Math.min(tasks.findAll().size()*50, daily); // 데모: 작업당 50pt 추정
    int concurrency = Math.min(tasks.findAll().size(), 4);
    Map<String,Object> res = Map.of(
      "channelId", channelId,
      "quotaDaily", daily,
      "quotaUsed", used,
      "captionsCostPerItem", 400,
      "concurrency", concurrency,
      "concurrencyLimit", 4
    );
    return ApiResponse.of(res);
  }
}