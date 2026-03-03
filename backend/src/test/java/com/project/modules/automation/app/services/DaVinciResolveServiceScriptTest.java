package com.project.modules.automation.app.services;

import com.project.modules.automation.adapter.persistence.VideoJobEventJpaRepository;
import com.project.modules.automation.adapter.persistence.VideoTemplateJpaRepository;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.nio.file.Files;
import java.nio.file.Path;

public class DaVinciResolveServiceScriptTest {

  @Test
  void generateScriptContainsTrackAndExport() throws Exception {
    var eventRepo = Mockito.mock(VideoJobEventJpaRepository.class);
    var templateRepo = Mockito.mock(VideoTemplateJpaRepository.class);
    DaVinciResolveService svc = new DaVinciResolveService(eventRepo, templateRepo);

    String dsl = svc.createDefaultTemplateDsl("Title", "Cat");
    DaVinciResolveService.ResolveProjectData pd = new DaVinciResolveService.ResolveProjectData();
    pd.setTitle("Title");
    pd.setCategory("Cat");
    pd.setVideoPath("C:/videos/sample.mp4");
    pd.setSubtitlePath("C:/videos/sample.srt");

    Path script = svc.generateResolveScript(dsl, pd, 12345L);
    String content = Files.readString(script);

    Assertions.assertTrue(content.contains("timeline.SetTrackCount('video', 2)"));
    Assertions.assertTrue(content.contains("ExportProject"));
  }
}

