"use client";
import { useEffect, useState } from "react";
import { useTemplates, useTemplateSave } from "@/hooks/useScripts";
import type { PromptTemplateDTO } from "@/src/models/dto";

export default function PromptTemplateManager({ value, onChange }:{ value:PromptTemplateDTO|null, onChange:(t:PromptTemplateDTO, vars:any)=>void }){
  const list = useTemplates();
  const save = useTemplateSave();
  const [selected, setSelected] = useState<string>("");
  const [vars, setVars] = useState<any>({ tone:"친근하게", audience:"Z세대" });

  useEffect(()=>{
    if(list.data && list.data.length>0 && !selected){
      setSelected(list.data[0].id);
      onChange(list.data[0], vars);
    }
  }, [list.data, selected, onChange, vars]);

  const tpl = list.data?.find(t => t.id===selected) ?? null;

  return (
    <div className="rounded-xl border p-2">
      <div className="mb-1 text-xs font-semibold">프롬프트 템플릿</div>
      <select className="w-full rounded border p-2 text-sm" value={selected}
        onChange={(e)=>{ 
          setSelected(e.target.value); 
          const t=list.data?.find(x=>x.id===e.target.value); 
          if(t) onChange(t,vars); 
        }}>
        <option value="">템플릿 선택</option>
        {(list.data ?? []).map(t => <option key={t.id} value={t.id}>{t.id} v{t.version}</option>)}
      </select>
      <div className="mt-2 grid grid-cols-2 gap-2 text-xs">
        <input 
          className="rounded border p-2" 
          placeholder="tone" 
          value={vars.tone ?? ""} 
          onChange={(e)=>{ 
            const nv={...vars, tone:e.target.value}; 
            setVars(nv); 
            if(tpl) onChange(tpl,nv); 
          }}
        />
        <input 
          className="rounded border p-2" 
          placeholder="audience" 
          value={vars.audience ?? ""} 
          onChange={(e)=>{ 
            const nv={...vars, audience:e.target.value}; 
            setVars(nv); 
            if(tpl) onChange(tpl,nv); 
          }}
        />
      </div>
      <div className="mt-2 text-[11px] text-gray-500">신호 패널에서 avgRating/topAspects/quotes/faq 등 자동 주입</div>
      <div className="mt-2 text-right">
        <button 
          className="rounded bg-gray-900 px-2 py-1 text-xs text-white hover:bg-gray-800"
          onClick={()=> save.mutate({ id: "script_gen_v2", version: "1.0.0", variables: [], prompt: "..." })}
          disabled={save.isPending}
        >
          {save.isPending ? "저장중..." : "새 템플릿 저장"}
        </button>
      </div>
    </div>
  );
}