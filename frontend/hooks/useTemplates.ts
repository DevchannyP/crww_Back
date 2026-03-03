"use client";
import { useMutation, useQuery } from "@tanstack/react-query";
import { TemplatesAPI, AudioAPI, EffectsAPI } from "@/lib/endpoints";

// Mock data for development
const mockTemplates = [
  {
    id: 1,
    name: "Bold Subtitles 16:9",
    tags: ["16:9", "subs-bold", "brandA"],
    schemaVersion: "3.0",
    timeline: { type: "otio", payload: "{}" },
    variables: { title: "string", subtitle: "string" },
    assets: { 
      fonts: ["fonts/Inter-Bold.ttf"], 
      subtitles: "subs/captions.ass" 
    },
    effects: [],
    audio: { 
      profile: "youtube", 
      buses: ["DX", "MUS", "SFX", "MASTER"] 
    },
    engineOverrides: { 
      ffmpeg: { filtergraph: "drawtext=...,subtitles=..." }, 
      resolve: { deliverPreset: "YouTube_4K" } 
    },
    constraints: { 
      video: { scale: "1920:1080", fps: 30 } 
    }
  },
  {
    id: 2,
    name: "Clean Minimal 9:16",
    tags: ["9:16", "minimal", "mobile"],
    schemaVersion: "3.0",
    variables: { title: "string", author: "string" },
    assets: { 
      fonts: ["fonts/Roboto-Regular.ttf"] 
    },
    constraints: { 
      video: { scale: "1080:1920", fps: 30 } 
    }
  }
];

const mockEffects = [
  {
    id: "whip-pan",
    name: "Whip Pan",
    category: "transition",
    paramsSchema: {
      direction: { type: "string", enum: ["left", "right"], default: "left" },
      duration: { type: "number", default: 0.18 }
    },
    map: {
      ffmpeg: "translate+tblend",
      resolve: { transition: "WhipPan" }
    }
  },
  {
    id: "zoom-blur",
    name: "Zoom Blur",
    category: "effect",
    paramsSchema: {
      intensity: { type: "number", default: 5 },
      duration: { type: "number", default: 0.5 }
    },
    map: {
      ffmpeg: "zoompan+blur",
      resolve: { effect: "ZoomBlur" }
    }
  }
];

const mockAudioPacks = [
  {
    id: "free-pack-01",
    name: "Free Essentials Pack",
    type: "mixed",
    license: "CC0",
    assets: [
      {
        id: "bgm_lofi_120",
        path: "bgm/lofi_120.mp3",
        mood: ["lofi", "calm"],
        bpm: 120,
        key: "C",
        loop: true,
        duration: 180000
      },
      {
        id: "whoosh_fast",
        path: "sfx/whoosh_fast.wav",
        category: ["transition", "whip"],
        duration: 800
      }
    ]
  }
];

const mockFontsStatus = {
  fonts: [
    { name: "Inter-Bold.ttf", ok: false, fallback: "Arial" },
    { name: "NotoSansKR-Regular.otf", ok: true },
    { name: "Roboto-Regular.ttf", ok: true }
  ]
};

export function useTemplates(){ 
  return useQuery({ 
    queryKey:["tpl","list"], 
    queryFn: async () => {
      try {
        return await TemplatesAPI.listTemplates();
      } catch (error) {
        console.warn("API not available, using mock templates:", error);
        return mockTemplates;
      }
    }
  }); 
}

export function useFontsStatus(){ 
  return useQuery({ 
    queryKey:["tpl","fonts"], 
    queryFn: async () => {
      try {
        return await TemplatesAPI.fontsStatus();
      } catch (error) {
        console.warn("API not available, using mock fonts:", error);
        return mockFontsStatus;
      }
    }
  }); 
}

export function usePreviewRender(){ 
  return useMutation({ 
    mutationFn: async (body: any) => {
      try {
        return await TemplatesAPI.preview(body);
      } catch (error) {
        console.warn("API not available, using mock preview:", error);
        return {
          id: Math.floor(Math.random() * 1000) + 1,
          templateId: body.templateId,
          status: "RUNNING",
          progress: 10,
          stage: "초기화"
        };
      }
    }
  }); 
}

export function useRenderFinal(){ 
  return useMutation({ 
    mutationFn: async (body: any) => {
      try {
        return await TemplatesAPI.final(body);
      } catch (error) {
        console.warn("API not available, using mock final:", error);
        return {
          id: Math.floor(Math.random() * 1000) + 100,
          templateId: body.templateId,
          status: "RUNNING",
          progress: 5,
          stage: "렌더 준비"
        };
      }
    }
  }); 
}

export function useRenderStatus(id?:number){ 
  return useQuery({ 
    queryKey:["tpl","render",id], 
    queryFn: async () => {
      if (!id) return null;
      try {
        return await TemplatesAPI.getRender(id);
      } catch (error) {
        console.warn("API not available, using mock status:", error);
        // Mock progressive status
        const progress = Math.min(100, 10 + Math.floor(Date.now() / 1000) % 90);
        const stages = ["초기화", "디코딩", "FX 적용", "인코딩", "완료"];
        const stageIndex = Math.floor(progress / 20);
        
        return {
          id,
          status: progress >= 100 ? "DONE" : "RUNNING",
          progress,
          stage: stages[Math.min(stageIndex, stages.length - 1)],
          outputPath: progress >= 100 ? `outputs/mock_${id}.mp4` : null,
          lufs: progress >= 100 ? -14.0 : null,
          tp: progress >= 100 ? -1.0 : null
        };
      }
    },
    enabled: !!id,
    refetchInterval: (data) => {
      // Only refetch if still in progress
      return (data as any)?.status === "RUNNING" ? 2000 : false;
    }
  }); 
}

export function useEffectTemplates(){ 
  return useQuery({ 
    queryKey:["eff","templates"], 
    queryFn: async () => {
      try {
        return await EffectsAPI.list();
      } catch (error) {
        console.warn("API not available, using mock effects:", error);
        return mockEffects;
      }
    }
  }); 
}

export function useAudioPacks(){ 
  return useQuery({ 
    queryKey:["audio","packs"], 
    queryFn: async () => {
      try {
        return await AudioAPI.packs();
      } catch (error) {
        console.warn("API not available, using mock audio packs:", error);
        return mockAudioPacks;
      }
    }
  }); 
}