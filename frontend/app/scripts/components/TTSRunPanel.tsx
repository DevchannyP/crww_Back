"use client";
import { useState } from "react";
import { useRunTtsLocal, useRunTtsSelenium, usePostprocess, useAlign } from "@/hooks/useScripts";

export default function TTSRunPanel({ scriptRunId }:{ scriptRunId?:number }){
  const [mode, setMode] = useState<"local"|"selenium">("local");
  const [engine, setEngine] = useState("xtts-v2");
  const [voiceId, setVoiceId] = useState("ko-female-soft-01");
  const [speed, setSpeed] = useState(1.05);
  const [pitch, setPitch] = useState(-2);
  const [ssml, setSsml] = useState(`<speak><prosody rate="fast" pitch="-2st">안녕하세요</prosody></speak>`);
  const runLocal = useRunTtsLocal();
  const runSel = useRunTtsSelenium();
  const pp = usePostprocess();
  const align = useAlign();

  async function onRun(){
    if(!scriptRunId){ alert("먼저 대본을 생성하세요."); return; }
    try {
      const payload = { scriptRunId, engine, voiceId, ssml, params:{ lang:"ko-KR", speed, pitchSt:pitch } };
      const res = mode==="local" ? await runLocal.mutateAsync(payload) : await runSel.mutateAsync(payload);
      await pp.mutateAsync({ ttsRunId: res.id, postprocess:{ vad:{type:"webrtc"}, loudnorm:{ iLufs:-16, pass:"2-pass" } }});
      await align.mutateAsync({ ttsRunId: res.id, alignment:{ engine:"aeneas", generateSrt:true }});
      alert("TTS/후처리/정렬 완료");
    } catch(e:any){
      alert("TTS 실패: " + (e?.message ?? e));
    }
  }

  const isLoading = runLocal.isPending || runSel.isPending || pp.isPending || align.isPending;

  return (
    <div className="rounded-2xl border p-3">
      <div className="mb-2 text-sm font-semibold">TTS 합성</div>
      <div className="mb-2 grid grid-cols-2 gap-2 text-xs">
        <select className="rounded border p-2" value={mode} onChange={(e)=>setMode(e.target.value as any)}>
          <option value="local">local</option>
          <option value="selenium">selenium</option>
        </select>
        <select className="rounded border p-2" value={engine} onChange={(e)=>setEngine(e.target.value)}>
          <option value="xtts-v2">xtts-v2</option>
          <option value="piper">piper</option>
          <option value="bark">bark</option>
        </select>
        <input 
          className="rounded border p-2" 
          placeholder="Voice ID"
          value={voiceId} 
          onChange={(e)=>setVoiceId(e.target.value)}
        />
        <input 
          type="number" 
          step="0.01" 
          className="rounded border p-2" 
          placeholder="Speed"
          value={speed} 
          onChange={(e)=>setSpeed(Number(e.target.value))}
        />
        <input 
          type="number" 
          className="rounded border p-2" 
          placeholder="Pitch"
          value={pitch} 
          onChange={(e)=>setPitch(Number(e.target.value))}
        />
      </div>
      <textarea 
        className="h-28 w-full rounded border p-2 font-mono text-xs" 
        placeholder="SSML 입력"
        value={ssml} 
        onChange={(e)=>setSsml(e.target.value)} 
      />
      <div className="mt-2 text-right">
        <button 
          className="rounded bg-blue-600 px-3 py-1.5 text-sm text-white hover:bg-blue-700 disabled:bg-gray-400" 
          onClick={onRun}
          disabled={isLoading || !scriptRunId}
        >
          {isLoading ? "처리중..." : "합성 실행"}
        </button>
      </div>
    </div>
  );
}