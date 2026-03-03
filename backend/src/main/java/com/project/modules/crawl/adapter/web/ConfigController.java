package com.project.modules.crawl.adapter.web;

import com.project.modules.crawl.adapter.persistence.*;
import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/crawl")
public class ConfigController {
  private final LimitJpaRepository limits;
  private final AdapterOptionJpaRepository adapters;
  private final DriverOptionJpaRepository drivers;
  private final CredentialJpaRepository creds;
  private final CookieJarJpaRepository cookies;
  private final ProxyJpaRepository proxies;

  public ConfigController(LimitJpaRepository limits, AdapterOptionJpaRepository adapters, DriverOptionJpaRepository drivers, CredentialJpaRepository creds, CookieJarJpaRepository cookies, ProxyJpaRepository proxies) {
    this.limits = limits; this.adapters = adapters; this.drivers = drivers; this.creds = creds; this.cookies = cookies; this.proxies = proxies;
  }

  @GetMapping("/limits") public ApiResponse<List<LimitEntity>> listLimits(){ return ApiResponse.of(limits.findAll()); }
  @PostMapping("/limits") public ApiResponse<LimitEntity> saveLimit(@RequestBody LimitEntity e){ return ApiResponse.of(limits.save(e)); }

  @GetMapping("/adapters") public ApiResponse<List<AdapterOptionEntity>> listAdapters(){ return ApiResponse.of(adapters.findAll()); }
  @PostMapping("/adapters") public ApiResponse<AdapterOptionEntity> saveAdapter(@RequestBody AdapterOptionEntity e){ return ApiResponse.of(adapters.save(e)); }

  @GetMapping("/driver-options") public ApiResponse<List<DriverOptionEntity>> listDrivers(){ return ApiResponse.of(drivers.findAll()); }
  @PostMapping("/driver-options") public ApiResponse<DriverOptionEntity> saveDriver(@RequestBody DriverOptionEntity e){ return ApiResponse.of(drivers.save(e)); }

  @GetMapping("/credentials") public ApiResponse<List<CredentialEntity>> listCreds(){ return ApiResponse.of(creds.findAll()); }
  @PostMapping("/credentials") public ApiResponse<CredentialEntity> saveCred(@RequestBody CredentialEntity e){ e.setCreatedAt(Instant.now()); return ApiResponse.of(creds.save(e)); }

  @GetMapping("/cookies") public ApiResponse<List<CookieJarEntity>> listCookies(){ return ApiResponse.of(cookies.findAll()); }
  @PostMapping("/cookies") public ApiResponse<CookieJarEntity> saveCookie(@RequestBody CookieJarEntity e){ e.setCreatedAt(Instant.now()); return ApiResponse.of(cookies.save(e)); }

  @GetMapping("/proxies") public ApiResponse<List<ProxyEntity>> listProxies(){ return ApiResponse.of(proxies.findAll()); }
  @PostMapping("/proxies") public ApiResponse<ProxyEntity> saveProxy(@RequestBody ProxyEntity e){ e.setCreatedAt(Instant.now()); return ApiResponse.of(proxies.save(e)); }
}