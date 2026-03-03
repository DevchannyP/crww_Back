"use client";
import { useState } from "react";

type Cap = { lang:string; name:string; path:string; draft?:boolean };
export default function CaptionManager(){
  const [caps, setCaps] = useState<Cap[]>([{ lang:"ko", name:"Korean", path:"subs/ok.vtt", draft:false }]);
  function add(){
    setCaps(v=>[...v,{ lang:"en", name:"English", path:"subs/en.vtt", draft:false }]);
  }
  return (
    <div className="rounded-xl border p-3 text-sm">
      <div className="mb-1 flex items-center justify-between">
        <div className="text-xs font-semibold">자막</div>
        <button className="rounded px-3 py-1.5 text-xs hover:bg-gray-100" onClick={add}>추가</button>
      </div>
      <ul className="space-y-2">
        {caps.map((c,i)=>(
          <li key={i} className="grid grid-cols-4 gap-2">
            <input className="rounded border p-2 text-xs" value={c.lang} onChange={(e)=>setCaps(s=>s.map((x,j)=>i===j?{...x,lang:e.target.value}:x))}/>
            <input className="rounded border p-2 text-xs" value={c.name} onChange={(e)=>setCaps(s=>s.map((x,j)=>i===j?{...x,name:e.target.value}:x))}/>
            <input className="rounded border p-2 text-xs col-span-2" value={c.path} onChange={(e)=>setCaps(s=>s.map((x,j)=>i===j?{...x,path:e.target.value}:x))}/>
          </li>
        ))}
      </ul>
      <p className="mt-2 text-[11px] text-gray-500">※ captions.insert는 1회 400 쿼터 포인트가 사용됩니다.</p>
    </div>
  );
}