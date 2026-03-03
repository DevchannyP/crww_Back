"use client";
import { useState } from "react";

export default function BgmDesigner(){
  const [targetLufs, setTargetLufs] = useState(-14);
  const [fadeIn, setFadeIn] = useState(800);
  const [fadeOut, setFadeOut] = useState(1200);
  const [loop, setLoop] = useState(true);
  
  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">BGM 템플릿</div>
      <div className="grid grid-cols-2 gap-2 text-xs">
        <input 
          className="rounded border p-2" 
          placeholder="target LUFS (-14)" 
          value={targetLufs}
          onChange={(e) => setTargetLufs(Number(e.target.value))}
        />
        <input 
          className="rounded border p-2" 
          placeholder="fadeIn(ms)" 
          value={fadeIn}
          onChange={(e) => setFadeIn(Number(e.target.value))}
        />
        <input 
          className="rounded border p-2" 
          placeholder="fadeOut(ms)" 
          value={fadeOut}
          onChange={(e) => setFadeOut(Number(e.target.value))}
        />
        <label className="flex items-center gap-1">
          <input 
            type="checkbox" 
            checked={loop}
            onChange={(e) => setLoop(e.target.checked)}
          /> 
          loop
        </label>
      </div>
    </div>
  );
}