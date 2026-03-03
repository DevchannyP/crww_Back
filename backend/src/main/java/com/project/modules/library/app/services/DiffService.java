package com.project.modules.library.app.services;

import com.project.modules.library.adapter.persistence.SnapshotItemEntity;
import com.project.modules.library.adapter.persistence.SnapshotItemJpaRepository;
import com.project.modules.library.adapter.persistence.VideoItemEntity;
import com.project.modules.library.adapter.persistence.VideoItemJpaRepository;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class DiffService {
  private final SnapshotItemJpaRepository snapItems;
  private final VideoItemJpaRepository videos;
  public DiffService(SnapshotItemJpaRepository snapItems, VideoItemJpaRepository videos){
    this.snapItems = snapItems; this.videos = videos;
  }

  public enum Kind { added, removed, changed }

  public List<Map<String,Object>> diff(String snapshotId, String diff, java.util.function.Predicate<VideoItemEntity> filter){
    var snapList = snapItems.findBySnapshotIdOrderByVideoIdAsc(snapshotId);
    Map<Long, SnapshotItemEntity> snapMap = snapList.stream().collect(Collectors.toMap(SnapshotItemEntity::getVideoId, Function.identity(), (a,b)->a, LinkedHashMap::new));
    var curList = videos.findAll().stream().filter(filter).collect(Collectors.toList());
    Map<Long, VideoItemEntity> curMap = curList.stream().collect(Collectors.toMap(VideoItemEntity::getId, Function.identity(), (a,b)->a, LinkedHashMap::new));

    List<Map<String,Object>> out = new ArrayList<>();

    switch (diff) {
      case "added" -> {
        for (var v : curList) {
          if (!snapMap.containsKey(v.getId())) out.add(toDto(v, "added"));
        }
      }
      case "removed" -> {
        for (var s : snapList) {
          if (!curMap.containsKey(s.getVideoId())) out.add(toDtoFromSnapshot(s, "removed"));
        }
      }
      case "changed" -> {
        for (var v : curList) {
          var s = snapMap.get(v.getId());
          if (s==null) continue;
          boolean changed = notEq(s.getChecksum(), v.getChecksum())
            || notEq(s.getFileSize(), v.getFileSize())
            || notEq(s.getDuration(), v.getDuration())
            || notEq(s.getTagsCsv(), v.getTagsCsv());
          if (changed) out.add(toDto(v, "changed"));
        }
      }
      default -> {}
    }
    return out;
  }

  private static boolean notEq(Object a, Object b){
    return (a==null && b!=null) || (a!=null && !a.equals(b));
  }

  private Map<String,Object> toDto(VideoItemEntity v, String diffKind){
    String csv = Optional.ofNullable(v.getTagsCsv()).orElse("");
    Map<String,Object> m = new LinkedHashMap<>();
    m.put("id", v.getId()); m.put("title", v.getTitle()); m.put("folderId", v.getFolderId());
    m.put("duration", v.getDuration()); m.put("resolution", v.getResolution()); m.put("path", v.getPath());
    m.put("fileSize", v.getFileSize()); m.put("checksum", v.getChecksum()); m.put("sourceUrl", v.getSourceUrl());
    m.put("downloadedAt", v.getDownloadedAt()!=null? v.getDownloadedAt().toString(): null);
    m.put("sttConfidence", v.getSttConfidence()); m.put("rating", v.getRating()); m.put("duplicateGroupId", v.getDuplicateGroupId());
    m.put("isCorrupted", v.getIsCorrupted()); m.put("createdAt", v.getCreatedAt()!=null? v.getCreatedAt().toString(): null);
    m.put("lastSeenAt", v.getLastSeenAt()!=null? v.getLastSeenAt().toString(): null);
    m.put("tags", csv.isBlank()? java.util.List.of() : java.util.Arrays.asList(csv.split(",")));
    m.put("diffKind", diffKind);
    return m;
  }

  private Map<String,Object> toDtoFromSnapshot(SnapshotItemEntity s, String diffKind){
    Map<String,Object> m = new LinkedHashMap<>();
    m.put("id", s.getVideoId()); m.put("title", s.getTitle());
    m.put("duration", s.getDuration()); m.put("fileSize", s.getFileSize()); m.put("checksum", s.getChecksum());
    m.put("tags", Optional.ofNullable(s.getTagsCsv()).orElse("").isBlank()? java.util.List.of() : java.util.Arrays.asList(s.getTagsCsv().split(",")));
    m.put("diffKind", diffKind);
    return m;
  }
}