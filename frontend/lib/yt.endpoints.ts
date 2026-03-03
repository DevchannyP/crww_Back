import { api } from "@/lib/api/client";
import type {
  YouTubeUploadTemplateDTO, YouTubeUploadBindDTO, PublishTaskDTO,
  YouTubeAccountDTO, YouTubeChannelDTO, QuotaDTO, AuditLogDTO
} from "@/models/yt";

export const PublishAPI = {
  youtubeQueue: (body:{ finalId:number; move?:boolean }) => api(`/publish/youtube`, { method:"POST", body: JSON.stringify(body) }),
  queue: (bind: YouTubeUploadBindDTO) => api(`/publish/youtube`, { method:"POST", body: JSON.stringify(bind) }),
  batch: (body:any) => api(`/publish/youtube/batch`, { method:"POST", body: JSON.stringify(body) }),
  tasks: {
    list: (p:{ channelId?: number }) => api<PublishTaskDTO[]>(`/publish/tasks?channelId=${p.channelId ?? ""}`, { method:"GET" }),
    get: (id:number) => api<PublishTaskDTO>(`/publish/tasks/${id}`, { method:"GET" }),
    retry: (id:number) => api(`/publish/tasks/${id}/retry`, { method:"POST" }),
    remove: (id:number) => api(`/publish/tasks/${id}`, { method:"DELETE" }),
  },
  accounts: {
    list: () => api<YouTubeAccountDTO[]>(`/publish/youtube/accounts`, { method:"GET" }),
    create: (b:any) => api(`/publish/youtube/accounts`, { method:"POST", body: JSON.stringify(b) }),
  },
  channels: {
    list: () => api<YouTubeChannelDTO[]>(`/publish/youtube/channels`, { method:"GET" }),
    create: (b:any) => api(`/publish/youtube/channels`, { method:"POST", body: JSON.stringify(b) }),
    updatePreset: (id:number, b:{ presetJson:string }) => api(`/publish/youtube/channels/${id}/preset`, { method:"PATCH", body: JSON.stringify(b) }),
  },
  schedule: {
    set: (videoId:string, body:any) => api(`/publish/youtube/${videoId}/schedule`, { method:"POST", body: JSON.stringify(body) }),
    update: (videoId:string, body:any) => api(`/publish/youtube/${videoId}/reschedule`, { method:"PATCH", body: JSON.stringify(body) }),
    cancel: (videoId:string) => api(`/publish/youtube/${videoId}/schedule`, { method:"DELETE" }),
  },
  audit: {
    list: (p:{ channelId?: number }) => api<AuditLogDTO[]>(`/publish/audit?channelId=${p.channelId ?? ""}`, { method:"GET" }),
  },
  quota: {
    get: (p:{ channelId?: number }) => api<QuotaDTO>(`/publish/quota?channelId=${p.channelId ?? ""}`, { method:"GET" }),
  }
};

export const YTTemplatesAPI = {
  list: () => api<YouTubeUploadTemplateDTO[]>(`/yt/templates`, { method:"GET" }),
  get: (id:string) => api<YouTubeUploadTemplateDTO>(`/yt/templates/${id}`, { method:"GET" }),
  create: (body:any) => api(`/yt/templates`, { method:"POST", body: JSON.stringify(body) }),
  release: (id:string) => api(`/yt/templates/${id}/release`, { method:"POST" }),
  rollback: (id:string) => api(`/yt/templates/${id}/rollback`, { method:"POST" }),
  preview: (id:string, body:any) => api(`/yt/templates/${id}/preview`, { method:"POST", body: JSON.stringify(body) }),
};