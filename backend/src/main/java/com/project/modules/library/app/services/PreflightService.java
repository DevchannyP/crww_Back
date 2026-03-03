package com.project.modules.library.app.services;

import com.project.modules.library.adapter.persistence.VideoItemJpaRepository;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class PreflightService {
  private final VideoItemJpaRepository videos;
  public PreflightService(VideoItemJpaRepository videos){ this.videos = videos; }

  public Map<String,Object> plan(List<Long> ids, Map<String,Object> options){
    List<Map<String,Object>> issues = new ArrayList<>();
    for(Long id: ids){
      var v = videos.findById(id).orElse(null);
      if(v==null){
        issues.add(Map.of("videoId", id, "code","NOT_FOUND", "severity","error", "message","동영상을 찾을 수 없습니다."));
        continue;
      }
      if(Boolean.TRUE.equals(v.getIsCorrupted())){
        issues.add(Map.of("videoId", id, "code","FILE_CORRUPTED", "severity","error", "message","파일 손상."));
      }
      if(v.getSttConfidence()==null){
        issues.add(Map.of("videoId", id, "code","STT_MISSING", "severity","warning", "message","STT가 없습니다.", "fixAction", Map.of("type","ENQUEUE_STT","engine","whisper")));
      }
      if(v.getDuplicateGroupId()!=null){
        issues.add(Map.of("videoId", id, "code","DUPLICATE_CLUSTERED", "severity","info", "message","중복/유사 그룹 소속."));
      }
    }
    return Map.of("issues", issues);
  }
}