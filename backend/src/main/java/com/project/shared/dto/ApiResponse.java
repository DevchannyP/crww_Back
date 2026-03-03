package com.project.shared.dto;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ApiResponse<T> {
  
  private static final Logger log = LoggerFactory.getLogger(ApiResponse.class);
  
  public T data;
  
  public ApiResponse(T data) { 
    this.data = data; 
    log.debug("ApiResponse 생성됨 - data: {}, dataType: {}", 
              data, data != null ? data.getClass().getSimpleName() : "null");
  }
  
  public static <T> ApiResponse<T> of(T data) { 
    log.debug("ApiResponse.of() 호출됨 - data: {}, dataType: {}", 
              data, data != null ? data.getClass().getSimpleName() : "null");
    ApiResponse<T> response = new ApiResponse<>(data);
    log.debug("ApiResponse.of() 완료됨 - response: {}", response);
    return response;
  }
  
  @Override
  public String toString() {
    return "ApiResponse{data=" + data + ", dataType=" + (data != null ? data.getClass().getSimpleName() : "null") + "}";
  }
}