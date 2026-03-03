package com.project.modules.integrations.app.services;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.global.exception.ApiException; import com.project.global.exception.ErrorCode;
import com.project.modules.integrations.adapter.persistence.IntegrationJpaRepository; import com.project.modules.integrations.adapter.persistence.IntegrationMapper;
import com.project.modules.integrations.domain.DriverSchema; import org.springframework.core.io.ClassPathResource; import org.springframework.http.MediaType; import org.springframework.stereotype.Service; import org.springframework.web.reactive.function.client.WebClient;
import java.nio.charset.StandardCharsets; import java.time.Duration; import java.util.Map;

@Service
public class TestCallService {
  private final IntegrationJpaRepository repo; private final IntegrationMapper mapper; private final ObjectMapper om = new ObjectMapper(); private final WebClient webClient;
  public TestCallService(IntegrationJpaRepository repo, IntegrationMapper mapper, WebClient webClient) { this.repo = repo; this.mapper = mapper; this.webClient = webClient; }

  public Map<String,Object> run(Long id, String overrideToken) {
    var e = repo.findById(id).orElseThrow();
    var in = mapper.toDomain(e);
    var schema = loadSchema(in.driver);
    var base = in.endpoint != null && !in.endpoint.isBlank() ? in.endpoint : (String) schema.auth.getOrDefault("apiBase", "");
    var first = schema.test != null && schema.test.recipe != null && !schema.test.recipe.isEmpty() ? schema.test.recipe.get(0) : null;
    if (first == null) throw new ApiException(ErrorCode.BAD_REQUEST, "No test recipe defined");
    String url = first.request.url.startsWith("http") ? first.request.url : base + first.request.url;
    var spec = webClient.method(org.springframework.http.HttpMethod.valueOf(first.request.method))
      .uri(url)
      .headers(h -> {
        if (first.request.headers != null) first.request.headers.forEach(h::add);
        String tk = overrideToken != null && !overrideToken.isBlank() ? overrideToken : in.token;
        if (tk != null && !tk.isBlank()) h.add("Authorization", "Bearer " + tk);
      });

    var entityMono = (first.request.body != null)
      ? spec.contentType(MediaType.APPLICATION_JSON).bodyValue(first.request.body).exchangeToMono(r -> r.toEntity(String.class))
      : spec.exchangeToMono(r -> r.toEntity(String.class));
    var resp = entityMono.timeout(Duration.ofSeconds(5)).onErrorMap(t -> new ApiException(ErrorCode.TIMEOUT, "Test call timeout")).block();

    int status = resp.getStatusCode().value();
    if (status != first.expect.status) throw new ApiException(ErrorCode.BAD_REQUEST, "Unexpected status " + status);

    return Map.of(
      "status", "OK",
      "request", Map.of("method", first.request.method, "url", url),
      "response", Map.of("status", status, "headers", resp.getHeaders().toSingleValueMap()),
      "logs", java.util.List.of("Test call executed")
    );
  }

  private DriverSchema loadSchema(String driver) {
    try {
      var path = "drivers/driver."+driver+".json";
      var res = new ClassPathResource(path);
      var str = new String(res.getContentAsByteArray(), StandardCharsets.UTF_8);
      return om.readValue(str, DriverSchema.class);
    } catch (Exception e) {
      throw new ApiException(ErrorCode.NOT_FOUND, "Schema not found for driver: "+driver);
    }
  }
}