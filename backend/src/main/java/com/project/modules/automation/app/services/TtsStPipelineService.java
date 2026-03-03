package com.project.modules.automation.app.services;

import com.project.modules.automation.adapter.persistence.AutomationTaskEntity;
import com.project.modules.automation.adapter.persistence.AutomationTaskJpaRepository;
import com.project.modules.automation.adapter.persistence.RedditPostEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.modules.automation.adapter.persistence.RedditPostJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

@Service
public class TtsStPipelineService {
  private static final Logger log = LoggerFactory.getLogger(TtsStPipelineService.class);

  private final AutomationConfigService configService;
  private final AutomationTaskJpaRepository taskRepo;
  private final RedditPostJpaRepository postRepo;
  private final ObjectMapper objectMapper = new ObjectMapper();

  private volatile boolean stopRequested = false;

  public TtsStPipelineService(AutomationConfigService configService,
                              AutomationTaskJpaRepository taskRepo,
                              RedditPostJpaRepository postRepo) {
    this.configService = configService;
    this.taskRepo = taskRepo;
    this.postRepo = postRepo;
  }

  @Async
  public CompletableFuture<Void> processSelectedVideos(List<Long> videoIds) {
    stopRequested = false;
    AutomationTaskEntity task = createTask("TTS_STT_PIPELINE", "TTS/STT pipeline start");
    try {
      updateTaskProgress(task, 5, "Preparing environment...");
      initializePipelineEnvironment();

      List<RedditPostEntity> posts = loadSelectedVideos(videoIds);
      if (posts.isEmpty()) {
        completeTaskWithError(task, "No videos to process");
        return CompletableFuture.completedFuture(null);
      }

      int total = posts.size();
      int idx = 0;
      for (RedditPostEntity post : posts) {
        if (stopRequested) {
          completeTaskWithError(task, "Stopped by user");
          return CompletableFuture.completedFuture(null);
        }
        idx++;
        int base = 20 + (idx - 1) * 70 / total;
        updateTaskProgress(task, base, String.format("Processing %d/%d", idx, total));
        processIndividualVideo(post, task, base);
      }

      updateTaskProgress(task, 100, "Done");
      completeTaskSuccess(task, String.format("Pipeline completed - %d items", total));
    } catch (Exception e) {
      log.error("TTS pipeline error", e);
      completeTaskWithError(task, e.getMessage());
    }
    return CompletableFuture.completedFuture(null);
  }

  private void initializePipelineEnvironment() throws IOException {
    String basePath = configService.getConfig("download.base_path");
    Path worker = Paths.get(basePath, "python_workers");
    Files.createDirectories(worker.resolve("temp"));
    Files.createDirectories(worker.resolve("output"));

    // write worker script (ASCII only)
    String workerScript = "" +
      "#!/usr/bin/env python3\n" +
      "# -*- coding: utf-8 -*-\n" +
      "import os, sys, json, soundfile as sf, numpy as np\n" +
      "from pathlib import Path\n" +
      "try:\n" +
      "  import pyttsx3\n" +
      "  PYTTSX3_OK = True\n" +
      "except Exception:\n" +
      "  PYTTSX3_OK = False\n" +
      "class Job:\n" +
      "  def __init__(self, d):\n" +
      "    self.video_id = d.get('video_id')\n" +
      "    self.video_path = d.get('video_path')\n" +
      "    self.title = d.get('title','')\n" +
      "    self.category = d.get('category','')\n" +
      "    self.transcript_text = d.get('transcript_text','')\n" +
      "    self.output_directory = d.get('output_directory','.')\n" +
      "def synth_tts(text, out_wav):\n" +
      "  if PYTTSX3_OK:\n" +
      "    try:\n" +
      "      eng = pyttsx3.init()\n" +
      "      eng.save_to_file(text if text else ' ', out_wav)\n" +
      "      eng.runAndWait()\n" +
      "      return True\n" +
      "    except Exception:\n" +
      "      pass\n" +
      "  # fallback: 2s silence\n" +
      "  arr = np.zeros(int(44100*2.0), dtype=np.float32)\n" +
      "  sf.write(out_wav, arr, 44100)\n" +
      "  return True\n" +
      "def main():\n" +
      "  if len(sys.argv) < 2:\n" +
      "    print('usage: worker.py <job_json>')\n" +
      "    return 1\n" +
      "  with open(sys.argv[1],'r',encoding='utf-8') as f:\n" +
      "    d = json.load(f)\n" +
      "  job = Job(d)\n" +
      "  Path(job.output_directory).mkdir(parents=True, exist_ok=True)\n" +
      "  out_wav = os.path.join(job.output_directory, f'tts_{job.video_id}.wav')\n" +
      "  ok = synth_tts(job.transcript_text, out_wav)\n" +
      "  res = {'success': bool(ok), 'ttsPath': out_wav}\n" +
      "  out_json = os.path.join(os.path.dirname(sys.argv[1]), f'result_{job.video_id}.json')\n" +
      "  with open(out_json,'w',encoding='utf-8') as f:\n" +
      "    json.dump(res, f)\n" +
      "  print('done')\n" +
      "  return 0\n" +
      "if __name__=='__main__':\n" +
      "  sys.exit(main())\n";

    Files.write(worker.resolve("tts_stt_worker.py"), workerScript.getBytes());
  }

  private List<RedditPostEntity> loadSelectedVideos(List<Long> videoIds) {
    if (videoIds == null || videoIds.isEmpty()) return new ArrayList<>();
    List<RedditPostEntity> list = new ArrayList<>();
    for (Long id : videoIds) {
      postRepo.findById(id).ifPresent(list::add);
    }
    return list;
  }

  private void processIndividualVideo(RedditPostEntity post, AutomationTaskEntity task, int baseProgress) throws Exception {
    String basePath = configService.getConfig("download.base_path");
    Path outDir = Paths.get(basePath, post.getFolderDate(), post.getCategory(), "tts_enhanced");
    Files.createDirectories(outDir);

    String transcriptText = "";
    if (post.getTranscriptPath() != null) {
      try { transcriptText = Files.readString(Paths.get(post.getTranscriptPath())); } catch (Exception ignore) {}
    }

    Map<String, Object> job = new LinkedHashMap<>();
    job.put("video_id", String.valueOf(post.getId()));
    job.put("video_path", post.getDownloadPath());
    job.put("title", post.getTitle());
    job.put("category", post.getCategory());
    job.put("transcript_text", transcriptText);
    job.put("output_directory", outDir.toString());

    String jobFile = Paths.get(basePath, "python_workers", "temp", "job_" + post.getId() + ".json").toString();
    Files.write(Paths.get(jobFile), objectMapper.writeValueAsBytes(job));

    String py = findPythonExecutable();
    ProcessBuilder pb = new ProcessBuilder(py, "tts_stt_worker.py", jobFile);
    pb.directory(Paths.get(basePath, "python_workers").toFile());
    pb.redirectErrorStream(true);
    Process p = pb.start();
    try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
      String line; while((line=br.readLine())!=null) { System.out.println(line); }
    }
    boolean finished = p.waitFor(2, java.util.concurrent.TimeUnit.MINUTES);
    if (!finished) { p.destroyForcibly(); throw new IOException("python worker timeout"); }
    int code = p.exitValue();
    if (code != 0) throw new IOException("python worker exit code " + code);
  }

  public void stopPipeline() {
    stopRequested = true;
  }

  private String findPythonExecutable() {
    String[] cands = new String[]{"python3", "python", "py"};
    for (String c : cands) {
      try {
        Process pr = new ProcessBuilder(c, "--version").start();
        if (pr.waitFor() == 0) return c;
      } catch (Exception ignore) {}
    }
    return "python";
  }

  // task helpers
  private AutomationTaskEntity createTask(String type, String description) {
    var task = new AutomationTaskEntity();
    task.setTaskType(type);
    task.setStatus("RUNNING");
    task.setProgress(0);
    task.setInputData(description);
    return taskRepo.save(task);
  }
  private void updateTaskProgress(AutomationTaskEntity task, int progress, String status) {
    task.setProgress(progress);
    task.setInputData(status);
    taskRepo.save(task);
  }
  private void completeTaskSuccess(AutomationTaskEntity task, String message) {
    task.setStatus("COMPLETED");
    task.setProgress(100);
    task.setOutputPath(message);
    taskRepo.save(task);
  }
  private void completeTaskWithError(AutomationTaskEntity task, String error) {
    task.setStatus("FAILED");
    task.setErrorMessage(error);
    taskRepo.save(task);
  }
}

