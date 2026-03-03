"use client";
import { useAccounts } from "@/hooks/useYouTube";
import { PublishAPI } from "@/lib/yt.endpoints";

export default function AccountManager(){
  const { data, refetch, isLoading } = useAccounts();
  async function add(){
    await PublishAPI.accounts.create({ name:"New Account", type:"oauth" });
    await refetch();
  }
  return (
    <div className="rounded-xl border p-3 text-sm">
      <div className="mb-2 flex items-center justify-between">
        <div className="text-xs font-semibold">계정 관리</div>
        <button className="rounded bg-gray-900 px-3 py-1.5 text-xs text-white" onClick={add}>추가</button>
      </div>
      {isLoading ? <div className="text-xs text-gray-500">불러오는 중…</div> :
        <ul className="space-y-1">
          {(data ?? []).map((a:any)=>(
            <li key={a.id} className="flex items-center justify-between rounded border px-2 py-1">
              <span>{a.name} <span className="text-[11px] text-gray-500">({a.type})</span></span>
              <span className="text-[11px]">{a.status}</span>
            </li>
          ))}
        </ul>}
    </div>
  );
}