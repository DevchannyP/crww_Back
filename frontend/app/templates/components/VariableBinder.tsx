"use client";

export default function VariableBinder({ value, onChange }:{ 
  value:any; 
  onChange:(v:any)=>void 
}){
  return (
    <div className="rounded-xl border p-2 text-sm">
      <div className="mb-1 text-xs font-semibold">변수 바인딩</div>
      <div className="grid grid-cols-2 gap-2 text-xs">
        <input 
          className="rounded border p-2" 
          placeholder="title" 
          value={value.title ?? ""} 
          onChange={(e)=>onChange({...value, title:e.target.value})}
        />
        <input 
          className="rounded border p-2" 
          placeholder="subtitle" 
          value={value.subtitle ?? ""} 
          onChange={(e)=>onChange({...value, subtitle:e.target.value})}
        />
      </div>
      
      <div className="mt-2 grid grid-cols-1 gap-2 text-xs">
        <input 
          className="rounded border p-2" 
          placeholder="author" 
          value={value.author ?? ""} 
          onChange={(e)=>onChange({...value, author:e.target.value})}
        />
        <input 
          className="rounded border p-2" 
          placeholder="description" 
          value={value.description ?? ""} 
          onChange={(e)=>onChange({...value, description:e.target.value})}
        />
      </div>
    </div>
  );
}