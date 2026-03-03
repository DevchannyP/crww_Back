"use client";
import { useState } from "react";

export default function AudioPostProcessPanel(){
  const [iLufs, setILufs] = useState(-16);
  const [vad, setVad] = useState(true);

  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">오디오 후처리</div>
      <div className="grid grid-cols-2 gap-2 text-xs">
        <label className="flex items-center gap-2">
          <input 
            type="checkbox" 
            checked={vad} 
            onChange={(e)=>setVad(e.target.checked)} 
          />
          VAD(무음트림)
        </label>
        <div className="flex items-center gap-1">
          <span>iLUFS:</span>
          <input 
            type="number" 
            className="w-16 rounded border p-1 text-xs" 
            value={iLufs} 
            onChange={(e)=>setILufs(Number(e.target.value))}
          />
        </div>
      </div>
      <div className="mt-1 text-[11px] text-gray-500">
        정렬은 TTS 실행 후 자동 처리됩니다.
      </div>
    </div>
  );
}