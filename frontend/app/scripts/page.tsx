/* 📄 frontend/app/scripts/page.tsx (UI-04 메인) */
"use client";
import { useState } from "react";
import PromptTemplateManager from "./components/PromptTemplateManager";
import ModelSelector from "./components/ModelSelector";
import TTSRunPanel from "./components/TTSRunPanel";
import VoiceProfileManager from "./components/VoiceProfileManager";
import AudioPostProcessPanel from "./components/AudioPostProcessPanel";
import OutputTabs from "./components/OutputTabs";
import CrawlSignalsPanel from "./components/CrawlSignalsPanel";
import SignalWeightsControl from "./components/SignalWeightsControl";
import EvidenceCapturePanel from "./components/EvidenceCapturePanel";
import { useABGenerate, useAnnotate, useBindSignals, useRunLocal, useRunSelenium } from "@/hooks/useScripts";
import type { PromptTemplateDTO } from "@/src/models/dto";

export default function ScriptsPage(){
  const [mode, setMode] = useState<"local"|"selenium">("local");
  const [template, setTemplate] = useState<PromptTemplateDTO|null>(null);
  const [templateVars, setTemplateVars] = useState<any>({ tone:"친근하게", audience:"Z세대" });
  const [signalWeights, setSignalWeights] = useState<any>({ pos:0.5, neg:0.5, faq:0.5, platform:1.0 });
  const [seed, setSeed] = useState<number|undefined>(1234);
  const [scriptText, setScriptText] = useState<string>("");
  const [scriptId, setScriptId] = useState<number|undefined>(undefined);

  const runLocal = useRunLocal();
  const runSel = useRunSelenium();
  const bind = useBindSignals();
  const abGen = useABGenerate();
  const annotate = useAnnotate();

  async function onGenerate(){
    try {
      const bound = await bind.mutateAsync({
        templateId: template?.id ?? "default",
        variables: { ...templateVars, seed },
        weights: signalWeights
      });
      const body = {
        templateId: (bound as any).templateId,
        variables: (bound as any).variables,
        mode,
        engine: mode==="local" ? "ollama:llama3" : "gpt-web",
        seed
      };
      const res = mode==="local" ? await runLocal.mutateAsync(body) : await runSel.mutateAsync(body);
      setScriptId(res.scriptRunId);
      setScriptText(res.outputs?.main ?? "");
    } catch (error: any) {
      alert("생성 실패: " + (error?.message ?? error));
    }
  }

  async function onAB(){
    try {
      const out = await abGen.mutateAsync({
        templateId: template?.id ?? "default",
        variables: { ...templateVars, seed },
        weights: signalWeights,
        variants: 2
      });
      setScriptText(
        out?.candidates?.map((c:any,i:number)=>`### 안 ${i+1}\n${c.text}`).join("\n\n") ?? ""
      );
    } catch (error: any) {
      alert("A/B 생성 실패: " + (error?.message ?? error));
    }
  }

  async function onAnnotate(){
    if(!scriptId) return;
    try {
      const res = await annotate.mutateAsync({ scriptRunId: scriptId });
      setScriptText((prev)=> prev + "\n\n" + (res?.annotated ?? ""));
    } catch (error: any) {
      alert("주석 실패: " + (error?.message ?? error));
    }
  }

  return (
    <main className="grid grid-cols-1 gap-4 xl:grid-cols-[340px_1fr]">
      <aside className="rounded-2xl border p-3 space-y-3">
        <ModelSelector value={mode} onChange={setMode}/>
        <div className="grid grid-cols-2 gap-2 text-xs">
          <label className="flex items-center gap-2">seed
            <input className="w-24 rounded border p-1" type="number" value={seed ?? 0} onChange={e=>setSeed(Number(e.target.value)||0)} />
          </label>
        </div>
        <PromptTemplateManager value={template} onChange={(t,v)=>{ setTemplate(t); setTemplateVars(v);} }/>
        <CrawlSignalsPanel onInject={(vars)=> setTemplateVars((s:any)=> ({...s, ...vars}))}/>
        <SignalWeightsControl value={signalWeights} onChange={setSignalWeights}/>
        <VoiceProfileManager/>
        <AudioPostProcessPanel/>
        <EvidenceCapturePanel/>
      </aside>

      <section className="rounded-2xl border p-3">
        <div className="mb-3 flex flex-wrap items-center gap-2">
          <button 
            className="rounded bg-gray-900 px-3 py-1.5 text-sm text-white hover:bg-gray-800" 
            onClick={onGenerate}
            disabled={runLocal.isPending || runSel.isPending}
          >
            {(runLocal.isPending || runSel.isPending) ? "생성중..." : "대본 생성"}
          </button>
          <button 
            className="rounded px-3 py-1.5 text-sm hover:bg-gray-100" 
            onClick={onAB}
            disabled={abGen.isPending}
          >
            {abGen.isPending ? "생성중..." : "A/B 2안 생성"}
          </button>
          <button 
            className="rounded px-3 py-1.5 text-sm hover:bg-gray-100" 
            onClick={onAnnotate} 
            disabled={!scriptId || annotate.isPending}
          >
            {annotate.isPending ? "처리중..." : "근거/출처 주석"}
          </button>
        </div>
        <OutputTabs scriptText={scriptText} scriptRunId={scriptId}/>
        <div className="mt-4">
          <TTSRunPanel scriptRunId={scriptId}/>
        </div>
      </section>
    </main>
  );
}