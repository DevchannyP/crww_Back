"use client";
import { useQuery } from "@tanstack/react-query";
import type { VideoItemDTO } from "@/models/dto";

// Sample data for demonstration
const sampleVideos: VideoItemDTO[] = [
  {
    id: 1,
    title: "Sample Video 1",
    folderId: 1,
    duration: 120,
    resolution: "1920x1080",
    path: "/videos/sample1.mp4",
    fileSize: 52428800,
    sourceUrl: "https://example.com/video1",
    downloadedAt: "2024-01-15T10:00:00Z",
    sttConfidence: 0.95,
    rating: 4,
    tags: ["tutorial", "frontend"],
    createdAt: "2024-01-15T10:00:00Z"
  },
  {
    id: 2,
    title: "Sample Video 2",
    folderId: 2,
    duration: 180,
    resolution: "1280x720",
    path: "/videos/sample2.mp4",
    fileSize: 41943040,
    sourceUrl: "https://example.com/video2",
    downloadedAt: "2024-01-16T14:30:00Z",
    sttConfidence: 0.87,
    rating: 5,
    tags: ["backend", "api"],
    createdAt: "2024-01-16T14:30:00Z"
  },
  {
    id: 3,
    title: "Sample Video 3",
    folderId: 1,
    duration: 95,
    resolution: "1920x1080",
    path: "/videos/sample3.mp4",
    fileSize: 31457280,
    sourceUrl: "https://example.com/video3",
    downloadedAt: "2024-01-17T09:15:00Z",
    sttConfidence: 0.92,
    rating: 3,
    tags: ["database", "sql"],
    createdAt: "2024-01-17T09:15:00Z"
  }
];

const sampleFolders = [
  { id: 1, name: "Frontend Tutorials", parentId: null },
  { id: 2, name: "Backend Development", parentId: null },
  { id: 3, name: "Database", parentId: 2 }
];

const sampleTags = [
  { name: "tutorial", count: 15 },
  { name: "frontend", count: 8 },
  { name: "backend", count: 12 },
  { name: "api", count: 6 },
  { name: "database", count: 4 },
  { name: "sql", count: 3 }
];

export function useLibraryList(params?: any) {
  return useQuery({
    queryKey: ["library", "list", params],
    queryFn: () => {
      // Simple filtering based on params
      let filteredVideos = [...sampleVideos];
      
      if (params?.q) {
        const query = params.q.toLowerCase();
        filteredVideos = filteredVideos.filter(v => 
          v.title?.toLowerCase().includes(query) || 
          v.tags?.some(tag => tag.toLowerCase().includes(query))
        );
      }
      
      if (params?.folders?.length > 0) {
        filteredVideos = filteredVideos.filter(v => 
          params.folders.includes(v.folderId)
        );
      }
      
      if (params?.sort) {
        switch (params.sort) {
          case "rating":
            filteredVideos.sort((a, b) => (b.rating || 0) - (a.rating || 0));
            break;
          case "stt":
            filteredVideos.sort((a, b) => (b.sttConfidence || 0) - (a.sttConfidence || 0));
            break;
          case "duration":
            filteredVideos.sort((a, b) => (b.duration || 0) - (a.duration || 0));
            break;
          default: // recent
            filteredVideos.sort((a, b) => 
              new Date(b.createdAt || 0).getTime() - new Date(a.createdAt || 0).getTime()
            );
        }
      }
      
      return { data: { items: filteredVideos } };
    }
  });
}

export function useFolders() {
  return useQuery({
    queryKey: ["folders"],
    queryFn: () => ({ data: sampleFolders })
  });
}

export function useTags() {
  return useQuery({
    queryKey: ["tags"],
    queryFn: () => ({ data: sampleTags })
  });
}

export function useCreateSnapshot() {
  return {
    mutate: () => {},
    mutateAsync: async () => ({})
  };
}

export function useSelections() {
  return useQuery({
    queryKey: ["selections"],
    queryFn: () => ({ data: [] })
  });
}

export function useDiffList(snapshotId?: string, enabled?: boolean, params?: any) {
  return useQuery({
    queryKey: ["diff", "list", snapshotId, params],
    queryFn: () => ({ data: { items: [] } }),
    enabled
  });
}