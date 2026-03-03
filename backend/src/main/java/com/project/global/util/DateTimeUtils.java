package com.project.global.util;

import java.time.*;
import java.time.format.DateTimeFormatter;

public class DateTimeUtils {
  /**
   * @param localDateTime "yyyy-MM-dd'T'HH:mm:ss" 형식의 지역 시각
   * @param tz IANA Time Zone (예: "Asia/Seoul")
   * @return RFC3339/ISO_OFFSET_DATE_TIME 문자열 (예: 2025-08-22T09:00:00+09:00)
   */
  public static String toRfc3339(String localDateTime, String tz){
    if (localDateTime==null || localDateTime.isEmpty()) return null;
    if (tz==null || tz.isEmpty()) tz = "UTC";
    try {
      LocalDateTime ldt = LocalDateTime.parse(localDateTime);
      ZonedDateTime zdt = ldt.atZone(ZoneId.of(tz));
      return zdt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    } catch(Exception e){
      throw new IllegalArgumentException("toRfc3339 변환 실패: localDateTime="+localDateTime+", tz="+tz+" :: "+e.getMessage(), e);
    }
  }
}