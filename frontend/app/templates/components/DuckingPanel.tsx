"use client";
import { useState } from "react";

export default function DuckingPanel(){
  const [threshold, setThreshold] = useState(-20);
  const [ratio, setRatio] = useState(6);
  const [attack, setAttack] = useState(20);
  const [release, setRelease] = useState(300);
  
  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">사이드체인 덕킹</div>
      <div className="grid grid-cols-2 gap-2 text-xs">
        <input 
          className="rounded border p-2" 
          placeholder="threshold (dBFS)" 
          value={threshold}
          onChange={(e) => setThreshold(Number(e.target.value))}
        />
        <input 
          className="rounded border p-2" 
          placeholder="ratio" 
          value={ratio}
          onChange={(e) => setRatio(Number(e.target.value))}
        />
        <input 
          className="rounded border p-2" 
          placeholder="attack(ms)" 
          value={attack}
          onChange={(e) => setAttack(Number(e.target.value))}
        />
        <input 
          className="rounded border p-2" 
          placeholder="release(ms)" 
          value={release}
          onChange={(e) => setRelease(Number(e.target.value))}
        />
      </div>
    </div>
  );
}