package com.project.modules.publish.youtube.adapter.web;

import com.project.modules.publish.youtube.adapter.persistence.*;
import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class YoutubeAccountsChannelsController {
  private final YtAccountJpaRepository accRepo;
  private final YtChannelJpaRepository chRepo;

  public YoutubeAccountsChannelsController(YtAccountJpaRepository a, YtChannelJpaRepository c){ this.accRepo=a; this.chRepo=c; seed(); }

  private void seed(){
    if(accRepo.count()==0){
      var a = new YtAccountEntity(); a.setName("Main Account"); a.setType("oauth"); a.setStatus("OK"); accRepo.save(a);
      var c = new YtChannelEntity(); c.setAccountId(a.getId()); c.setTitle("Main Channel"); c.setYtChannelId("UCxxxx"); c.setTimezone("Asia/Seoul"); chRepo.save(c);
    }
  }

  @GetMapping("/publish/youtube/accounts") public ApiResponse<Object> accounts(){ return ApiResponse.of(accRepo.findAll()); }
  @PostMapping("/publish/youtube/accounts") public ApiResponse<Object> addAcc(@RequestBody Map<String,Object> b){
    var a = new YtAccountEntity(); a.setName((String)b.getOrDefault("name","Account")); a.setType((String)b.getOrDefault("type","oauth")); a.setStatus("OK"); accRepo.save(a);
    return ApiResponse.of(Map.of("ok", true, "id", a.getId()));
  }

  @GetMapping("/publish/youtube/channels") public ApiResponse<Object> channels(){ return ApiResponse.of(chRepo.findAll()); }
  @PostMapping("/publish/youtube/channels") public ApiResponse<Object> addCh(@RequestBody Map<String,Object> b){
    var c = new YtChannelEntity();
    c.setAccountId(((Number)b.get("accountId")).longValue()); c.setTitle((String)b.getOrDefault("title","Channel"));
    c.setYtChannelId((String)b.getOrDefault("ytChannelId","UCxxxx")); c.setTimezone((String)b.getOrDefault("timezone","Asia/Seoul"));
    chRepo.save(c); return ApiResponse.of(Map.of("ok", true, "id", c.getId()));
  }

  @PatchMapping("/publish/youtube/channels/{id}/preset")
  public ApiResponse<Object> updatePreset(@PathVariable Long id, @RequestBody Map<String,Object> b){
    var c = chRepo.findById(id).orElseThrow();
    c.setPresetJson((String)b.getOrDefault("presetJson",""));
    chRepo.save(c);
    return ApiResponse.of(Map.of("ok", true));
  }
}