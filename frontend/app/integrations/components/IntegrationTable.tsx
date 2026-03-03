"use client";
import type { Integration } from "@/models/dto";
import HealthcheckBadge from "./HealthcheckBadge";
import { Button } from "@/components/Button";

function isRecentFail(it: Integration) {
  if ((it.lastStatus ?? "UNKNOWN") !== "FAIL") return false;
  if (!it.lastCheckedAt) return false;
  const t = new Date(it.lastCheckedAt).getTime();
  return Date.now() - t <= 24 * 60 * 60 * 1000;
}
function isExpireSoon(it: Integration) {
  if (!it.expiresAt) return false;
  const d = (new Date(it.expiresAt).getTime() - Date.now()) / (24 * 60 * 60 * 1000);
  return d <= 3;
}

export default function IntegrationTable(props: {
  items: Integration[];
  onSelect: (it: Integration) => void;
  onDelete: (id: number) => void;
  onHealthcheck: (it: Integration) => void;
  onTest: (it: Integration) => void;
}) {
  const { items } = props;
  return (
    <div className="overflow-x-auto">
      <table className="min-w-full text-sm">
        <thead>
          <tr className="border-b bg-gray-50">
            <th className="p-2 text-left">이름</th>
            <th className="p-2 text-left">드라이버</th>
            <th className="p-2 text-left">상태</th>
            <th className="p-2 text-left">만료</th>
            <th className="p-2 text-right">동작</th>
          </tr>
        </thead>
        <tbody>
          {items.map((it) => {
            const rowCls = isRecentFail(it) ? "bg-red-50" : "";
            return (
              <tr key={it.id} className={`border-b hover:bg-gray-50 ${rowCls}`}>
                <td className="p-2">{it.name}</td>
                <td className="p-2">{it.driver}</td>
                <td className="p-2"><HealthcheckBadge status={it.lastStatus ?? "UNKNOWN"} /></td>
                <td className="p-2">
                  {it.expiresAt ? (
                    <span>
                      {new Date(it.expiresAt).toLocaleDateString()}
                      {isExpireSoon(it) && <span className="ml-2 rounded border border-amber-300 bg-amber-50 px-1 py-0.5 text-[10px] text-amber-700">D-3 이내</span>}
                    </span>
                  ) : "-"}
                </td>
                <td className="p-2">
                  <div className="flex justify-end gap-2">
                    <Button variant="ghost" onClick={() => props.onHealthcheck(it)}>헬스체크</Button>
                    <Button variant="ghost" onClick={() => props.onTest(it)}>테스트</Button>
                    <Button variant="ghost" onClick={() => props.onSelect(it)}>편집</Button>
                    <Button variant="ghost" onClick={() => props.onDelete(it.id)}>삭제</Button>
                  </div>
                </td>
              </tr>
            );
          })}
          {items.length === 0 && (
            <tr><td colSpan={5} className="p-4 text-center text-gray-500">등록된 통합이 없습니다.</td></tr>
          )}
        </tbody>
      </table>
    </div>
  );
}