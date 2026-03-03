"use client";
import { useAudioPacks } from "@/hooks/useTemplates";

export default function AudioPackLibrary(){
  const packs = useAudioPacks();
  
  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">오디오 팩</div>
      <div className="grid grid-cols-1 gap-1 text-xs max-h-20 overflow-y-auto">
        {packs.isLoading ? (
          <div className="text-center text-gray-500 py-2">로딩중...</div>
        ) : (packs.data ?? []).length === 0 ? (
          <div className="text-center text-gray-500 py-2">오디오 팩 없음</div>
        ) : (
          (packs.data ?? []).map((p:any)=>(
            <div 
              key={p.id} 
              className="rounded bg-gray-50 px-2 py-1 hover:bg-gray-100 cursor-pointer"
            >
              {p.id} · {p.name} · {p.type} · {p.license}
            </div>
          ))
        )}
      </div>
    </div>
  );
}