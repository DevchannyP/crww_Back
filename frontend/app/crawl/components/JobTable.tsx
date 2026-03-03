"use client";
import type { CrawlJob } from "@/src/models/dto";

function StatusBadge({ status }: { status: string }) {
  const color = status==="SUCCEEDED"?"bg-green-100 text-green-700":status==="FAILED"?"bg-red-100 text-red-700":status==="RUNNING"?"bg-amber-100 text-amber-700":"bg-gray-100 text-gray-700";
  return <span className={`inline-flex rounded-full px-2 py-0.5 text-xs ${color}`}>{status}</span>;
}

export default function JobTable({ items, onOpen }: { items: CrawlJob[]; onOpen: (id: number)=>void }) {
  return (
    <div className="overflow-x-auto">
      <table className="min-w-full text-sm">
        <thead><tr className="border-b bg-gray-50">
          <th className="p-2 text-left">ID</th>
          <th className="p-2 text-left">소스/모델</th>
          <th className="p-2 text-left">쿼리/URL</th>
          <th className="p-2 text-left">상태</th>
          <th className="p-2 text-left">STT</th>
          <th className="p-2 text-right">동작</th>
        </tr></thead>
        <tbody>
          {items.map(j => (
            <tr key={j.id} className="border-b hover:bg-gray-50">
              <td className="p-2">{j.id}</td>
              <td className="p-2">{j.source} / {j.model}</td>
              <td className="p-2 truncate max-w-[240px]">{j.query ?? j.url ?? "-"}</td>
              <td className="p-2"><StatusBadge status={j.status} /></td>
              <td className="p-2">{j.options?.stt?.enabled ? `ON (${j.options?.stt?.engine})` : "OFF"}</td>
              <td className="p-2">
                <div className="flex justify-end">
                  <button className="rounded px-2 py-1 text-xs hover:bg-gray-100" onClick={()=>onOpen(j.id)}>로그</button>
                </div>
              </td>
            </tr>
          ))}
          {items.length===0 && <tr><td colSpan={6} className="p-4 text-center text-gray-500">실행 내역 없음</td></tr>}
        </tbody>
      </table>
    </div>
  );
}