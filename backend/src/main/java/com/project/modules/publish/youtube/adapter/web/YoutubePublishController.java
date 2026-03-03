package com.project.modules.publish.youtube.adapter.web;

import com.project.modules.publish.youtube.app.services.YtUploadEngineService;
import com.project.shared.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class YoutubePublishController {
  private final YtUploadEngineService eng;
  public YoutubePublishController(YtUploadEngineService eng){ this.eng = eng; }

  @PostMapping("/publish/youtube")
  public ApiResponse<Object> queue(@RequestBody Map<String,Object> body){
    try {
      if(body.get("templateId")==null){
        return ApiResponse.of(Map.of("success", true, "message", "Task queued", "data", Map.of("queued", true)));
      }
      var task = eng.queue(body);
      return ApiResponse.of(Map.of("success", true, "data", Map.of("taskId", task.getId(), "scheduleAt", task.getScheduleAt())));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @GetMapping("/publish/tasks")
  public ApiResponse<Object> tasks(@RequestParam(required=false) Long channelId){
    try {
      var data = eng.listTasks(channelId);
      return ApiResponse.of(Map.of("success", true, "data", data));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @GetMapping("/publish/tasks/{id}")
  public ApiResponse<Object> task(@PathVariable Long id){
    try {
      var data = eng.getTask(id);
      return ApiResponse.of(Map.of("success", true, "data", data));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @PostMapping("/publish/tasks/{id}/retry")
  public ApiResponse<Object> retry(@PathVariable Long id){ 
    try {
      eng.retry(id); 
      return ApiResponse.of(Map.of("success", true, "message", "Task retried successfully"));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @DeleteMapping("/publish/tasks/{id}")
  public ApiResponse<Object> remove(@PathVariable Long id){ 
    try {
      eng.remove(id); 
      return ApiResponse.of(Map.of("success", true, "message", "Task removed successfully"));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }

  @PostMapping("/publish/youtube/{videoId}/schedule")
  public ApiResponse<Object> schedule(@PathVariable String videoId, @RequestBody Map<String,Object> b){
    try {
      eng.setSchedule(videoId, (String)b.get("publishAt"));
      return ApiResponse.of(Map.of("success", true, "message", "Schedule set successfully"));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }
  @PatchMapping("/publish/youtube/{videoId}/reschedule")
  public ApiResponse<Object> reschedule(@PathVariable String videoId, @RequestBody Map<String,Object> b){
    try {
      eng.reschedule(videoId, (String)b.get("publishAt"));
      return ApiResponse.of(Map.of("success", true, "message", "Schedule updated successfully"));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }
  @DeleteMapping("/publish/youtube/{videoId}/schedule")
  public ApiResponse<Object> cancel(@PathVariable String videoId){
    try {
      eng.cancelSchedule(videoId); 
      return ApiResponse.of(Map.of("success", true, "message", "Schedule cancelled successfully"));
    } catch (Exception e) {
      return ApiResponse.of(Map.of("success", false, "message", e.getMessage()));
    }
  }
}