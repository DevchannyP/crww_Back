/* 📄 frontend/lib/endpoints.ts (toQ 직렬화 개선) */
import { api } from "@/lib/api/client";
import type { VideoItemDTO, DownloadSnapshotDTO, SelectionDTO, BatchSendRequestDTO, BatchSendResponseDTO, CrawlJob, Integration, HealthcheckResult, TestCallResult } from "@/models/dto";

function toQ(obj:any){
  if(!obj) return "";
  const q = new URLSearchParams();
  for (const k of Object.keys(obj)) {
    const v = obj[k];
    if (v==null) continue;
    if (Array.isArray(v)) q.set(k, v.join(","));
    else if (typeof v === "object") q.set(k, JSON.stringify(v));
    else q.set(k, String(v));
  }
  const s=q.toString();
  return s?`?${s}`:"";
}

export const LibraryAPI = {
  listVideos: (params:any) => api<{ items: VideoItemDTO[], total: number }>(`/videos${toQ(params)}`, { method:"GET" }),
  getVideo: (id:number) => api<VideoItemDTO>(`/videos/${id}`, { method:"GET" }),
  updateVideo: (id:number, body: Partial<VideoItemDTO>) => api(`/videos/${id}`, { method:"PATCH", body: JSON.stringify(body) }),
  deleteVideo: (id:number) => api(`/videos/${id}`, { method:"DELETE" }),
  analyze: (id:number) => api(`/videos/${id}/analyze`, { method:"POST" }),
  listFolders: () => api<{id:number, name:string}[]>("/folders", { method:"GET" }),
  listTags: () => api<string[]>("/tags", { method:"GET" }),
  // snapshots & diff
  listSnapshots: () => api<DownloadSnapshotDTO[]>("/downloads/snapshots", { method:"GET" }),
  createSnapshot: () => api<DownloadSnapshotDTO>("/downloads/snapshots", { method:"POST", body: JSON.stringify({}) }),
  // selections
  listSelections: () => api<SelectionDTO[]>("/selections", { method:"GET" }),
  saveSelection: (body:{ name:string, itemIds:number[], rules?:any }) => api("/selections", { method:"POST", body: JSON.stringify(body) }),
  // dedup
  dedup: (strategy:"hash"|"meta"|"stt") => api("/videos/dedup", { method:"POST", body: JSON.stringify({ strategy }) }),
  // smart select preview
  smartPreview: (rules:any) => api<{ ids:number[] }>("/videos/smart-preview", { method:"POST", body: JSON.stringify({ rules }) }),
  // preflight & batch
  plan: (body:any) => api<{ issues:any[] }>("/scripts/plan", { method:"POST", body: JSON.stringify(body) }),
  batchSend: (req:BatchSendRequestDTO) => api<BatchSendResponseDTO>("/scripts/batch", { method:"POST", headers: { "Idempotency-Key": req.idempotencyKey }, body: JSON.stringify(req) }),
  clusters: () => api<{ id:string, items:number[] }[]>("/videos/clusters", { method:"GET" })
};

export const CrawlAPI = {
  listJobs: () => api<{ data: CrawlJob[] }>("/crawl/jobs", { method: "GET" }),
  createJob: (body: any) => api<CrawlJob>("/crawl/jobs", { method: "POST", body: JSON.stringify(body) }),
  getJob: (id: number) => api<CrawlJob>(`/crawl/jobs/${id}`, { method: "GET" }),
  getModels: () => api<{ data: any[] }>("/crawl/models", { method: "GET" }),
  models: () => api<{ data: any[] }>("/crawl/models", { method: "GET" }),
  presetDaily: (body: any) => api("/crawl/preset-daily", { method: "POST", body: JSON.stringify(body) })
};

export const SttAPI = {
  getEngines: () => api<{ data: string[] }>("/stt/engines", { method: "GET" }),
  engines: () => api<{ data: string[] }>("/stt/engines", { method: "GET" })
};

/* ---------- ScriptsAPI (UI-04) ---------- */
export const ScriptsAPI = {
  listTemplates: () => api<any[]>("/prompts", { method:"GET" }),
  saveTemplate: (tpl:any) => api("/prompts", { method:"POST", body: JSON.stringify(tpl) }),

  runLocal: (body:any) => api<any>("/scripts/run/local", { method:"POST", body: JSON.stringify(body) }),
  runSelenium: (body:any) => api<any>("/scripts/run/selenium", { method:"POST", body: JSON.stringify(body) }),
  getOutputs: (id:number) => api<any>(`/scripts/${id}/outputs`, { method:"GET" }),
  annotate: (body:{scriptRunId:number}) => api<any>("/scripts/annotate", { method:"POST", body: JSON.stringify(body) }),
  abGenerate: (body:any) => api<any>("/scripts/ab-generate", { method:"POST", body: JSON.stringify(body) }),

  listVoices: () => api<any[]>("/tts/voices", { method:"GET" }),
  cloneVoice: (body:any) => api("/tts/voices/clone", { method:"POST", body: JSON.stringify(body) }),
  runTtsLocal: (body:any) => api<any>("/tts/run/local", { method:"POST", body: JSON.stringify(body) }),
  runTtsSelenium: (body:any) => api<any>("/tts/run/selenium", { method:"POST", body: JSON.stringify(body) }),
  postprocess: (body:any) => api("/tts/postprocess", { method:"POST", body: JSON.stringify(body) }),
  align: (body:any) => api("/tts/align", { method:"POST", body: JSON.stringify(body) }),

  ingestSignals: (body:any) => api("/signals/ingest", { method:"POST", body: JSON.stringify(body) }),
  getSignals: (source:string) => api<any>(`/signals/${encodeURIComponent(source)}`, { method:"GET" }),
  computeSignals: (body:any) => api("/signals/compute", { method:"POST", body: JSON.stringify(body) }),
  validateSignals: (body:any) => api("/signals/validate", { method:"POST", body: JSON.stringify(body) }),
  bindSignals: (body:any) => api("/prompts/bind-signals", { method:"POST", body: JSON.stringify(body) }),

  listEvidence: (runId:string) => api<{ runId:string; files:string[] }>(`/selenium/evidence/${encodeURIComponent(runId)}`, { method:"GET" })
};

/* -------- TemplatesAPI (UI-05 신규) -------- */
export const TemplatesAPI = {
  listTemplates: () => api<any[]>("/templates", { method:"GET" }),
  validate: (id:number, body:any) => api<any>(`/templates/${id}/validate`, { method:"POST", body: JSON.stringify(body) }),
  bind: (id:number, body:any) => api(`/templates/${id}/bind`, { method:"POST", body: JSON.stringify(body) }),
  materialize: (id:number, body:any) => api(`/templates/${id}/materialize`, { method:"POST", body: JSON.stringify(body) }),
  preview: (body:any) => api<any>("/renders/preview", { method:"POST", body: JSON.stringify(body) }),
  final: (body:any) => api<any>("/renders/final", { method:"POST", body: JSON.stringify(body) }),
  cancel: (id:number) => api(`/renders/${id}/cancel`, { method:"POST" }),
  getRender: (id:number) => api<any>(`/renders/${id}`, { method:"GET" }),
  getLog: (id:number) => api<any>(`/renders/${id}/log`, { method:"GET" }),
  getOutput: (id:number) => api<any>(`/renders/${id}/output`, { method:"GET" }),
  fontsStatus: () => api<any>("/fonts/status", { method:"GET" }),
  resolveLocalRun: (body:any) => api("/resolve/local/run", { method:"POST", body: JSON.stringify(body) }),
};

/* -------- Effects / Analysis / Audio -------- */
export const EffectsAPI = {
  list: () => api<any[]>("/effects/templates", { method:"GET" }),
  create: (body:any) => api("/effects/templates", { method:"POST", body: JSON.stringify(body) }),
  instantiate: (body:any) => api("/effects/instances", { method:"POST", body: JSON.stringify(body) }),
};

export const AnalysisAPI = {
  sceneDetect: () => api<any>("/analysis/scene-detect", { method:"GET" }),
  beatDetect: (body:any) => api<any>("/analysis/beat-detect", { method:"POST", body: JSON.stringify(body) }),
};

export const AudioAPI = {
  packs: () => api<any[]>("/audio/packs", { method:"GET" }),
  pack: (id:string) => api<any>(`/audio/packs/${id}`, { method:"GET" }),
  bgms: () => api<any[]>("/audio/bgms", { method:"GET" }),
  saveBgm: (body:any) => api("/audio/bgms", { method:"POST", body: JSON.stringify(body) }),
  sfx: () => api<any[]>("/audio/sfx", { method:"GET" }),
  saveSfx: (body:any) => api("/audio/sfx", { method:"POST", body: JSON.stringify(body) }),
  analysisBeat: (body:any) => api("/audio/analysis/beat", { method:"POST", body: JSON.stringify(body) }),
  analysisVad: (body:any) => api("/audio/analysis/vad", { method:"POST", body: JSON.stringify(body) }),
  placementApply: (body:any) => api<any>("/audio/placement/apply", { method:"POST", body: JSON.stringify(body) }),
  loudnessNormalize: (body:any) => api("/audio/loudness/normalize", { method:"POST", body: JSON.stringify(body) }),
  preview: (body:any) => api("/audio/preview", { method:"POST", body: JSON.stringify(body) }),
  logs: () => api("/audio/mix/logs", { method:"GET" }),
};

/* -------- FinalsAPI (UI-06 신규) -------- */
export const FinalsAPI = {
  list: () => api<any[]>("/finals", { method:"GET" }),
  get: (id:number) => api<any>(`/finals/${id}`, { method:"GET" }),
  update: (id:number, body:any) => api(`/finals/${id}`, { method:"PATCH", body: JSON.stringify(body) }),
  delete: (id:number) => api(`/finals/${id}`, { method:"DELETE" }),
  download: (id:number) => api(`/finals/${id}/download`, { method:"GET" }),
  
  // Patch operations
  createPatch: (body:any) => api("/patches", { method:"POST", body: JSON.stringify(body) }),
  applyPatch: (body:any) => api("/patches/apply", { method:"POST", body: JSON.stringify(body) }),
  listPatches: (finalId?:number) => api<any[]>(`/patches${finalId ? `?finalId=${finalId}` : ""}`, { method:"GET" }),
  
  // Scheduler operations
  getScheduler: () => api<any>("/finals/scheduler", { method:"GET" }),
  updateScheduler: (body:any) => api("/finals/scheduler", { method:"PATCH", body: JSON.stringify(body) }),
  pausePipeline: (id:string) => api(`/finals/scheduler/pipelines/${id}/pause`, { method:"POST" }),
  resumePipeline: (id:string) => api(`/finals/scheduler/pipelines/${id}/resume`, { method:"POST" }),
  stopPipeline: (id:string) => api(`/finals/scheduler/pipelines/${id}/stop`, { method:"POST" }),
};

/* -------- SchedulesAPI (UI-10 신규) -------- */
export const SchedulesAPI = {
  list: () => api<any[]>("/schedules", { method:"GET" }),
  create: (body:any) => api<any>("/schedules", { method:"POST", body: JSON.stringify(body) }),
  get: (id:number) => api<any>(`/schedules/${id}`, { method:"GET" }),
  update: (id:number, body:any) => api(`/schedules/${id}`, { method:"PATCH", body: JSON.stringify(body) }),
  delete: (id:number) => api(`/schedules/${id}`, { method:"DELETE" }),
  
  // Execution operations  
  trigger: (id:number) => api(`/schedules/${id}/trigger`, { method:"POST" }),
  pause: (id:number) => api(`/schedules/${id}/pause`, { method:"POST" }),
  resume: (id:number) => api(`/schedules/${id}/resume`, { method:"POST" }),
  
  // Pipeline monitoring
  getPipelines: () => api<any[]>("/schedules/pipelines", { method:"GET" }),
  getPipelineStatus: (id:string) => api<any>(`/schedules/pipelines/${id}`, { method:"GET" }),
  getPipelineLogs: (id:string) => api<any>(`/schedules/pipelines/${id}/logs`, { method:"GET" }),
};

/* -------- IntegrationsAPI -------- */
export const IntegrationsAPI = {
  list: (params?: { q?: string; driver?: string; status?: string; sort?: string }) => {
    const usp = new URLSearchParams(params as any);
    return api<Integration[]>(`/integrations${usp.toString() ? `?${usp}` : ""}`, { method: "GET" });
  },
  create: (payload: Partial<Integration>) => api<Integration>("/integrations", { method: "POST", body: JSON.stringify(payload) }),
  update: (id: number, patch: Partial<Integration>) => api<Integration>(`/integrations/${id}`, { method: "PATCH", body: JSON.stringify(patch) }),
  remove: (id: number) => api<void>(`/integrations/${id}`, { method: "DELETE" }),
  healthcheck: (id: number, xToken?: string) =>
    api<HealthcheckResult>(`/integrations/${id}/healthcheck`, { method: "POST", headers: xToken ? { "X-Token": xToken } : undefined }),
  test: (id: number, xToken?: string) =>
    api<TestCallResult>(`/integrations/${id}/test`, { method: "POST", headers: xToken ? { "X-Token": xToken } : undefined }),
  exportAll: () => api<Blob>("/integrations/export", { method: "GET", parseAs: "blob" }),
  import: (payload: any) => api<{ imported: number; updated: number; skipped: number; preview?: any }>(`/integrations/import`, { method: "POST", body: JSON.stringify(payload) })
};