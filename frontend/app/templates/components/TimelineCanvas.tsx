"use client";

export default function TimelineCanvas(){
  return (
    <div className="rounded-xl border p-2">
      <div className="mb-1 text-sm font-semibold">타임라인</div>
      <div className="h-24 rounded border bg-[repeating-linear-gradient(90deg,#f5f5f5,_#f5f5f5_8px,_#eee_8px,_#eee_16px)] relative">
        {/* Mock timeline markers */}
        <div className="absolute top-2 left-4 w-2 h-2 bg-red-400 rounded-full"></div>
        <div className="absolute top-2 left-16 w-2 h-2 bg-blue-400 rounded-full"></div>
        <div className="absolute top-2 left-32 w-2 h-2 bg-green-400 rounded-full"></div>
        
        {/* Mock effect blocks */}
        <div className="absolute bottom-2 left-8 w-16 h-4 bg-purple-200 rounded text-center text-[10px] leading-4">
          FX1
        </div>
        <div className="absolute bottom-2 left-28 w-20 h-4 bg-orange-200 rounded text-center text-[10px] leading-4">
          Transition
        </div>
      </div>
      <div className="mt-1 text-[11px] text-gray-500">
        컷/자막/비트 마커 & 이펙트 블록 (목업)
      </div>
    </div>
  );
}