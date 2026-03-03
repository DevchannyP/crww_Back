"use client";
import { useMutation, useQuery } from "@tanstack/react-query";
import { FinalsAPI } from "@/lib/endpoints";
import type { FinalDTO, PatchDTO, SchedulerDTO } from "@/models/dto";

// Mock data for development
const mockFinals: FinalDTO[] = [
  {
    id: 1,
    title: "Sample Final Video 1",
    resolution: "1920x1080",
    duration: 120,
    fileSize: 50.5,
    status: "READY",
    outputPath: "/outputs/final_1.mp4",
    thumbnailPath: "/thumbnails/final_1.jpg",
    createdAt: "2025-01-15T10:00:00Z",
    updatedAt: "2025-01-15T12:00:00Z"
  },
  {
    id: 2,
    title: "Sample Final Video 2",
    resolution: "1080x1920",
    duration: 90,
    fileSize: 35.2,
    status: "PROCESSING",
    createdAt: "2025-01-15T11:00:00Z",
    updatedAt: "2025-01-15T11:30:00Z"
  }
];

const mockScheduler: SchedulerDTO = {
  id: "main-scheduler",
  status: "ACTIVE",
  pipelines: [
    {
      id: "video-processing",
      name: "Video Processing Pipeline",
      status: "RUNNING",
      processed: 15,
      total: 20,
      throughput: 5,
      avgProcessTime: 120
    },
    {
      id: "audio-processing", 
      name: "Audio Processing Pipeline",
      status: "PAUSED",
      processed: 8,
      total: 12,
      throughput: 3,
      avgProcessTime: 60
    }
  ],
  stats: {
    totalJobs: 150,
    completed: 140,
    failed: 5,
    avgProcessTime: 95
  },
  recentActivity: [
    {
      action: "Pipeline started",
      target: "video-processing",
      timestamp: "2025-01-15T12:30:00Z"
    },
    {
      action: "Job completed",
      target: "final_001.mp4",
      timestamp: "2025-01-15T12:25:00Z"
    }
  ]
};

export function useFinals() {
  return useQuery({
    queryKey: ["finals", "list"],
    queryFn: async () => {
      try {
        return await FinalsAPI.list();
      } catch (error) {
        console.warn("API not available, using mock finals:", error);
        return mockFinals;
      }
    }
  });
}

export function useFinal(id: number) {
  return useQuery({
    queryKey: ["finals", id],
    queryFn: async () => {
      try {
        return await FinalsAPI.get(id);
      } catch (error) {
        console.warn("API not available, using mock final:", error);
        return mockFinals.find(f => f.id === id) || null;
      }
    },
    enabled: !!id
  });
}

export function useUpdateFinal() {
  return useMutation({
    mutationFn: async ({ id, data }: { id: number; data: Partial<FinalDTO> }) => {
      try {
        return await FinalsAPI.update(id, data);
      } catch (error) {
        console.warn("API not available, using mock update:", error);
        return { ...mockFinals.find(f => f.id === id), ...data };
      }
    }
  });
}

export function useDeleteFinal() {
  return useMutation({
    mutationFn: async (id: number) => {
      try {
        return await FinalsAPI.delete(id);
      } catch (error) {
        console.warn("API not available, using mock delete:", error);
        return { success: true };
      }
    }
  });
}

export function usePatchApply() {
  return useMutation({
    mutationFn: async (patch: Omit<PatchDTO, "id" | "createdAt">) => {
      try {
        return await FinalsAPI.applyPatch(patch);
      } catch (error) {
        console.warn("API not available, using mock patch:", error);
        return {
          id: Date.now(),
          ...patch,
          status: "APPLIED" as const,
          createdAt: new Date().toISOString(),
          appliedAt: new Date().toISOString()
        };
      }
    }
  });
}

export function useFinalsScheduler() {
  return useQuery({
    queryKey: ["finals", "scheduler"],
    queryFn: async () => {
      try {
        return await FinalsAPI.getScheduler();
      } catch (error) {
        console.warn("API not available, using mock scheduler:", error);
        return mockScheduler;
      }
    },
    refetchInterval: (data: unknown) => {
      // Refetch if any pipeline is running
      const scheduler = data as SchedulerDTO | undefined;
      const hasRunningPipeline = scheduler?.pipelines?.some(
        p => p.status === "RUNNING"
      );
      return hasRunningPipeline ? 3000 : false;
    }
  });
}

export function useUpdateScheduler() {
  return useMutation({
    mutationFn: async (data: Partial<SchedulerDTO>) => {
      try {
        return await FinalsAPI.updateScheduler(data);
      } catch (error) {
        console.warn("API not available, using mock scheduler update:", error);
        return { ...mockScheduler, ...data };
      }
    }
  });
}

export function usePausePipeline() {
  return useMutation({
    mutationFn: async (pipelineId: string) => {
      try {
        return await FinalsAPI.pausePipeline(pipelineId);
      } catch (error) {
        console.warn("API not available, using mock pause:", error);
        return { success: true };
      }
    }
  });
}

export function useResumePipeline() {
  return useMutation({
    mutationFn: async (pipelineId: string) => {
      try {
        return await FinalsAPI.resumePipeline(pipelineId);
      } catch (error) {
        console.warn("API not available, using mock resume:", error);
        return { success: true };
      }
    }
  });
}

export function useStopPipeline() {
  return useMutation({
    mutationFn: async (pipelineId: string) => {
      try {
        return await FinalsAPI.stopPipeline(pipelineId);
      } catch (error) {
        console.warn("API not available, using mock stop:", error);
        return { success: true };
      }
    }
  });
}