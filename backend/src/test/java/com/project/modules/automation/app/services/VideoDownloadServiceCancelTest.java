package com.project.modules.automation.app.services;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

public class VideoDownloadServiceCancelTest {
  @Test
  void stopDownloadsTerminatesProcess() throws Exception {
    // Arrange
    AutomationConfigService cfg = org.mockito.Mockito.mock(AutomationConfigService.class);
    VideoDownloadService svc = new VideoDownloadService(cfg);

    Process longProcess;
    String os = System.getProperty("os.name", "").toLowerCase();
    if (os.contains("win")) {
      longProcess = new ProcessBuilder("cmd", "/c", "ping -n 10 127.0.0.1 > nul").start();
    } else {
      longProcess = new ProcessBuilder("sh", "-c", "sleep 10").start();
    }

    Field f = VideoDownloadService.class.getDeclaredField("currentProcess");
    f.setAccessible(true);
    f.set(svc, longProcess);

    // Act
    svc.stopDownloads();

    // Assert (process should be terminated shortly)
    Thread.sleep(300);
    Assertions.assertFalse(longProcess.isAlive(), "Process should be terminated by stopDownloads()");
  }
}

