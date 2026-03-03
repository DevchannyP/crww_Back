"use client";

export default function RenderControls({ 
  engine, onEngine, profile, onProfile, mode, onMode, onPreview, onFinal, isLoading 
}:{
  engine:"auto"|"ffmpeg"|"resolve"; 
  onEngine:(v:"auto"|"ffmpeg"|"resolve")=>void; 
  profile:string; 
  onProfile:(v:string)=>void; 
  mode:"preview"|"final"; 
  onMode:(v:"preview"|"final")=>void;
  onPreview: ()=>void; 
  onFinal: ()=>void;
  isLoading?: boolean;
}){
  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">렌더 컨트롤</div>
      <div className="grid grid-cols-2 gap-2 text-xs">
        <select 
          className="rounded border p-2" 
          value={engine} 
          onChange={(e)=>onEngine(e.target.value as any)}
        >
          <option value="auto">auto</option>
          <option value="ffmpeg">ffmpeg</option>
          <option value="resolve">resolve</option>
        </select>
        <input 
          className="rounded border p-2" 
          value={profile} 
          onChange={(e)=>onProfile(e.target.value)} 
          placeholder="Profile (YouTube_4K)" 
        />
        <select 
          className="rounded border p-2" 
          value={mode} 
          onChange={(e)=>onMode(e.target.value as any)}
        >
          <option value="preview">preview</option>
          <option value="final">final</option>
        </select>
      </div>
      <div className="mt-2 flex gap-2">
        <button 
          className="rounded bg-gray-900 px-3 py-1.5 text-xs text-white hover:bg-gray-800 disabled:bg-gray-400" 
          onClick={onPreview}
          disabled={isLoading}
        >
          {isLoading ? "처리중..." : "프리뷰"}
        </button>
        <button 
          className="rounded px-3 py-1.5 text-xs hover:bg-gray-100 disabled:bg-gray-100" 
          onClick={onFinal}
          disabled={isLoading}
        >
          {isLoading ? "처리중..." : "전체 렌더"}
        </button>
      </div>
    </div>
  );
}