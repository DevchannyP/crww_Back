package com.project.modules.integrations.adapter.persistence;
import com.fasterxml.jackson.core.type.TypeReference; import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.integrations.domain.Integration; import org.springframework.stereotype.Component;
import java.util.*;

@Component
public class IntegrationMapper {
  private final ObjectMapper om = new ObjectMapper();
  public Integration toDomain(IntegrationEntity e) {
    Integration d = new Integration();
    d.id = e.getId(); d.driver = e.getDriver(); d.name = e.getName(); d.endpoint = e.getEndpoint(); d.authType = e.getAuthType();
    d.token = e.getToken(); d.refreshToken = e.getRefreshToken(); d.scopes = csvToList(e.getScopesCsv()); d.active = e.isActive();
    d.lastStatus = e.getLastStatus(); d.lastCheckedAt = e.getLastCheckedAt(); d.expiresAt = e.getExpiresAt(); d.note = e.getNote();
    d.tags = csvToList(e.getTagsCsv()); d.metadata = jsonToMap(e.getMetadataJson()); return d;
  }
  public IntegrationEntity toEntity(Integration d) {
    IntegrationEntity e = new IntegrationEntity();
    e.setId(d.id); e.setDriver(d.driver); e.setName(d.name); e.setEndpoint(d.endpoint); e.setAuthType(d.authType);
    e.setToken(d.token); e.setRefreshToken(d.refreshToken); e.setScopesCsv(listToCsv(d.scopes)); e.setActive(d.active);
    e.setLastStatus(d.lastStatus); e.setLastCheckedAt(d.lastCheckedAt); e.setExpiresAt(d.expiresAt); e.setNote(d.note);
    e.setTagsCsv(listToCsv(d.tags)); e.setMetadataJson(mapToJson(d.metadata)); return e;
  }
  private List<String> csvToList(String csv){ return csv==null||csv.isBlank()? new ArrayList<>(): Arrays.stream(csv.split(",")).map(String::trim).toList(); }
  private String listToCsv(List<String> l){ return (l==null||l.isEmpty())? null: String.join(",", l); }
  private Map<String,Object> jsonToMap(String json){ try { return json==null? new HashMap<>(): om.readValue(json, new TypeReference<Map<String,Object>>(){}); } catch(Exception e){ return new HashMap<>(); } }
  private String mapToJson(Map<String,Object> m){ try { return (m==null||m.isEmpty())? null: om.writeValueAsString(m); } catch(Exception e){ return null; } }
}