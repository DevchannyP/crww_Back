"use client";
import { useEffectTemplates } from "@/hooks/useTemplates";

export default function EffectLibrary(){
  const eff = useEffectTemplates();
  
  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">이펙트 라이브러리</div>
      <div className="grid grid-cols-1 gap-1 text-xs max-h-20 overflow-y-auto">
        {eff.isLoading ? (
          <div className="text-center text-gray-500 py-2">로딩중...</div>
        ) : (eff.data ?? []).length === 0 ? (
          <div className="text-center text-gray-500 py-2">이펙트 없음</div>
        ) : (
          (eff.data ?? []).map((e:any)=> (
            <div 
              key={e.id} 
              className="rounded bg-gray-50 px-2 py-1 hover:bg-gray-100 cursor-pointer"
            >
              {e.id} · {e.name}
            </div>
          ))
        )}
      </div>
    </div>
  );
}