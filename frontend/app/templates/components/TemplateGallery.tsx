"use client";
import type { TemplateDTO } from "@/src/models/dto";

export default function TemplateGallery({items, value, onChange}:{
  items:TemplateDTO[]; 
  value?:number; 
  onChange:(id:number)=>void
}){
  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">템플릿 갤러리</div>
      <div className="grid grid-cols-1 gap-2 max-h-64 overflow-y-auto">
        {Array.isArray(items) && items.map(t=>(
          <button key={t.id} onClick={()=>onChange(t.id)}
            className={`rounded border px-2 py-2 text-left transition-colors ${
              value===t.id
                ? "border-blue-600 bg-blue-50" 
                : "hover:bg-gray-50"
            }`}>
            <div className="font-medium">{t.name}</div>
            <div className="text-[11px] text-gray-500">
              {(t.tags ?? []).join(" · ")} · {t.constraints?.video?.scale ?? "1920x1080"} ·
              {t?.engineOverrides?.resolve ? " resolve" : ""}{t?.engineOverrides?.ffmpeg ? " ffmpeg" : ""}
            </div>
          </button>
        ))}
        {!Array.isArray(items) || items.length===0 && (
          <div className="text-xs text-gray-500 p-4 text-center">템플릿이 없습니다.</div>
        )}
      </div>
    </div>
  );
}