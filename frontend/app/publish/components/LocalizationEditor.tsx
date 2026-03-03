"use client";
import { useState } from "react";

export default function LocalizationEditor(){
  const [langs, setLangs] = useState<{code:string,title:string,desc:string}[]>([
    { code:"en", title:"Title (EN)", desc:"Desc (EN)" }
  ]);
  function add(){ setLangs(v=>[...v,{code:"ja", title:"Title (JA)", desc:"Desc (JA)"}]); }
  return (
    <div className="rounded-xl border p-3 text-sm">
      <div className="mb-1 flex items-center justify-between">
        <div className="text-xs font-semibold">로컬라이제이션</div>
        <button className="rounded px-3 py-1.5 text-xs hover:bg-gray-100" onClick={add}>언어 추가</button>
      </div>
      <ul className="space-y-2">
        {langs.map((l,i)=>(
          <li key={i} className="grid grid-cols-3 gap-2 items-center">
            <input className="rounded border p-2 text-xs" value={l.code} onChange={(e)=>setLangs(s=>s.map((x,j)=>i===j?{...x,code:e.target.value}:x))}/>
            <input className="rounded border p-2 text-xs col-span-2" value={l.title} onChange={(e)=>setLangs(s=>s.map((x,j)=>i===j?{...x,title:e.target.value}:x))}/>
            <textarea className="rounded border p-2 text-xs col-span-3" value={l.desc} onChange={(e)=>setLangs(s=>s.map((x,j)=>i===j?{...x,desc:e.target.value}:x))}/>
          </li>
        ))}
      </ul>
      <p className="mt-2 text-[11px] text-gray-500">※ 기본언어(defaultLanguage)를 먼저 설정한 뒤 로컬라이제이션 적용을 권장합니다.</p>
    </div>
  );
}