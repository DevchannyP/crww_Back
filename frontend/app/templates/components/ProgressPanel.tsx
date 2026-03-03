"use client";

export default function ProgressPanel({ renderId, status }:{ renderId?:number; status?:any }){
  return (
    <div className="rounded-xl border p-2">
      <div className="mb-1 text-sm font-semibold">진행 상태</div>
      <div className="text-xs">Render ID: {renderId ?? "-"}</div>
      <div className="mt-1 text-xs">Status: {status?.status ?? "대기중"}</div>
      
      <div className="mt-2 h-2 w-full rounded bg-gray-200">
        <div 
          className="h-2 rounded bg-blue-600 transition-all duration-300" 
          style={{ width: `${Math.max(0, Math.min(100, status?.progress ?? 0))}%`}} 
        />
      </div>
      
      <div className="mt-1 text-[11px] text-gray-500">
        단계: {status?.stage ?? "-"}
      </div>
      
      {status?.outputPath && (
        <div className="mt-2 text-xs">
          <a 
            href={status.outputPath} 
            className="text-blue-600 underline"
            target="_blank" 
            rel="noopener noreferrer"
          >
            결과 다운로드
          </a>
        </div>
      )}
    </div>
  );
}