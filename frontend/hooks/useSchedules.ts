"use client";
import { useMutation, useQuery } from "@tanstack/react-query";
import { SchedulesAPI } from "@/lib/endpoints";
import type { ScheduleDTO, PipelineStatusDTO } from "@/models/dto";

// Mock data for development
const mockSchedules: ScheduleDTO[] = [
  {
    id: 1,
    name: "Daily YouTube Crawling",
    cronExpression: "0 9 * * *",
    jobType: "CRAWL",
    status: "ACTIVE",
    config: {
      source: "youtube",
      query: "trending videos",
      maxItems: 20,
      options: {
        stt: true,
        quality: "1080p"
      }
    },
    nextRun: "2025-01-16T09:00:00Z",
    lastExecutions: [
      {
        timestamp: "2025-01-15T09:00:00Z",
        status: "SUCCESS",
        duration: 1800
      },
      {
        timestamp: "2025-01-14T09:00:00Z", 
        status: "SUCCESS",
        duration: 1650
      }
    ],
    createdAt: "2025-01-10T10:00:00Z",
    updatedAt: "2025-01-15T09:30:00Z"
  },
  {
    id: 2,
    name: "Script Generation Batch",
    cronExpression: "0 */4 * * *",
    jobType: "SCRIPT_GENERATION",
    status: "ACTIVE",
    config: {
      templateId: "default-template",
      batchSize: 10,
      tone: "casual"
    },
    nextRun: "2025-01-16T16:00:00Z",
    lastExecutions: [
      {
        timestamp: "2025-01-15T12:00:00Z",
        status: "ERROR",
        error: "Template not found"
      }
    ],
    createdAt: "2025-01-12T08:00:00Z",
    updatedAt: "2025-01-15T12:05:00Z"
  },
  {
    id: 3,
    name: "Weekly Render Pipeline",
    cronExpression: "0 2 * * 1",
    jobType: "RENDER",
    status: "PAUSED",
    config: {
      quality: "high",
      engine: "ffmpeg",
      outputFormat: "mp4"
    },
    nextRun: "2025-01-20T02:00:00Z",
    createdAt: "2025-01-08T15:00:00Z",
    updatedAt: "2025-01-14T10:00:00Z"
  }
];

const mockPipelines: PipelineStatusDTO[] = [
  {
    id: "crawl-pipeline-1",
    name: "YouTube Crawling Pipeline",
    status: "RUNNING",
    processed: 45,
    total: 60,
    throughput: 8,
    avgProcessTime: 45,
    startedAt: "2025-01-15T09:00:00Z"
  },
  {
    id: "script-pipeline-1", 
    name: "Script Generation Pipeline",
    status: "ERROR",
    processed: 12,
    total: 25,
    throughput: 0,
    avgProcessTime: 120,
    lastError: "OpenAI API rate limit exceeded",
    startedAt: "2025-01-15T12:00:00Z"
  },
  {
    id: "tts-pipeline-1",
    name: "TTS Processing Pipeline",
    status: "PAUSED",
    processed: 8,
    total: 15,
    throughput: 2,
    avgProcessTime: 180,
    startedAt: "2025-01-15T10:30:00Z"
  }
];

export function useSchedules() {
  return useQuery({
    queryKey: ["schedules", "list"],
    queryFn: async () => {
      try {
        return await SchedulesAPI.list();
      } catch (error) {
        console.warn("API not available, using mock schedules:", error);
        return mockSchedules;
      }
    }
  });
}

export function useSchedule(id: number) {
  return useQuery({
    queryKey: ["schedules", id],
    queryFn: async () => {
      try {
        return await SchedulesAPI.get(id);
      } catch (error) {
        console.warn("API not available, using mock schedule:", error);
        return mockSchedules.find(s => s.id === id) || null;
      }
    },
    enabled: !!id
  });
}

export function useCreateSchedule() {
  return useMutation({
    mutationFn: async (schedule: Omit<ScheduleDTO, "id" | "createdAt" | "updatedAt">) => {
      try {
        return await SchedulesAPI.create(schedule);
      } catch (error) {
        console.warn("API not available, using mock create:", error);
        return {
          id: Date.now(),
          ...schedule,
          createdAt: new Date().toISOString(),
          updatedAt: new Date().toISOString()
        };
      }
    }
  });
}

export function useUpdateSchedule() {
  return useMutation({
    mutationFn: async ({ id, data }: { id: number; data: Partial<ScheduleDTO> }) => {
      try {
        return await SchedulesAPI.update(id, data);
      } catch (error) {
        console.warn("API not available, using mock update:", error);
        return { ...mockSchedules.find(s => s.id === id), ...data };
      }
    }
  });
}

export function useDeleteSchedule() {
  return useMutation({
    mutationFn: async (id: number) => {
      try {
        return await SchedulesAPI.delete(id);
      } catch (error) {
        console.warn("API not available, using mock delete:", error);
        return { success: true };
      }
    }
  });
}

export function useTriggerSchedule() {
  return useMutation({
    mutationFn: async (id: number) => {
      try {
        return await SchedulesAPI.trigger(id);
      } catch (error) {
        console.warn("API not available, using mock trigger:", error);
        return { 
          jobId: `job_${Date.now()}`,
          status: "RUNNING",
          startedAt: new Date().toISOString()
        };
      }
    }
  });
}

export function usePauseSchedule() {
  return useMutation({
    mutationFn: async (id: number) => {
      try {
        return await SchedulesAPI.pause(id);
      } catch (error) {
        console.warn("API not available, using mock pause:", error);
        return { success: true };
      }
    }
  });
}

export function useResumeSchedule() {
  return useMutation({
    mutationFn: async (id: number) => {
      try {
        return await SchedulesAPI.resume(id);
      } catch (error) {
        console.warn("API not available, using mock resume:", error);
        return { success: true };
      }
    }
  });
}

export function usePipelineStatus() {
  return useQuery({
    queryKey: ["schedules", "pipelines"],
    queryFn: async () => {
      try {
        return await SchedulesAPI.getPipelines();
      } catch (error) {
        console.warn("API not available, using mock pipelines:", error);
        return mockPipelines;
      }
    },
    refetchInterval: (data: unknown) => {
      // Refetch if any pipeline is running
      const pipelines = data as PipelineStatusDTO[] | undefined;
      const hasRunningPipeline = Array.isArray(pipelines) && pipelines.some(
        p => p.status === "RUNNING"
      );
      return hasRunningPipeline ? 5000 : false;
    }
  });
}

export function usePipelineDetails(id: string) {
  return useQuery({
    queryKey: ["schedules", "pipelines", id],
    queryFn: async () => {
      try {
        return await SchedulesAPI.getPipelineStatus(id);
      } catch (error) {
        console.warn("API not available, using mock pipeline:", error);
        return mockPipelines.find(p => p.id === id) || null;
      }
    },
    enabled: !!id
  });
}

export function usePipelineLogs(id: string) {
  return useQuery({
    queryKey: ["schedules", "pipelines", id, "logs"],
    queryFn: async () => {
      try {
        return await SchedulesAPI.getPipelineLogs(id);
      } catch (error) {
        console.warn("API not available, using mock logs:", error);
        return {
          logs: [
            { timestamp: "2025-01-15T12:00:00Z", level: "INFO", message: "Pipeline started" },
            { timestamp: "2025-01-15T12:01:00Z", level: "INFO", message: "Processing item 1/25" },
            { timestamp: "2025-01-15T12:02:30Z", level: "ERROR", message: "Failed to process item: API rate limit" }
          ]
        };
      }
    },
    enabled: !!id
  });
}