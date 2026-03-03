package com.project.modules.integrations.app.services;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.global.exception.ApiException; import com.project.global.exception.ErrorCode;
import com.project.modules.integrations.adapter.persistence.IntegrationJpaRepository; import com.project.modules.integrations.adapter.persistence.IntegrationMapper;
import com.project.modules.integrations.domain.DriverSchema; import com.project.modules.integrations.domain.HealthcheckResult; import com.project.modules.integrations.domain.Integration;
import org.springframework.core.io.ClassPathResource; import org.springframework.http.MediaType; import org.springframework.stereotype.Service; import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import java.nio.charset.StandardCharsets; import java.time.Instant; import java.time.Duration;

@Service
public class HealthcheckService {
  private final IntegrationJpaRepository repo; private final IntegrationMapper mapper; private final ObjectMapper om = new ObjectMapper(); private final WebClient webClient;
  public HealthcheckService(IntegrationJpaRepository repo, IntegrationMapper mapper, WebClient webClient) { this.repo = repo; this.mapper = mapper; this.webClient = webClient; }

  public HealthcheckResult run(Long id, String overrideToken) {
    var e = repo.findById(id).orElseThrow();
    var in = mapper.toDomain(e);
    var schema = loadSchema(in.driver);
    var base = in.endpoint != null && !in.endpoint.isBlank() ? in.endpoint : (String) schema.auth.getOrDefault("apiBase", "");
    var start = System.currentTimeMillis();
    String status="UNKNOWN", reason=null;
    try {
      execRecipe(in, schema.healthcheck, base, overrideToken).block(Duration.ofSeconds(6)); // 상위 타임아웃 버퍼
      status = "OK";
    } catch (Exception ex) {
      status = "FAIL"; reason = ex.getMessage();
    }
    e.setLastStatus(status); e.setLastCheckedAt(Instant.now()); repo.save(e);
    return new HealthcheckResult(status, System.currentTimeMillis()-start, reason, Instant.now().toString());
  }

  private Mono<Void> execRecipe(Integration in, DriverSchema.Block block, String base, String overrideToken) {
    if (block == null || block.recipe == null) return Mono.empty();
    Mono<Void> chain = Mono.empty();
    for (DriverSchema.RecipeStep step: block.recipe) {
      chain = chain.then(Mono.defer(() -> {
        String url = step.request.url.startsWith("http") ? step.request.url : base + step.request.url;
        WebClient.RequestBodySpec spec = webClient.method(org.springframework.http.HttpMethod.valueOf(step.request.method))
          .uri(url)
          .headers(h -> {
            if (step.request.headers != null) step.request.headers.forEach(h::add);
            String tk = overrideToken != null && !overrideToken.isBlank() ? overrideToken : in.token;
            if (tk != null && !tk.isBlank()) h.add("Authorization", "Bearer " + tk);
          });
        Mono<Void> call = (step.request.body != null)
          ? spec.contentType(MediaType.APPLICATION_JSON).bodyValue(step.request.body).exchangeToMono(resp -> {
              if (resp.statusCode().value() != step.expect.status) throw new ApiException(ErrorCode.BAD_REQUEST, "Unexpected status " + resp.statusCode().value());
              return Mono.empty();
            })
          : spec.exchangeToMono(resp -> {
              if (resp.statusCode().value() != step.expect.status) throw new ApiException(ErrorCode.BAD_REQUEST, "Unexpected status " + resp.statusCode().value());
              return Mono.empty();
            });
        return call.timeout(Duration.ofSeconds(5)).onErrorMap(t -> new ApiException(ErrorCode.TIMEOUT, "Healthcheck timeout"));
      }));
    }
    return chain;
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