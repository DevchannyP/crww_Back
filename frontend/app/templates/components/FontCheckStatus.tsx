"use client";

export default function FontCheckStatus({ data }:{ data?:any }){
  const items = data?.fonts ?? [];
  
  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">로컬 폰트 점검</div>
      <div className="grid grid-cols-1 gap-1 text-xs max-h-20 overflow-y-auto">
        {items.map((f:any)=>(
          <div 
            key={f.name} 
            className={`rounded px-2 py-1 ${
              f.ok ? "bg-green-50 text-green-700" : "bg-yellow-50 text-yellow-700"
            }`}
          >
            {f.name} · {f.ok ? "OK" : `대체=${f.fallback}`}
          </div>
        ))}
        {items.length===0 && (
          <div className="text-xs text-gray-500 p-2 text-center">
            스캔 결과 없음 (목업)
          </div>
        )}
      </div>
    </div>
  );
}