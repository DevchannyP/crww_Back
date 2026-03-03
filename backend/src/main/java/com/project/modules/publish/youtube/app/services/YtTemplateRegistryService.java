package com.project.modules.publish.youtube.app.services;

import com.project.modules.publish.youtube.adapter.persistence.YtTemplateEntity;
import com.project.modules.publish.youtube.adapter.persistence.YtTemplateJpaRepository;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class YtTemplateRegistryService {
  private final YtTemplateJpaRepository repo;

  public YtTemplateRegistryService(YtTemplateJpaRepository repo){ this.repo = repo; seed(); }

  private void seed(){
    if(repo.count()==0){
      var t = new YtTemplateEntity();
      t.setId("yt-upload-default-v3"); t.setVersion("3.0.0"); t.setReleased(true);
      t.setDocumentFormat("yaml");
      t.setDocumentRaw("id: yt-upload-default-v3\nversion: 3.0.0\nstatus:\n  privacyStatus: \"{{ privacy }}\"\n  publishAt: \"{{ to_rfc3339 schedule.localDateTime schedule.channelTimeZone }}\"\nupload:\n  notifySubscribers: \"{{ notifySubscribers }}\"\nthumbnails:\n  path: \"{{ thumbPath }}\"\nplaylists:\n  - \"PLxxxxxxxx_main\"\n");
      t.setSchemaJson("{\"type\":\"object\",\"required\":[\"titleMain\",\"topic\",\"privacy\"]}");
      repo.save(t);
    }
  }

  public List<Map<String,Object>> list(){
    return repo.findAll().stream().map(this::dto).toList();
  }
  public Map<String,Object> get(String id){ return dto(repo.findById(id).orElseThrow()); }
  @SuppressWarnings({"rawtypes"})
  public void create(Map<String,Object> body){
    var t = new YtTemplateEntity();
    t.setId((String)body.get("id")); t.setVersion((String)body.getOrDefault("version","1.0.0"));
    Map doc = (Map) body.get("document");
    if (doc==null) throw new IllegalArgumentException("document 누락");
    t.setDocumentFormat(String.valueOf(doc.getOrDefault("format","yaml")));
    t.setDocumentRaw(String.valueOf(doc.getOrDefault("raw","")));
    t.setSchemaJson(String.valueOf(body.getOrDefault("schema", "{}")));
    t.setReleased(false);
    repo.save(t);
  }
  public void release(String id){ var t = repo.findById(id).orElseThrow(); t.setReleased(true); repo.save(t); }
  public void rollback(String id){ var t = repo.findById(id).orElseThrow(); t.setVersion(t.getVersion()+"-rollback"); repo.save(t); }

  private Map<String,Object> dto(YtTemplateEntity e){
    Map<String,Object> doc = Map.of("format", e.getDocumentFormat(), "raw", e.getDocumentRaw());
    Map<String,Object> res = new LinkedHashMap<>();
    res.put("id", e.getId()); res.put("version", e.getVersion()); res.put("released", e.getReleased());
    res.put("document", doc);
    if (e.getSchemaJson()!=null) res.put("schema", e.getSchemaJson());
    return res;
  }
}