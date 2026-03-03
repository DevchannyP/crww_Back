"use client";
import { useOutputs } from "@/hooks/useScripts";
import { useState } from "react";

export default function OutputTabs({ scriptText, scriptRunId }:{ scriptText:string; scriptRunId?:number }){
  const [tab, setTab] = useState<"script"|"chapters"|"subs"|"audio">("script");
  const outs = useOutputs(scriptRunId, { enabled: !!scriptRunId });
  
  const chapters = ((outs.data as any)?.chapters && Array.isArray((outs.data as any).chapters)) 
    ? (outs.data as any).chapters 
    : [{"t":0,"title":"Intro"}];

  return (
    <div className="rounded-2xl border p-3">
      <div className="mb-2 flex gap-1">
        {[
          { key: "script", label: "대본" },
          { key: "chapters", label: "챕터" },
          { key: "subs", label: "자막" },
          { key: "audio", label: "오디오" }
        ].map(({ key, label })=>(
          <button 
            key={key} 
            onClick={()=>setTab(key as any)} 
            className={`rounded px-2 py-1 text-sm ${tab===key ? "bg-blue-600 text-white":"hover:bg-gray-100"}`}
          >
            {label}
          </button>
        ))}
      </div>
      
      <div className="rounded border bg-gray-50 p-2 text-xs min-h-[200px]">
        {outs.isLoading && scriptRunId ? (
          <div className="text-center text-gray-500 py-8">로딩중...</div>
        ) : (
          <>
            {tab==="script" && (
              <pre className="whitespace-pre-wrap">
                {scriptText || (outs.data as any)?.main || "대본이 여기에 표시됩니다."}
              </pre>
            )}
            {tab==="chapters" && (
              <pre className="whitespace-pre-wrap">
                {JSON.stringify(chapters, null, 2)}
              </pre>
            )}
            {tab==="subs" && (
              <pre className="whitespace-pre-wrap">
                {(outs.data as any)?.srt ?? "1\n00:00:00,000 --> 00:00:01,000\n안녕하세요"}
              </pre>
            )}
            {tab==="audio" && (
              <div className="text-center py-8">
                <div className="mb-2">오디오: {(outs.data as any)?.audio ?? "없음"}</div>
                {(outs.data as any)?.audio && (
                  <audio controls className="w-full">
                    <source src={(outs.data as any).audio} />
                  </audio>
                )}
              </div>
            )}
          </>
        )}
      </div>
    </div>
  );
}