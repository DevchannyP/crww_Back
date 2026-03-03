"use client";
import { useVoices, useCloneVoice } from "@/hooks/useScripts";
import { useState } from "react";

export default function VoiceProfileManager(){
  const list = useVoices();
  const clone = useCloneVoice();
  const [name, setName] = useState("K-Soft");

  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">보이스 프로필</div>
      <div className="mb-1 grid grid-cols-2 gap-2">
        <input 
          className="rounded border p-2 text-xs" 
          placeholder="Voice name"
          value={name} 
          onChange={(e)=>setName(e.target.value)} 
        />
        <button 
          className="rounded bg-gray-900 px-2 py-1 text-xs text-white hover:bg-gray-800 disabled:bg-gray-400" 
          onClick={()=> clone.mutate({ name })}
          disabled={clone.isPending}
        >
          {clone.isPending ? "클로닝중..." : "클로닝"}
        </button>
      </div>
      <div className="grid grid-cols-1 gap-1 text-xs max-h-20 overflow-y-auto">
        {list.isLoading ? (
          <div className="text-center text-gray-500 py-2">로딩중...</div>
        ) : (
          (list.data ?? []).map((v: any) => (
            <div key={v.id} className="rounded bg-gray-50 px-2 py-1">
              {v.id} · {v.name}
            </div>
          ))
        )}
      </div>
    </div>
  );
}