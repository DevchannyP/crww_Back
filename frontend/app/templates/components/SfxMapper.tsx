"use client";
import { useState } from "react";

export default function SfxMapper(){
  const [trigger, setTrigger] = useState("onCut(tag=whip)");
  const [asset, setAsset] = useState("whoosh_fast");
  
  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">SFX 매핑</div>
      <div className="grid grid-cols-1 gap-2 text-xs">
        <div className="flex flex-col gap-1">
          <label>trigger:</label>
          <input 
            className="rounded border p-1 text-xs" 
            value={trigger}
            onChange={(e) => setTrigger(e.target.value)}
          />
        </div>
        <div className="flex flex-col gap-1">
          <label>asset:</label>
          <input 
            className="rounded border p-1 text-xs" 
            value={asset}
            onChange={(e) => setAsset(e.target.value)}
          />
        </div>
      </div>
    </div>
  );
}