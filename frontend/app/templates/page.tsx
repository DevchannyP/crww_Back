/* 📄 frontend/app/templates/page.tsx (UI-05 메인, 정비판) */
"use client";
import { useEffect, useState } from "react";
import TemplateGallery from "./components/TemplateGallery";
import TemplateInspector from "./components/TemplateInspector";
import RenderControls from "./components/RenderControls";
import ProgressPanel from "./components/ProgressPanel";
import VariableBinder from "./components/VariableBinder";
import FontCheckStatus from "./components/FontCheckStatus";
import EffectLibrary from "./components/EffectLibrary";
import TimelineCanvas from "./components/TimelineCanvas";
import EffectInspector from "./components/EffectInspector";
import AudioPackLibrary from "./components/AudioPackLibrary";
import BgmDesigner from "./components/BgmDesigner";
import SfxMapper from "./components/SfxMapper";
import DuckingPanel from "./components/DuckingPanel";
import MixBusMeter from "./components/MixBusMeter";
import { useFontsStatus, usePreviewRender, useRenderFinal, useRenderStatus, useTemplates } from "@/hooks/useTemplates";
import type { TemplateDTO } from "@/src/models/dto";

export default function TemplatesPage(){
  const list = useTemplates();
  const fonts = useFontsStatus();
  const preview = usePreviewRender();
  const finalR = useRenderFinal();
  const [selected, setSelected] = useState<TemplateDTO|null>(null);
  const [vars, setVars] = useState<any>({ title:"제목", subtitle:"소제목" });
  const [engine, setEngine] = useState<"auto"|"ffmpeg"|"resolve">("auto");
  const [profile, setProfile] = useState<string>("YouTube_4K");
  const [mode, setMode] = useState<"preview"|"final">("preview");
  const [renderId, setRenderId] = useState<number|undefined>(undefined);
  const status = useRenderStatus(renderId);

  useEffect(()=>{ 
    if(list.data && !selected) {
      setSelected(list.data[0] ?? null);
    }
  }, [list.data, selected]);

  async function onPreview(){
    if(!selected) return;
    try {
      const res = await preview.mutateAsync({ 
        templateId: selected.id, 
        engine, 
        profile, 
        variables: vars 
      });
      setRenderId(res.id);
    } catch (error: any) {
      alert("프리뷰 실패: " + (error?.message ?? error));
    }
  }

  async function onFinal(){
    if(!selected) return;
    try {
      const res = await finalR.mutateAsync({ 
        templateId: selected.id, 
        engine, 
        profile, 
        variables: vars, 
        codec:"h264", 
        bitrate:"18M", 
        gpu:true 
      });
      setRenderId(res.id);
    } catch (error: any) {
      alert("렌더 실패: " + (error?.message ?? error));
    }
  }

  return (
    <main className="grid grid-cols-1 gap-4 2xl:grid-cols-[360px_1fr]">
      <aside className="rounded-2xl border p-3 space-y-3">
        <TemplateGallery 
          items={list.data ?? []} 
          value={selected?.id} 
          onChange={(id)=> setSelected(list.data?.find(t=>t.id===id) ?? null)} 
        />
        <VariableBinder value={vars} onChange={setVars}/>
        <RenderControls 
          engine={engine} 
          onEngine={setEngine} 
          profile={profile} 
          onProfile={setProfile} 
          mode={mode} 
          onMode={setMode} 
          onPreview={onPreview} 
          onFinal={onFinal} 
          isLoading={preview.isPending || finalR.isPending}
        />
        <FontCheckStatus data={fonts.data}/>
        <EffectLibrary/>
        <AudioPackLibrary/>
        <BgmDesigner/>
        <SfxMapper/>
        <DuckingPanel/>
        <MixBusMeter status={status.data}/>
      </aside>

      <section className="rounded-2xl border p-3 space-y-3">
        <TemplateInspector template={selected}/>
        <EffectInspector/>
        <TimelineCanvas/>
        <ProgressPanel renderId={renderId} status={status.data}/>
      </section>
    </main>
  );
}