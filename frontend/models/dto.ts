/* 📄 frontend/models/dto.ts (통합) */

// Integration 관련 타입
export type Integration = {
  id: number;
  driver: string;
  name: string;
  endpoint?: string | null;
  authType: "oauth2" | "apiKey" | "none";
  token?: string | null;
  refreshToken?: string | null;
  scopes?: string[] | null;
  active: boolean;
  lastStatus?: "OK" | "FAIL" | "DEGRADED" | "UNKNOWN" | null;
  lastCheckedAt?: string | null;
  expiresAt?: string | null;
  note?: string | null;
  tags?: string[] | null;
  metadata?: Record<string, any> | null;
};

export type HealthcheckResult = {
  status: "OK" | "FAIL" | "DEGRADED" | "UNKNOWN";
  latencyMs?: number;
  reason?: string | null;
  checkedAt: string;
};

export type TestCallResult = {
  status: "OK" | "FAIL";
  request: { method: string; url: string };
  response: { status: number; headers?: Record<string, string> };
  logs?: string[];
};

export type DriverSchema = {
  $id: string;
  name: string;
  icon?: string;
  auth: { type: "oauth2" | "apiKey" | "none"; flows?: string[]; scopesPreset?: string[]; authorizeUrl?: string; tokenUrl?: string; apiBase?: string };
  fields: Array<{ key: string; label: string; type: "text" | "password" | "url" | "select"; required?: boolean; default?: string; help?: string }>;
  healthcheck: { recipe: RecipeStep[] };
  test?: { recipe: RecipeStep[] };
};

export type RecipeStep = {
  name: string;
  request: { method: "GET" | "POST" | "PATCH" | "DELETE"; url: string; headers?: Record<string, string>; body?: any };
  expect: { status: number; headers?: string[] };
};

// Video 관련 타입
export type VideoItemDTO = {
  id: number;
  title?: string;
  folderId?: number;
  duration?: number;
  resolution?: string;
  path?: string;
  fileSize?: number;
  checksum?: string;
  sourceUrl?: string;
  downloadedAt?: string;
  sttConfidence?: number | null;
  rating?: number | null;
  tags?: string[];
  duplicateGroupId?: string | null;
  isCorrupted?: boolean;
  createdAt?: string;
  lastSeenAt?: string;
  /** 디프 모드일 때 표시 (+/-/±) */
  diffKind?: "added" | "removed" | "changed";
};

export type DownloadSnapshotDTO = {
  id: string;
  createdAt: string;
  totalCount: number;
  filters?: Record<string, any>;
  hash?: string;
};

export type SelectionDTO = {
  id: string;
  name: string;
  createdAt: string;
  itemIds: number[];
  rules?: any;
};

export type PreflightIssueDTO = {
  videoId: number;
  code: string;
  severity: "info" | "warning" | "error";
  message: string;
  fixAction?: any;
};

export type BatchSendRequestDTO = {
  idempotencyKey: string;
  videoIds: number[];
  options: {
    targetScriptTemplateId: string;
    sttPolicy: "use-existing" | "force-regenerate";
    tone?: string;
    batching?: { size: number; concurrency: number };
  };
};

export type BatchSendResponseDTO = {
  jobId: string;
  acceptedIds: number[];
  skipped: { id: number; reasonCode: string }[];
  duplicatesMerged?: { canonicalId: number; mergedIds: number[] }[];
};

export type CrawlJob = {
  id: number;
  status: string;
  url?: string;
  query?: string;
  source?: string;
  model?: string;
  folder?: string;
  itemId?: number;
  sttJobId?: number;
  logs?: any[];
  materials?: any[];
  options?: {
    rps?: number;
    concurrency?: number;
    collect?: {
      comments?: boolean;
      reviews?: boolean;
      maxDepth?: number;
      sample?: number;
    };
    stt?: {
      enabled?: boolean;
      engine?: string;
      lang?: string;
      outputFormat?: string;
    };
  };
  createdAt: string;
  updatedAt?: string;
  completedAt?: string;
  errorMessage?: string;
};

/* --------- UI-04 추가 DTO --------- */
export type PromptTemplateDTO = { 
  id: string; 
  version: string; 
  variables: { name: string; type?: string; default?: any }[]; 
  prompt: string; 
};

export type ScriptRunDTO = { 
  scriptRunId: number; 
  mode: "local" | "selenium"; 
  model?: string; 
  params?: any; 
  outputs?: { main?: string; chapters?: any; srt?: string; audio?: string } 
};

export type TtsRunDTO = { 
  id: number; 
  scriptRunId: number; 
  mode: "local" | "selenium"; 
  engine: string; 
  voiceId?: string; 
  ssml?: string; 
  params?: any; 
  postprocess?: any; 
  alignment?: any; 
  outputs?: { audio?: string; srt?: string } 
};

export type VoiceProfileDTO = { 
  id: string; 
  name: string; 
  lang?: string[]; 
  style?: string[]; 
  clone?: any 
};

export type CrawlSignalDTO = { 
  source: string; 
  fetchedAt: string; 
  stats?: { count: number; avgRating: number; medianRating?: number; likeRatio?: number }; 
  aspects?: { name: string; sentiment: number; support: number }[]; 
  quotes?: { positive: string[]; negative: string[] }; 
  faq?: string[]; 
  quality?: { botSuspectRate?: number; duplicates?: number } 
};

/* --- UI-05 템플릿 관련 DTO --- */
export type TemplateDTO = {
  id: number; 
  name: string; 
  tags?: string[]; 
  schemaVersion?: string;
  timeline?: any;
  variables?: Record<string, any>;
  assets?: { fonts?: string[]; subtitles?: string };
  effects?: any[];
  audio?: any;
  engineOverrides?: { ffmpeg?: any; resolve?: any };
  constraints?: { video?: { scale?: string; fps?: number } };
};

export type RenderJobDTO = { 
  id: number; 
  videoId?: number; 
  templateId: number; 
  engine: "auto" | "ffmpeg" | "resolve"; 
  mode: "preview" | "final"; 
  status: "QUEUED" | "RUNNING" | "DONE" | "ERROR"; 
  progress: number; 
  stage?: string; 
  profile?: string; 
  codec?: string; 
  bitrate?: string; 
  gpu?: boolean; 
  outputPath?: string | null; 
  logPath?: string; 
  qc?: { ssim?: number | null; psnr?: number | null }; 
  lufs?: number; 
  tp?: number 
};

export type ValidationReportDTO = { 
  templateId: number; 
  videoId?: number; 
  engineTargets?: string[]; 
  checks: { key: string; ok: boolean; message?: string; autoFix?: string }[]; 
  overall: "OK" | "WARN" | "FAIL" 
};

export type EffectTemplateDTO = { 
  id: string; 
  name: string; 
  category: string; 
  paramsSchema: any; 
  map: any 
};

export type EffectInstanceDTO = { 
  templateId: string; 
  clipIn: string; 
  clipOut?: string; 
  params: any 
};

export type AudioPackDTO = { 
  id: string; 
  name: string; 
  type: "bgm" | "sfx" | "mixed"; 
  license: string; 
  assets: any[] 
};

export type BgmTemplateDTO = { 
  id: string; 
  packId: string; 
  assetId: string; 
  targetLoudness: any; 
  fit: any; 
  beatSync: any; 
  sidechain: any 
};

export type SfxTemplateDTO = { 
  id: string; 
  trigger: any; 
  asset: any; 
  placement: any; 
  loudness: any 
};

export type AudioPlacementPlanDTO = { 
  bgm: any[]; 
  sfx: any[]; 
  automation: any 
};

/* -------- UI-06 Finals DTO -------- */
export type FinalDTO = {
  id: number;
  title: string;
  resolution: string;
  duration: number;
  fileSize: number;
  status: "READY" | "PROCESSING" | "ERROR";
  outputPath?: string;
  thumbnailPath?: string;
  createdAt: string;
  updatedAt: string;
};

export type PatchDTO = {
  id: number;
  finalId: number;
  type: "subtitle" | "audio" | "video";
  content: string;
  status: "PENDING" | "APPLIED" | "FAILED";
  createdAt: string;
  appliedAt?: string;
  error?: string;
};

export type SchedulerDTO = {
  id: string;
  status: "ACTIVE" | "PAUSED" | "STOPPED";
  pipelines?: {
    id: string;
    name: string;
    status: "RUNNING" | "PAUSED" | "STOPPED" | "ERROR";
    processed: number;
    total: number;
    throughput?: number;
    avgProcessTime?: number;
    lastError?: string;
  }[];
  stats?: {
    totalJobs: number;
    completed: number;
    failed: number;
    avgProcessTime: number;
  };
  recentActivity?: {
    action: string;
    target: string;
    timestamp: string;
  }[];
};

/* -------- UI-10 Schedules DTO -------- */
export type ScheduleDTO = {
  id: number;
  name: string;
  cronExpression: string;
  jobType: "CRAWL" | "SCRIPT_GENERATION" | "TTS" | "RENDER" | "UPLOAD";
  status: "ACTIVE" | "PAUSED" | "DISABLED";
  config: any;
  nextRun: string;
  lastExecutions?: {
    timestamp: string;
    status: "SUCCESS" | "ERROR" | "RUNNING";
    duration?: number;
    error?: string;
  }[];
  createdAt: string;
  updatedAt: string;
};

export type PipelineStatusDTO = {
  id: string;
  name: string;
  status: "RUNNING" | "PAUSED" | "STOPPED" | "ERROR";
  processed: number;
  total: number;
  throughput?: number;
  avgProcessTime?: number;
  lastError?: string;
  startedAt?: string;
  completedAt?: string;
};