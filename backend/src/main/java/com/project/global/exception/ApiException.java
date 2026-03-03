package com.project.global.exception;
public class ApiException extends RuntimeException {
  private final ErrorCode code; private final Object details;
  public ApiException(ErrorCode code, String message) { this(code, message, null); }
  public ApiException(ErrorCode code, String message, Object details) { super(message); this.code = code; this.details = details; }
  public ErrorCode getCode() { return code; } public Object getDetails() { return details; }
}