"use client";
import { useComputeSignals, useIngestSignals, useSignalsBySource, useValidateSignals } from "@/hooks/useScripts";
import { useEffect, useMemo, useState } from "react";

function MiniBar({label, value}:{label:string; value:number}){
  const w = Math.min(100, Math.max(0, Math.round((value+1)*50))); // sentiment -1~1 -> 0~100
  return (
    <div className="mb-1">
      <div className="flex justify-between text-[11px] text-gray-600">
        <span>{label}</span>
        <span>{value.toFixed(2)}</span>
      </div>
      <div className="h-2 w-full rounded bg-gray-200">
        <div className="h-2 rounded bg-gray-700" style={{ width: `${w}%` }} />
      </div>
    </div>
  );
}

export default function CrawlSignalsPanel({ onInject }:{ onInject:(vars:any)=>void }){
  const [source, setSource] = useState("YouTube");
  const ingest = useIngestSignals();
  const comp = useComputeSignals();
  const validate = useValidateSignals();
  const src = useSignalsBySource(source);

  useEffect(()=>{
    if(src.data){
      onInject({
        avgRating: src.data.stats?.avgRating ?? 4.0,
        topAspects: (src.data.aspects ?? []).slice(0,3).map((a:any)=>a.name),
        quotesPositive: src.data.quotes?.positive ?? [],
        quotesNegative: src.data.quotes?.negative ?? [],
        faq: src.data.faq ?? []
      });
    }
  }, [src.data, onInject]);

  const aspects = useMemo(()=> (src.data?.aspects ?? []).slice(0,5), [src.data]);

  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">크롤링 신호</div>
      <div className="mb-2 grid grid-cols-2 gap-2 text-xs">
        <select className="rounded border p-2" value={source} onChange={(e)=>setSource(e.target.value)}>
          {["YouTube","Reddit","X","Web"].map(s=>
            <option key={s} value={s}>{s}</option>
          )}
        </select>
        <button 
          className="rounded bg-gray-900 px-2 py-1 text-xs text-white hover:bg-gray-800 disabled:bg-gray-400" 
          onClick={()=> ingest.mutate({ source })}
          disabled={ingest.isPending}
        >
          {ingest.isPending ? "수집중..." : "샘플 수집"}
        </button>
      </div>

      <div className="mb-2 grid grid-cols-2 gap-2 text-xs">
        <button 
          className="rounded px-2 py-1 hover:bg-gray-100 disabled:bg-gray-100" 
          onClick={()=>comp.mutate({ source })}
          disabled={comp.isPending}
        >
          {comp.isPending ? "계산중..." : "감성/토픽 계산"}
        </button>
        <button 
          className="rounded px-2 py-1 hover:bg-gray-100 disabled:bg-gray-100" 
          onClick={()=>validate.mutate({ source })}
          disabled={validate.isPending}
        >
          {validate.isPending ? "검증중..." : "신호 검증"}
        </button>
      </div>

      <div className="rounded bg-gray-50 p-2 text-xs">
        {src.isLoading ? (
          <div className="text-center text-gray-500">로딩중...</div>
        ) : (
          <>
            <div>표본: {src.data?.stats?.count ?? 0} · 평균★: {src.data?.stats?.avgRating ?? "-"}</div>
            <div className="mt-1">상위 토픽:</div>
            <div className="mt-1">
              {aspects.map((a:any)=> 
                <MiniBar key={a.name} label={a.name} value={a.sentiment}/>
              )}
            </div>
          </>
        )}
      </div>
    </div>
  );
}