package com.project.modules.integrations.app.services;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.integrations.adapter.persistence.IntegrationEntity;
import com.project.modules.integrations.adapter.persistence.IntegrationJpaRepository;
import com.project.modules.integrations.adapter.persistence.IntegrationMapper;
import com.project.modules.integrations.domain.Integration;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant; import java.util.*;

@Service
public class IntegrationService {
  private final IntegrationJpaRepository repo; private final IntegrationMapper mapper; private final ObjectMapper om = new ObjectMapper();
  public IntegrationService(IntegrationJpaRepository repo, IntegrationMapper mapper) { this.repo = repo; this.mapper = mapper; }

  public List<Integration> list(Optional<String> q, Optional<String> driver, Optional<String> status, Optional<String> sort){
    var all = repo.findAll();
    return all.stream().filter(e ->
      q.map(s -> (e.getName()+" "+e.getDriver()+" "+Optional.ofNullable(e.getNote()).orElse("")).toLowerCase().contains(s.toLowerCase())).orElse(true)
      && driver.map(d -> d.equalsIgnoreCase(e.getDriver())).orElse(true)
      && status.map(s -> s.equalsIgnoreCase(Optional.ofNullable(e.getLastStatus()).orElse("UNKNOWN"))).orElse(true)
    ).sorted((a,b)->{
      if (sort.orElse("").contains("lastCheckedAt")) {
        return Optional.ofNullable(b.getLastCheckedAt()).orElse(Instant.MIN).compareTo(Optional.ofNullable(a.getLastCheckedAt()).orElse(Instant.MIN));
      }
      return a.getId().compareTo(b.getId());
    }).map(mapper::toDomain).toList();
  }

  @Transactional public Integration create(Integration in) { IntegrationEntity e = mapper.toEntity(in); return mapper.toDomain(repo.save(e)); }

  @Transactional
  public Integration update(Long id, Map<String,Object> patch) {
    var e = repo.findById(id).orElseThrow();
    if (patch.containsKey("name")) e.setName((String)patch.get("name"));
    if (patch.containsKey("driver")) e.setDriver((String)patch.get("driver"));
    if (patch.containsKey("endpoint")) e.setEndpoint((String)patch.get("endpoint"));
    if (patch.containsKey("authType")) e.setAuthType((String)patch.get("authType"));
    if (patch.containsKey("token")) e.setToken((String)patch.get("token"));
    if (patch.containsKey("refreshToken")) e.setRefreshToken((String)patch.get("refreshToken"));
    if (patch.containsKey("scopes")) e.setScopesCsv(csv(patch.get("scopes")));
    if (patch.containsKey("active")) e.setActive(Boolean.TRUE.equals(patch.get("active")));
    if (patch.containsKey("expiresAt")) { var v = patch.get("expiresAt"); if (v != null) e.setExpiresAt(Instant.parse(String.valueOf(v))); }
    if (patch.containsKey("note")) e.setNote((String)patch.get("note"));
    if (patch.containsKey("tags")) e.setTagsCsv(csv(patch.get("tags")));
    if (patch.containsKey("metadata")) e.setMetadataJson(toJson(patch.get("metadata")));
    return mapper.toDomain(repo.save(e));
  }

  @Transactional public void delete(Long id){ repo.deleteById(id); }

  public byte[] exportAll() {
    var list = repo.findAll().stream().map(mapper::toDomain).toList();
    var map = Map.of("version","1.0","exportedAt", Instant.now().toString(), "integrations", list);
    try { return om.writerWithDefaultPrettyPrinter().writeValueAsBytes(map); }
    catch (Exception e) { throw new RuntimeException(e); }
  }

  @Transactional
  public Map<String,Object> importAll(Map<String,Object> body) {
    boolean dryRun = Boolean.TRUE.equals(body.getOrDefault("dryRun", false));
    String merge = String.valueOf(body.getOrDefault("merge","byNameOrDriver"));
    var list = (List<Map<String,Object>>) body.getOrDefault("integrations", List.of());
    var preview = new HashMap<String, Object>();
    var added = new ArrayList<Map<String,Object>>();
    var updated = new ArrayList<Map<String,Object>>();
    var skipped = new ArrayList<Map<String,Object>>();
    int imp=0, upd=0, sk=0;

    for (var m: list) {
      var name = (String)m.get("name");
      var driver = (String)m.get("driver");
      var existing = switch (merge) {
        case "byName" -> repo.findFirstByName(name);
        case "byDriver" -> repo.findFirstByDriver(driver);
        default -> repo.findFirstByNameOrDriver(name, driver);
      };
      var in = mapper.toEntity(new ObjectMapper().convertValue(m, Integration.class));
      if (existing.isPresent()) {
        in.setId(existing.get().getId());
        if (dryRun) { upd++; updated.add(Map.of("id", existing.get().getId(), "name", name, "driver", driver)); }
        else { repo.save(in); upd++; }
      } else {
        if (dryRun) { imp++; added.add(Map.of("name", name, "driver", driver)); }
        else { repo.save(in); imp++; }
      }
    }
    if (dryRun) {
      preview.put("added", added); preview.put("updated", updated); preview.put("skipped", skipped);
      return Map.of("imported", 0, "updated", 0, "skipped", sk, "preview", preview);
    }
    return Map.of("imported", imp, "updated", upd, "skipped", sk);
  }

  private String csv(Object v){
    if (v == null) return null;
    if (v instanceof String s) return s;
    if (v instanceof java.util.List<?> l) return String.join(",", l.stream().map(Object::toString).toList());
    return null;
  }
  private String toJson(Object v){
    try { return v==null?null: new ObjectMapper().writeValueAsString(v); } catch(Exception e){ return null; }
  }
}