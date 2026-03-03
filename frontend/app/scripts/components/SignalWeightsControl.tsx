"use client";

export default function SignalWeightsControl({ value, onChange }: {
  value: any;
  onChange: (weights: any) => void;
}) {
  const handleWeightChange = (key: string, val: number) => {
    onChange({ ...value, [key]: val });
  };

  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-2 text-xs font-semibold">신호 가중치</div>
      
      <div className="space-y-2">
        <div className="flex items-center justify-between">
          <span className="text-xs">긍정 신호</span>
          <div className="flex items-center gap-2">
            <input
              type="range"
              min="0"
              max="1"
              step="0.1"
              value={value.pos || 0.5}
              onChange={(e) => handleWeightChange('pos', Number(e.target.value))}
              className="w-16"
            />
            <span className="text-xs w-8">{(value.pos || 0.5).toFixed(1)}</span>
          </div>
        </div>
        
        <div className="flex items-center justify-between">
          <span className="text-xs">부정 신호</span>
          <div className="flex items-center gap-2">
            <input
              type="range"
              min="0"
              max="1"
              step="0.1"
              value={value.neg || 0.5}
              onChange={(e) => handleWeightChange('neg', Number(e.target.value))}
              className="w-16"
            />
            <span className="text-xs w-8">{(value.neg || 0.5).toFixed(1)}</span>
          </div>
        </div>
        
        <div className="flex items-center justify-between">
          <span className="text-xs">FAQ 가중치</span>
          <div className="flex items-center gap-2">
            <input
              type="range"
              min="0"
              max="1"
              step="0.1"
              value={value.faq || 0.5}
              onChange={(e) => handleWeightChange('faq', Number(e.target.value))}
              className="w-16"
            />
            <span className="text-xs w-8">{(value.faq || 0.5).toFixed(1)}</span>
          </div>
        </div>
        
        <div className="flex items-center justify-between">
          <span className="text-xs">플랫폼</span>
          <div className="flex items-center gap-2">
            <input
              type="range"
              min="0"
              max="2"
              step="0.1"
              value={value.platform || 1.0}
              onChange={(e) => handleWeightChange('platform', Number(e.target.value))}
              className="w-16"
            />
            <span className="text-xs w-8">{(value.platform || 1.0).toFixed(1)}</span>
          </div>
        </div>
      </div>
      
      <div className="mt-2 text-[11px] text-gray-500">
        가중치로 신호 영향도를 조절합니다
      </div>
    </div>
  );
}