/* 📄 VideoCardList.tsx (diffKind 배지) */
"use client";
import type { VideoItemDTO } from "@/src/models/dto";

function Badge({ kind }:{ kind?: "added"|"removed"|"changed" }) {
  if(!kind) return null;
  const label = kind==="added"?"+신규": kind==="removed"?"-삭제":"±변경";
  const cls = kind==="added"?"bg-green-100 text-green-700": kind==="removed"?"bg-gray-200 text-gray-600":"bg-blue-100 text-blue-700";
  return <span className={`ml-2 rounded px-2 py-0.5 text-[11px] ${cls}`}>{label}</span>;
}

export default function VideoCardList({ items, selected, onToggle, onOpenDetail }:{
  items: VideoItemDTO[]; selected: number[]; onToggle: (id:number)=>void; onOpenDetail:(id:number)=>void
}) {
  if (!items || items.length===0) return <div className="rounded border bg-gray-50 p-6 text-center text-sm text-gray-500">목록이 비었습니다.</div>;
  return (
    <div className="grid grid-cols-1 gap-3 md:grid-cols-2 xl:grid-cols-3">
      {items.map(v => (
        <article key={v.id} className={`rounded-xl border p-3 ${selected.includes(v.id) ? "ring-2 ring-blue-500" : ""}`}>
          <div className="mb-2 flex items-center justify-between">
            <h3 className="truncate text-sm font-semibold">{v.title ?? ("#" + v.id)} <Badge kind={v.diffKind}/></h3>
            <label className="flex items-center gap-1 text-xs">
              <input aria-label="select" type="checkbox" checked={selected.includes(v.id)} onChange={()=>onToggle(v.id)} />
              선택
            </label>
          </div>
          <div className="mb-2 h-28 w-full rounded bg-gray-100 text-center text-xs leading-[7rem] text-gray-400">썸네일</div>
          <div className="grid grid-cols-2 gap-2 text-xs">
            <span>길이: {Math.round(v.duration ?? 0)}s</span>
            <span>해상도: {v.resolution ?? "-"}</span>
            <span>STT: {v.sttConfidence!=null ? Math.round(v.sttConfidence*100)+"%" : "없음"}</span>
            <span>★ {v.rating ?? 0}</span>
          </div>
          <div className="mt-2 flex items-center justify-end gap-2">
            <button className="rounded px-2 py-1 text-xs hover:bg-gray-100" onClick={()=>onOpenDetail(v.id)}>상세</button>
          </div>
        </article>
      ))}
    </div>
  );
}