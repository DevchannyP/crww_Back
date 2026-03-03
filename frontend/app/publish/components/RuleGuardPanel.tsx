"use client";
import { useEffect, useState } from "react";
import { YTTemplatesAPI } from "@/lib/yt.endpoints";

export default function RuleGuardPanel({ templateId, channelId }:{ templateId?:string; channelId?:number }){
  const [report, setReport] = useState<any|null>(null);
  useEffect(()=>{ setReport(null); }, [templateId, channelId]);

  async function runGuard(){
    if(!templateId) return;
    const vars = {
      titleMain:"Demo", topic:"Rule Guard", privacy:"private",
      schedule:{ enabled:true, channelTimeZone:"Asia/Seoul", localDateTime:"2025-08-22T09:00:00" },
      notifySubscribers:false, thumbPath:"thumbs/ok.png", captionFiles:[{lang:"ko", name:"Korean", path:"subs/ok.vtt"}],
      playlists:["PLxxxx1"], localizations:{ en:{ title:"Demo (EN)", description:"EN desc" } }
    };
    const res = await YTTemplatesAPI.preview(templateId, { vars });
    setReport((res as any).guard);
  }
  return (
    <div className="rounded-xl border p-3 text-sm">
      <div className="mb-1 text-xs font-semibold">가드 규칙 검증</div>
      <button className="rounded bg-blue-600 px-3 py-1.5 text-xs text-white" onClick={runGuard} disabled={!templateId}>가드 실행</button>
      {report && (
        <pre className="mt-2 whitespace-pre-wrap rounded border bg-gray-50 p-2 text-[11px]">{JSON.stringify(report, null, 2)}</pre>
      )}
    </div>
  );
}