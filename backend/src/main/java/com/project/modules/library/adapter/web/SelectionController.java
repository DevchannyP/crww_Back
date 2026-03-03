package com.project.modules.library.adapter.web;

import com.project.modules.library.adapter.persistence.SelectionEntity;
import com.project.modules.library.adapter.persistence.SelectionJpaRepository;
import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/selections")
public class SelectionController {
  private final SelectionJpaRepository repo;
  public SelectionController(SelectionJpaRepository repo){ this.repo = repo; }

  @GetMapping
  public ApiResponse<List<Map<String,Object>>> list(){
    var list = repo.findAll().stream().sorted(Comparator.comparing(SelectionEntity::getCreatedAt).reversed()).map(s -> Map.of(
      "id", s.getId(), "name", s.getName(), "createdAt", s.getCreatedAt().toString(),
      "itemIds", Arrays.stream(Optional.ofNullable(s.getItemIdsCsv()).orElse("").split(",")).filter(x->!x.isBlank()).map(Integer::parseInt).toList(),
      "rules", s.getRulesJson()
    )).toList();
    return ApiResponse.of(list);
    }

  @PostMapping
  public ApiResponse<Map<String,Object>> save(@RequestBody Map<String,Object> body){
    var e = new SelectionEntity();
    String name = (String) body.getOrDefault("name","Selection");
    String id = name.toLowerCase().replaceAll("[^a-z0-9]+","-");
    e.setId(id); e.setName(name); e.setCreatedAt(Instant.now());
    @SuppressWarnings("unchecked") var ids = (java.util.List<Integer>) body.getOrDefault("itemIds", java.util.List.of());
    e.setItemIdsCsv(ids.stream().map(String::valueOf).reduce((a,b)->a+","+b).orElse(""));
    e.setRulesJson(String.valueOf(body.get("rules")));
    repo.save(e);
    return ApiResponse.of(Map.of("id", e.getId()));
  }
}