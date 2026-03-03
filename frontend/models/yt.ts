export type YouTubeUploadTemplateDTO = {
  id:string; version:string; labels?:string[]; released?:boolean; changelog?:string;
  schema?: any; document: { format:"yaml"|"json"; raw:string };
};
export type YouTubeUploadBindDTO = {
  templateId: string; vars: any; finalIds: number[]; channelId: number; accountId: number;
};
export type PublishTaskDTO = {
  id:number; finalId:number; accountId:number; channelId:number;
  templateId:string; scheduleAt?:string|null; status:string; stage:string;
  videoId?:string|null; sessionUri?:string|null; logPath?:string;
};
export type YouTubeAccountDTO = { id:number; name:string; type:"oauth"|"service"; status:"OK"|"EXPIRED"; createdAt:string };
export type YouTubeChannelDTO = { id:number; accountId:number; title:string; ytChannelId:string; timezone:string; presetJson?:string|null };
export type AuditLogDTO = { id:number; channelId:number; accountId:number; action:string; finalId?:number|null; videoId?:string|null; at:string };
export type QuotaDTO = { channelId?:number|null; quotaDaily:number; quotaUsed:number; captionsCostPerItem:number; concurrency:number; concurrencyLimit:number };