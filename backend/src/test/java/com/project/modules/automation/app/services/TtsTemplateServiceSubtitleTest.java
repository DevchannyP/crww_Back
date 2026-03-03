package com.project.modules.automation.app.services;

import com.project.config.TemplateConfig;
import com.project.modules.automation.adapter.persistence.TtsTemplateEntity;
import com.project.modules.automation.adapter.persistence.TtsTemplateJpaRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

public class TtsTemplateServiceSubtitleTest {

  private Path tempDir;

  @AfterEach
  void cleanup() throws Exception {
    if (tempDir != null && Files.exists(tempDir)) {
      Files.walk(tempDir)
          .map(Path::toFile)
          .sorted((a,b) -> -a.compareTo(b))
          .forEach(File::delete);
    }
  }

  @Test
  void generatesSrtUsingExistingWavDuration() throws Exception {
    // Arrange
    TtsTemplateJpaRepository repo = Mockito.mock(TtsTemplateJpaRepository.class);
    TtsTemplateEntity tpl = new TtsTemplateEntity();
    tpl.setName("default-ko");
    tpl.setYamlConfig("voice: ko\n");
    when(repo.findByName(anyString())).thenReturn(java.util.Optional.of(tpl));

    TemplateConfig cfg = new TemplateConfig();
    tempDir = Files.createTempDirectory("tts-subtitle-test");
    cfg.getPaths().setTtsOut(tempDir.toString());

    TtsTemplateService svc = new TtsTemplateService(repo, new com.fasterxml.jackson.databind.ObjectMapper(), cfg);

    String text = "첫 문장입니다. 두 번째 문장입니다! 세 번째 문장?";
    String jobId = "job1";
    String wavName = String.format("%s_%s.wav", "default-ko", Integer.toHexString((text + "default-ko").hashCode()));
    Path outDir = tempDir.resolve(jobId);
    Files.createDirectories(outDir);
    Path wavPath = outDir.resolve(wavName);

    // Create 3s silent WAV
    createSilentWav(wavPath, 16000, 1, 3.0);

    // Act
    TtsTemplateService.TtsSynthesisResult res = svc.synthesizeText(text, "default-ko", jobId);

    // Assert
    Assertions.assertEquals("completed", res.status);
    Assertions.assertNotNull(res.srtPath);
    Assertions.assertTrue(Files.exists(Path.of(res.srtPath)));
    String srt = Files.readString(Path.of(res.srtPath));
    Assertions.assertTrue(srt.contains("-->"));
  }

  private void createSilentWav(Path path, int sampleRate, int channels, double seconds) throws Exception {
    int bytesPerSample = 2; // 16-bit
    int totalSamples = (int) (sampleRate * seconds);
    byte[] pcm = new byte[totalSamples * channels * bytesPerSample];
    AudioFormat fmt = new AudioFormat(sampleRate, 16, channels, true, false);
    try (AudioInputStream ais = new AudioInputStream(new ByteArrayInputStream(pcm), fmt, totalSamples)) {
      AudioSystem.write(ais, AudioFileFormat.Type.WAVE, path.toFile());
    }
  }
}

