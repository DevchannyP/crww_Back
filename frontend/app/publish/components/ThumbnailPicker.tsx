"use client";
import { useRef, useState } from "react";

export default function ThumbnailPicker(){
  const inputRef = useRef<HTMLInputElement>(null);
  const [info, setInfo] = useState<string>("png/jpg, ≤2MB");

  function onPick(e: React.ChangeEvent<HTMLInputElement>){
    const f = e.target.files?.[0];
    if(!f){ setInfo("선택 안됨"); return; }
    const okExt = /\.(png|jpe?g)$/i.test(f.name);
    const okSize = f.size <= 2 * 1024 * 1024;
    setInfo(`${f.name} (${Math.round(f.size/1024)} KB)`);
    if(!okExt || !okSize){
      alert("썸네일은 png/jpg, 2MB 이하여야 합니다.");
      inputRef.current && (inputRef.current.value = "");
    }
  }

  return (
    <div className="rounded-xl border p-3 text-sm">
      <div className="mb-1 text-xs font-semibold">썸네일</div>
      <input ref={inputRef} type="file" accept=".png,.jpg,.jpeg" onChange={onPick} className="text-xs"/>
      <div className="mt-1 text-[11px] text-gray-600">{info}</div>
    </div>
  );
}