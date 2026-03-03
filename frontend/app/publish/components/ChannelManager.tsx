"use client";
import { useChannels, useAccounts } from "@/hooks/useYouTube";
import { PublishAPI } from "@/lib/yt.endpoints";

export default function ChannelManager({ value, onChange }:{ value?:number; onChange:(v?:number)=>void }){
  const ch = useChannels();
  const acc = useAccounts();
  async function add(){
    const accountId = (acc.data?.[0]?.id) ?? 1;
    await PublishAPI.channels.create({ accountId, title:"New Channel", ytChannelId:"UCxxxx", timezone:"Asia/Seoul" });
    await ch.refetch();
  }
  return (
    <div className="rounded-xl border p-3 text-sm">
      <div className="mb-2 flex items-center justify-between">
        <div className="text-xs font-semibold">채널 선택</div>
        <button className="rounded px-3 py-1.5 text-xs hover:bg-gray-100" onClick={add}>채널 추가</button>
      </div>
      <select className="w-full rounded border p-2 text-xs" value={value ?? ""} onChange={e=>onChange(e.target.value? Number(e.target.value): undefined)}>
        <option value="">(선택)</option>
        {(ch.data ?? []).map((c:any)=> <option key={c.id} value={c.id}>{c.title} ({c.timezone})</option>)}
      </select>
    </div>
  );
}