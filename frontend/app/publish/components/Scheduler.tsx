"use client";
import { useState } from "react";
import { PublishAPI, YTTemplatesAPI } from "@/lib/yt.endpoints";

export default function Scheduler({ channelId, templateId }:{ channelId?:number; templateId?:string }){
  const [dt, setDt] = useState("2025-08-22T09:00:00");
  const [tz, setTz] = useState("Asia/Seoul");
  const [enabled, setEnabled] = useState(true);
  const [notify, setNotify] = useState(false);
  const [finalId, setFinalId] = useState<number>(9301);

  async function queue(){
    if(!channelId || !templateId) { alert("채널/템플릿 선택"); return; }
    const body = {
      templateId, channelId, accountId:101,
      finalIds: [finalId],
      vars: {
        titleMain:"예약 테스트", topic:"UI-07", privacy:"private",
        schedule:{ enabled, channelTimeZone:tz, localDateTime:dt },
        notifySubscribers: notify,
        playlists:["PLxxxA","PLxxxB"],
        localizations:{ en:{ title:"Test (EN)", description:"EN desc" } }
      }
    };
    const res = await PublishAPI.queue(body);
    alert("큐 등록 완료: " + JSON.stringify(res, null, 2));
  }

  async function previewRfc(){
    if(!templateId) return;
    const r = await YTTemplatesAPI.preview(templateId, { vars: {
      titleMain:"RFC", topic:"preview", privacy:"private",
      schedule:{ enabled, channelTimeZone:tz, localDateTime:dt }
    }});
    alert("RFC3339: " + (r as any).render?.status?.publishAt);
  }

  return (
    <div className="rounded-xl border p-3 text-sm">
      <div className="mb-1 text-xs font-semibold">예약 발행 스케줄러</div>
      <div className="grid grid-cols-2 gap-2 text-xs">
        <label className="col-span-2"><input type="checkbox" checked={enabled} onChange={(e)=>setEnabled(e.target.checked)}/> 예약 사용</label>
        <label className="grid gap-1"><span>현지 시각</span><input className="rounded border p-2" value={dt} onChange={(e)=>setDt(e.target.value)}/></label>
        <label className="grid gap-1"><span>채널 타임존</span>
          <select className="rounded border p-2" value={tz} onChange={(e)=>setTz(e.target.value)}>
            <option>Asia/Seoul</option><option>America/Los_Angeles</option><option>Europe/London</option>
          </select></label>
        <label className="col-span-2"><input type="checkbox" checked={notify} onChange={(e)=>setNotify(e.target.checked)}/> notifySubscribers</label>
        <label className="grid gap-1 col-span-2"><span>finalId</span><input className="rounded border p-2" value={String(finalId)} onChange={(e)=>setFinalId(Number(e.target.value)||0)}/></label>
      </div>
      <div className="mt-2 flex gap-2">
        <button className="rounded bg-gray-900 px-3 py-1.5 text-xs text-white" onClick={queue} disabled={!templateId || !channelId}>큐 등록</button>
        <button className="rounded px-3 py-1.5 text-xs hover:bg-gray-100" onClick={previewRfc} disabled={!templateId}>RFC 미리보기</button>
      </div>
    </div>
  );
}