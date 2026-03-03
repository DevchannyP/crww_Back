"use client";
import { useEffect, useMemo, useState } from "react";
import { useChannels } from "@/hooks/useYouTube";
import { PublishAPI } from "@/lib/yt.endpoints";

export default function PresetEditor({ channelId }:{ channelId?:number }){
  const { data, refetch } = useChannels();
  const channel = useMemo(()=> (data ?? []).find((c:any)=> c.id===channelId), [data, channelId]);
  const [raw, setRaw] = useState<string>("");

  useEffect(()=>{ setRaw(channel?.presetJson ?? ""); }, [channelId, channel?.presetJson]);

  async function save(){
    if(!channelId) return;
    await PublishAPI.channels.updatePreset(channelId, { presetJson: raw });
    await refetch();
    alert("프리셋 저장 완료");
  }

  return (
    <div className="rounded-xl border p-3 text-sm">
      <div className="mb-1 flex items-center justify-between">
        <div className="text-xs font-semibold">채널 프리셋</div>
        <button className="rounded px-3 py-1.5 text-xs hover:bg-gray-100" onClick={save} disabled={!channelId}>저장</button>
      </div>
      <textarea className="min-h-[120px] w-full rounded border p-2 font-mono text-xs"
        placeholder='{"defaultPrivacy":"private"}'
        value={raw} onChange={(e)=>setRaw(e.target.value)} disabled={!channelId}/>
    </div>
  );
}