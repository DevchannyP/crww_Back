"use client";
import { useCrawlJobDetail } from "@/hooks/useCrawl";

export default function JobLogDrawer({ jobId, onClose }: { jobId: number|null; onClose: ()=>void }) {
  const detail = useCrawlJobDetail(jobId ?? undefined, { enabled: !!jobId });
  if (!jobId) return null;
  return (
    <div className="fixed inset-0 z-50 flex">
      <div className="h-full w-full flex-1 bg-black/30" onClick={onClose}/>
      <div className="h-full w-[520px] overflow-y-auto bg-white p-4 shadow-xl">
        <header className="mb-2 flex items-center justify-between">
          <h3 className="text-base font-semibold">Job #{jobId} 로그</h3>
          <button onClick={onClose} className="rounded px-2 py-1 text-xs hover:bg-gray-100">닫기</button>
        </header>
        {!detail.data ? <div>불러오는 중...</div> : (
          <div className="space-y-3 text-xs">
            <div className="rounded border p-2">
              <div className="mb-1 font-semibold">요약</div>
              <pre className="whitespace-pre-wrap">{JSON.stringify({
                id: detail.data.id, status: detail.data.status, itemId: detail.data.itemId, sttJobId: detail.data.sttJobId
              }, null, 2)}</pre>
            </div>
            {detail.data["logs"] && (
              <div className="rounded border p-2">
                <div className="mb-1 font-semibold">로그</div>
                <pre className="max-h-[50vh] overflow-auto bg-gray-50 p-2">{Array.isArray(detail.data.logs) ? detail.data.logs.join("\n") : JSON.stringify(detail.data.logs, null, 2)}</pre>
              </div>
            )}
            {detail.data["materials"] && (
              <div className="rounded border p-2">
                <div className="mb-1 font-semibold">Material Pack</div>
                <pre className="overflow-auto bg-gray-50 p-2">{JSON.stringify(detail.data["materials"], null, 2)}</pre>
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
}