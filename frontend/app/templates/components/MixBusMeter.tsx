"use client";

export default function MixBusMeter({ status }:{ status?: any }){
  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">믹스 버스 미터</div>
      <div className="grid grid-cols-2 gap-2 text-xs">
        <div className="rounded bg-gray-50 p-2 text-center">
          <div className="text-[10px] text-gray-500">LUFS</div>
          <div className="font-mono">{status?.lufs ?? "-"}</div>
        </div>
        <div className="rounded bg-gray-50 p-2 text-center">
          <div className="text-[10px] text-gray-500">TP</div>
          <div className="font-mono">{status?.tp ?? "-"}</div>
        </div>
      </div>
      
      {/* Visual meter */}
      <div className="mt-2 flex gap-1">
        {Array.from({length: 10}).map((_, i) => (
          <div 
            key={i}
            className={`h-3 w-2 rounded-sm ${
              (status?.lufs ?? -60) > -60 + (i * 5) 
                ? i > 7 ? "bg-red-400" : i > 5 ? "bg-yellow-400" : "bg-green-400"
                : "bg-gray-200"
            }`}
          />
        ))}
      </div>
    </div>
  );
}