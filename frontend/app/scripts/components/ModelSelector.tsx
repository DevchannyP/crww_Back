"use client";
export default function ModelSelector({ value, onChange }:{ value:"local"|"selenium"; onChange:(v:"local"|"selenium")=>void }){
  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">모드 선택</div>
      <div className="grid grid-cols-2 gap-1">
        {["local","selenium"].map((m)=>(
          <button key={m} onClick={()=>onChange(m as any)}
            className={`rounded px-2 py-1 text-xs ${value===m?"bg-blue-600 text-white":"hover:bg-gray-100"}`}>
            {m}
          </button>
        ))}
      </div>
      <div className="mt-1 text-[11px] text-gray-500">Local=오프라인/저비용 · Selenium=웹 스튜디오 자동화</div>
    </div>
  );
}