"use client";
import { useMutation, useQuery } from "@tanstack/react-query";
import { ScriptsAPI } from "@/lib/endpoints";

// Mock data for development
const mockTemplates = [
  {
    id: "script_gen_v1",
    version: "1.0.2",
    variables: [
      { name: "tone", type: "string", default: "친근하게" },
      { name: "audience", type: "string", default: "Z세대" }
    ],
    prompt: "톤={{tone}} 대상={{audience}} 평균별점={{avgRating}} 상위토픽={{topAspects}}"
  },
  {
    id: "product_review_v2",
    version: "2.1.0", 
    variables: [
      { name: "product", type: "string", default: "스마트폰" },
      { name: "style", type: "string", default: "리뷰" }
    ],
    prompt: "제품={{product}} 스타일={{style}} FAQ={{faq}}"
  }
];

const mockVoices = [
  { id: "ko-female-soft-01", name: "한국어 여성 부드러운 목소리", lang: ["ko-KR"], style: ["soft", "natural"] },
  { id: "ko-male-news-01", name: "한국어 남성 뉴스 목소리", lang: ["ko-KR"], style: ["news", "formal"] },
  { id: "K-Soft", name: "K-Soft 클론", lang: ["ko-KR"], style: ["soft"], clone: { trained: true } }
];

const mockSignals = {
  "YouTube": {
    source: "YouTube",
    fetchedAt: "2024-01-20T10:00:00Z",
    stats: { count: 512, avgRating: 3.9, medianRating: 4.0, likeRatio: 0.76 },
    aspects: [
      { name: "배터리", sentiment: 0.42, support: 210 },
      { name: "발열", sentiment: -0.31, support: 145 },
      { name: "디자인", sentiment: 0.35, support: 120 },
      { name: "성능", sentiment: 0.28, support: 98 },
      { name: "가격", sentiment: -0.15, support: 87 }
    ],
    quotes: {
      positive: ["배터리 오래가요", "디자인이 깔끔", "성능이 좋네요"],
      negative: ["발열이 심해요", "A/S 느림", "가격이 비싸요"]
    },
    faq: ["환불 방법?", "호환 액세서리?", "보증 기간은?"],
    quality: { botSuspectRate: 0.03, duplicates: 12 }
  },
  "Reddit": {
    source: "Reddit",
    fetchedAt: "2024-01-20T10:00:00Z",
    stats: { count: 256, avgRating: 4.1, medianRating: 4.0, likeRatio: 0.82 },
    aspects: [
      { name: "사용성", sentiment: 0.55, support: 180 },
      { name: "내구성", sentiment: 0.25, support: 120 },
      { name: "가성비", sentiment: -0.12, support: 95 }
    ],
    quotes: {
      positive: ["사용하기 편해요", "내구성이 좋음", "괜찮은 가격"],
      negative: ["조금 비싸요", "배송이 늦어요"]
    },
    faq: ["사용법?", "교체 주기?"],
    quality: { botSuspectRate: 0.01, duplicates: 5 }
  }
};

export function useTemplates(){ 
  return useQuery({ 
    queryKey: ["scripts","templates"], 
    queryFn: async () => {
      try {
        return await ScriptsAPI.listTemplates();
      } catch (error) {
        console.warn("API not available, using mock data:", error);
        return mockTemplates;
      }
    }
  }); 
}

export function useTemplateSave(){ 
  return useMutation({ 
    mutationFn: ScriptsAPI.saveTemplate 
  }); 
}

export function useRunLocal(){ 
  return useMutation({ 
    mutationFn: async (body: any) => {
      try {
        return await ScriptsAPI.runLocal(body);
      } catch (error) {
        console.warn("API not available, using mock response:", error);
        return {
          scriptRunId: Math.floor(Math.random() * 1000) + 1,
          mode: "local",
          model: body.engine || "ollama:llama3",
          outputs: {
            main: "## 대본 (Mock)\n\n안녕하세요! 오늘은 " + (body.variables?.tone || "친근하게") + " " + (body.variables?.audience || "여러분") + "과 함께 이야기해보겠습니다.\n\n본론 내용이 여기에 들어갑니다...\n\n마무리 인사입니다."
          }
        };
      }
    }
  }); 
}

export function useRunSelenium(){ 
  return useMutation({ 
    mutationFn: async (body: any) => {
      try {
        return await ScriptsAPI.runSelenium(body);
      } catch (error) {
        console.warn("API not available, using mock response:", error);
        return {
          scriptRunId: Math.floor(Math.random() * 1000) + 100,
          mode: "selenium",
          model: body.engine || "gpt-web",
          outputs: {
            main: "## 대본 (Selenium Mock)\n\n" + (body.variables?.tone || "친근한") + " 톤으로 " + (body.variables?.audience || "시청자분들") + "께 전달하는 내용입니다.\n\n웹 스튜디오에서 생성된 대본 내용...\n\n감사합니다!"
          }
        };
      }
    }
  }); 
}

export function useOutputs(id?:number, opt?:any){
  return useQuery({ 
    ...opt, 
    queryKey:["scripts","outputs",id], 
    queryFn: ()=> ScriptsAPI.getOutputs(id!), 
    enabled: !!id && (opt?.enabled ?? true) 
  });
}

export function useVoices(){ 
  return useQuery({ 
    queryKey:["tts","voices"], 
    queryFn: async () => {
      try {
        return await ScriptsAPI.listVoices();
      } catch (error) {
        console.warn("API not available, using mock voices:", error);
        return mockVoices;
      }
    }
  }); 
}

export function useCloneVoice(){ 
  return useMutation({ 
    mutationFn: ScriptsAPI.cloneVoice 
  }); 
}

export function useRunTtsLocal(){ 
  return useMutation({ 
    mutationFn: ScriptsAPI.runTtsLocal 
  }); 
}

export function useRunTtsSelenium(){ 
  return useMutation({ 
    mutationFn: ScriptsAPI.runTtsSelenium 
  }); 
}

export function usePostprocess(){ 
  return useMutation({ 
    mutationFn: ScriptsAPI.postprocess 
  }); 
}

export function useAlign(){ 
  return useMutation({ 
    mutationFn: ScriptsAPI.align 
  }); 
}

export function useIngestSignals(){ 
  return useMutation({ 
    mutationFn: ScriptsAPI.ingestSignals 
  }); 
}

export function useSignalsBySource(source:string){ 
  return useQuery({ 
    queryKey:["signals",source], 
    queryFn: async () => {
      try {
        return await ScriptsAPI.getSignals(source);
      } catch (error) {
        console.warn("API not available, using mock signals:", error);
        return (mockSignals as any)[source] || {
          source,
          stats: { count: 0, avgRating: 0 },
          aspects: [],
          quotes: { positive: [], negative: [] },
          faq: [],
          quality: { botSuspectRate: 0, duplicates: 0 }
        };
      }
    }
  }); 
}

export function useComputeSignals(){ 
  return useMutation({ 
    mutationFn: ScriptsAPI.computeSignals 
  }); 
}

export function useValidateSignals(){ 
  return useMutation({ 
    mutationFn: ScriptsAPI.validateSignals 
  }); 
}

export function useBindSignals(){ 
  return useMutation({ 
    mutationFn: async (body: any) => {
      try {
        return await ScriptsAPI.bindSignals(body);
      } catch (error) {
        console.warn("API not available, using mock bind:", error);
        return {
          templateId: body.templateId || "script_gen_v1",
          variables: { ...body.variables, weights: body.weights }
        };
      }
    }
  }); 
}

export function useABGenerate(){ 
  return useMutation({ 
    mutationFn: async (body: any) => {
      try {
        return await ScriptsAPI.abGenerate(body);
      } catch (error) {
        console.warn("API not available, using mock A/B:", error);
        return {
          candidates: [
            { text: "## 안 1 (긍정 강조)\n\n긍정적인 측면을 강조한 대본입니다...\n\n좋은 점들을 중심으로 설명합니다." },
            { text: "## 안 2 (균형 잡힌)\n\n장단점을 균형있게 다룬 대본입니다...\n\n객관적인 정보를 제공합니다." }
          ]
        };
      }
    }
  }); 
}

export function useAnnotate(){ 
  return useMutation({ 
    mutationFn: async (body: any) => {
      try {
        return await ScriptsAPI.annotate(body);
      } catch (error) {
        console.warn("API not available, using mock annotation:", error);
        return {
          annotated: "※ 근거: YouTube/Reddit 표본 512개 분석 (30일간) - Mock 데이터\n※ 평균 별점: 3.9/5.0\n※ 주요 키워드: 배터리(42% 긍정), 발열(31% 부정), 디자인(35% 긍정)"
        };
      }
    }
  }); 
}

export function useEvidenceList(runId?:string, opt?:any){
  return useQuery({
    ...(opt||{}),
    queryKey:["evidence",runId],
    queryFn: ()=> ScriptsAPI.listEvidence(runId!),
    enabled: !!runId && (opt?.enabled ?? true)
  });
}