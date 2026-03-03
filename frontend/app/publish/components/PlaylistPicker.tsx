"use client";
import { useState } from "react";

export default function PlaylistPicker(){
  const [items, setItems] = useState<string[]>(["PLxxxxxxxx_main","PLxxxxxxxx_series"]);
  function add(){
    const id = prompt("플레이리스트 ID", "PLxxxxxxxx_new"); if(id){ setItems(v=>[...v,id]); }
  }
  function remove(i:number){ setItems(v=>v.filter((_,idx)=>idx!==i)); }
  return (
    <div className="rounded-xl border p-3 text-sm">
      <div className="mb-1 flex items-center justify-between">
        <div className="text-xs font-semibold">플레이리스트</div>
        <button className="rounded px-3 py-1.5 text-xs hover:bg-gray-100" onClick={add}>추가</button>
      </div>
      <ul className="space-y-1">
        {items.map((p,i)=>(
          <li key={i} className="flex items-center justify-between rounded border px-2 py-1 text-xs">
            <span>{p}</span>
            <button className="rounded px-2 py-1 hover:bg-gray-100" onClick={()=>remove(i)}>제거</button>
          </li>
        ))}
      </ul>
    </div>
  );
}