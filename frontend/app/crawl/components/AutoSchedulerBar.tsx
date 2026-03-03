"use client";
import { useState } from "react";
export default function AutoSchedulerBar() {
  const [on, setOn] = useState(true);
  return (
    <div className="flex items-center justify-between rounded-xl border bg-gray-50 p-3">
      <div className="text-xs">자동 스케줄러 데몬: <b>{on ? "ON" : "OFF"}</b> (서버 스케줄러가 분 단위로 점검)</div>
      <button className="rounded px-3 py-1 text-xs hover:bg-gray-100" onClick={()=>setOn(!on)}>토글</button>
    </div>
  );
}