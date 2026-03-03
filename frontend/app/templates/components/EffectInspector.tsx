"use client";
import { useState } from "react";

export default function EffectInspector(){
  const [duration, setDuration] = useState(0.2);
  const [blur, setBlur] = useState(12);
  const [opacity, setOpacity] = useState(100);
  
  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">이펙트 속성</div>
      <div className="grid grid-cols-2 gap-2 text-xs">
        <label className="flex items-center gap-1">
          duration 
          <input 
            type="number" 
            step="0.01" 
            className="w-20 rounded border p-1" 
            value={duration}
            onChange={(e) => setDuration(Number(e.target.value))}
          />
        </label>
        <label className="flex items-center gap-1">
          blur 
          <input 
            type="number" 
            className="w-20 rounded border p-1" 
            value={blur}
            onChange={(e) => setBlur(Number(e.target.value))}
          />
        </label>
        <label className="flex items-center gap-1">
          opacity 
          <input 
            type="range" 
            min="0" 
            max="100" 
            className="w-20" 
            value={opacity}
            onChange={(e) => setOpacity(Number(e.target.value))}
          />
          <span className="w-8 text-right">{opacity}%</span>
        </label>
      </div>
    </div>
  );
}