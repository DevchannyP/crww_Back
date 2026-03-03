"use client";
import { useTasks, useQuota } from "@/hooks/useYouTube";
import { PublishAPI } from "@/lib/yt.endpoints";

export default function UploadQueue({ channelId }:{ channelId?:number }){
  const { data, refetch } = useTasks(channelId);
  const quota = useQuota(channelId);

  async function retry(id:number){ await PublishAPI.tasks.retry(id); await refetch(); }
  async function remove_(id:number){ await PublishAPI.tasks.remove(id); await refetch(); }

  return (
    <div className="rounded-xl border p-3 text-sm">
      <div className="mb-1 flex items-center justify-between">
        <div className="text-xs font-semibold">업로드 큐</div>
        {channelId && (
          <div className="text-[11px] text-gray-600">
            동시성: {quota.data?.concurrency ?? 0} / 제한 {quota.data?.concurrencyLimit ?? 0} ·
            일일 쿼터 사용: {quota.data?.quotaUsed ?? 0} / {quota.data?.quotaDaily ?? 10000}
          </div>
        )}
      </div>
      {!channelId ? <div className="text-xs text-gray-500">채널을 선택하세요.</div> :
      <div className="overflow-auto">
        <table className="min-w-full text-xs">
          <thead><tr className="border-b bg-gray-50">
            <th className="p-2 text-left">ID</th><th className="p-2 text-left">finalId</th><th className="p-2 text-left">상태</th>
            <th className="p-2 text-left">단계</th><th className="p-2 text-left">예약시각</th><th className="p-2 text-right">동작</th>
          </tr></thead>
          <tbody>
            {(data ?? []).map((t:any)=>(
              <tr key={t.id} className="border-b">
                <td className="p-2">{t.id}</td>
                <td className="p-2">{t.finalId}</td>
                <td className="p-2">{t.status}</td>
                <td className="p-2">{t.stage}</td>
                <td className="p-2">{t.scheduleAt ?? "-"}</td>
                <td className="p-2">
                  <div className="flex justify-end gap-2">
                    <button className="rounded px-2 py-1 hover:bg-gray-100" onClick={()=>retry(t.id)}>재시도</button>
                    <button className="rounded px-2 py-1 hover:bg-gray-100" onClick={()=>remove_(t.id)}>삭제</button>
                  </div>
                </td>
              </tr>
            ))}
            {(data ?? []).length===0 && <tr><td colSpan={6} className="p-3 text-center text-gray-500">큐가 비었습니다.</td></tr>}
          </tbody>
        </table>
      </div>}
    </div>
  );
}