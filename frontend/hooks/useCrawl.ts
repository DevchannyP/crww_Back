"use client";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { CrawlAPI, SttAPI } from "@/lib/endpoints";
import type { CrawlJob } from "@/models/dto";

const keys = {
  jobs: ["crawl","jobs"] as const,
  job: (id?: number) => ["crawl","jobs",id] as const,
  models: ["crawl","models"] as const,
  sttEngines: ["stt","engines"] as const
};

export function useCrawlModels(){ return useQuery({ queryKey: keys.models, queryFn: CrawlAPI.models }); }
export function useSttEngines(){ return useQuery({ queryKey: keys.sttEngines, queryFn: SttAPI.engines }); }
export function useCrawlJobs(){ return useQuery({ queryKey: keys.jobs, queryFn: CrawlAPI.listJobs, staleTime: 5_000 }); }
export function useCrawlJobDetail(id?: number, opt?: { enabled?: boolean }) {
  return useQuery({ queryKey: keys.job(id), queryFn: ()=>CrawlAPI.getJob(id!), enabled: opt?.enabled && !!id, staleTime: 3_000 });
}

export function useCreateCrawlJob(){
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (payload: Partial<CrawlJob>) => CrawlAPI.createJob(payload),
    onSuccess: () => qc.invalidateQueries({ queryKey: keys.jobs })
  });
}
export function useCreatePresetDaily(){
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (p: { hour: number; minute: number; includeStt: boolean }) => CrawlAPI.presetDaily(p),
    onSuccess: () => qc.invalidateQueries({ queryKey: keys.jobs })
  });
}