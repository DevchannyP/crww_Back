"use client";
import { useState, useEffect } from "react";
import { YTTemplatesAPI } from "@/lib/yt.endpoints";
import { useTemplates } from "@/hooks/useYouTube";

export default function TemplateStudio({ value, onChange }:{ value?:string; onChange:(id?:string)=>void }){
  const listQ = useTemplates();
  const [doc, setDoc] = useState<string>("");
  const [schema, setSchema] = useState<any|undefined>(undefined);

  useEffect(()=>{
    if(value){
      YTTemplatesAPI.get(value).then((t:any)=> {
        setDoc(t.document?.raw ?? "");
        setSchema(t.schema ?? undefined);
      });
    } else { setDoc(""); setSchema(undefined); }
  }, [value]);

  async function saveNew(){
    const id = prompt("새 템플릿 ID", "yt-upload-default-v3");
    if(!id) return;
    await YTTemplatesAPI.create({ id, version:"1.0.0", document:{ format:"yaml", raw: doc }, schema });
    onChange(id);
  }
  async function release(){
    if(!value) return;
    await YTTemplatesAPI.release(value);
    alert("릴리즈 완료");
  }
  async function preview(){
    if(!value) return;
    const vars:any = {
      titleMain:"Demo", topic:"예약 업로드", privacy:"private",
      schedule:{ enabled:true, channelTimeZone:"Asia/Seoul", localDateTime:"2025-08-22T09:00:00" },
      notifySubscribers:false,
      thumbPath:"thumbs/ok.png",
      captionFiles:[{lang:"ko", name:"Korean", path:"subs/ok.vtt"}],
      playlists:["PLxxxx1","PLxxxx2"],
      localizations: { en: { title:"Demo (EN)", description:"English desc" } }
    };
    const res = await YTTemplatesAPI.preview(value, { vars });
    alert("가드 결과:\n" + JSON.stringify((res as any).guard, null, 2));
  }

  function setSchemaJson(){
    const raw = prompt("JSON Schema 입력 (객체 형태)", JSON.stringify(schema ?? { type:"object", required:["titleMain","topic","privacy"] }, null, 2));
    if(!raw) return;
    try{ setSchema(JSON.parse(raw)); }catch{ alert("JSON 파싱 오류"); }
  }

  return (
    <div className="rounded-2xl border p-3 text-sm">
      <div className="mb-1 flex items-center justify-between">
        <div className="text-xs font-semibold">템플릿 스튜디오</div>
        <div className="flex items-center gap-2">
          <select className="rounded border px-2 py-1 text-xs" value={value ?? ""} onChange={e=>onChange(e.target.value || undefined)}>
            <option value="">(선택)</option>
            {(listQ.data ?? []).map((t:any)=> <option key={t.id} value={t.id}>{t.id} v{t.version}</option>)}
          </select>
          <button className="rounded px-3 py-1.5 text-xs hover:bg-gray-100" onClick={setSchemaJson}>스키마</button>
        </div>
      </div>
      <textarea className="min-h-[220px] w-full rounded border p-2 font-mono text-xs"
        placeholder="# YAML 템플릿" value={doc} onChange={e=>setDoc(e.target.value)}/>
      <div className="mt-2 flex gap-2">
        <button className="rounded bg-gray-900 px-3 py-1.5 text-xs text-white" onClick={saveNew}>저장/등록</button>
        <button className="rounded px-3 py-1.5 text-xs hover:bg-gray-100" onClick={release} disabled={!value}>릴리즈</button>
        <button className="rounded px-3 py-1.5 text-xs hover:bg-gray-100" onClick={preview} disabled={!value}>프리뷰/가드</button>
      </div>
    </div>
  );
}