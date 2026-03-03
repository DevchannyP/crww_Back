"use client";
import { useState } from "react";
import { useEvidenceList } from "@/hooks/useScripts";

export default function EvidenceCapturePanel(){
  const [runId, setRunId] = useState<string>("");
  const query = useEvidenceList(runId, { enabled: !!runId });

  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">Evidence (Selenium)</div>
      <div className="mb-2 grid grid-cols-[1fr_auto] gap-2 text-xs">
        <input 
          className="rounded border p-2" 
          placeholder="scriptRunId or ttsRunId" 
          value={runId} 
          onChange={(e)=>setRunId(e.target.value)} 
        />
        <button 
          className="rounded px-2 py-1 hover:bg-gray-100 disabled:bg-gray-100" 
          onClick={()=> query.refetch()}
          disabled={query.isFetching}
        >
          {query.isFetching ? "로딩중..." : "새로고침"}
        </button>
      </div>
      <div className="rounded bg-gray-50 p-2 text-xs max-h-24 overflow-y-auto">
        {!runId ? (
          <div className="text-gray-500">Run ID를 입력하세요</div>
        ) : query.isLoading ? (
          <div className="text-gray-500">로딩중...</div>
        ) : ((query.data as any)?.files ?? []).length === 0 ? (
          <div>증거 없음</div>
        ) : (
          <ul className="list-disc pl-4">
            {((query.data as any)?.files ?? []).map((f:string)=>(
              <li key={f} className="mb-1">
                <a 
                  className="underline hover:text-blue-600" 
                  href={`/selenium/evidence/${encodeURIComponent(runId)}/download?name=${encodeURIComponent(f)}`}
                  target="_blank"
                  rel="noopener noreferrer"
                >
                  {f}
                </a>
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  );
}