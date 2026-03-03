"use client";
import type { DriverSchema, Integration } from "@/models/dto";
import { useForm } from "react-hook-form";
import { Button } from "@/components/Button";
import { useState, useEffect } from "react";
import { localTokenMode, useTokenStore } from "@/store/tokenStore";

export default function IntegrationForm({
  schema,
  value,
  onSubmit
}: {
  schema: DriverSchema;
  value?: Partial<Integration>;
  onSubmit: (v: Partial<Integration>) => void | Promise<void>;
}) {
  const { register, handleSubmit, setValue } = useForm<Partial<Integration>>({ values: value ?? { active: true } });
  const [scopesText, setScopesText] = useState<string>((value?.scopes ?? []).join(","));
  const tokens = useTokenStore();
  const localOnly = localTokenMode();
  const tokenKey = (value?.name ?? (value?.id ? String(value?.id) : "new"));

  // 로컬 모드일 때 기존 저장된 토큰 노출(마스킹 필드에 preload)
  useEffect(() => {
    if (localOnly) {
      const tk = tokens.get(tokenKey);
      if (tk?.token) setValue("token", tk.token);
      if (tk?.refreshToken) setValue("refreshToken", tk.refreshToken);
    }
  }, [localOnly, tokenKey, tokens, setValue]);

  return (
    <form
      className="space-y-3"
      onSubmit={handleSubmit(async (v) => {
        v.scopes = scopesText ? scopesText.split(",").map((s) => s.trim()).filter(Boolean) : [];
        await onSubmit({ ...v });
      })}
    >
      <div className="grid grid-cols-2 gap-3">
        <div>
          <label className="block text-xs text-gray-500">별칭</label>
          <input className="w-full rounded border p-2" placeholder="my-reddit" {...register("name", { required: true })} />
        </div>
        <div className="flex items-end gap-2">
          <div>
            <label className="block text-xs text-gray-500">활성</label>
            <input type="checkbox" className="h-5 w-5" defaultChecked={value?.active ?? true} {...register("active")} />
          </div>
        </div>
      </div>

      <div>
        <label className="block text-xs text-gray-500">엔드포인트</label>
        <input className="w-full rounded border p-2" placeholder={schema.auth.apiBase ?? "https://api.example.com"} {...register("endpoint")} />
      </div>

      {schema.fields.map((f) => (
        <div key={f.key}>
          <label className="block text-xs text-gray-500">{f.label}{f.required ? " *" : ""}</label>
          {f.type !== "password" ? (
            <input className="w-full rounded border p-2" placeholder={f.default ?? ""} {...register(f.key as any, { required: f.required })} />
          ) : (
            <SensitiveInput name={f.key as any} placeholder="********" />
          )}
          {f.help && <p className="mt-1 text-xs text-gray-400">{f.help}</p>}
        </div>
      ))}

      <div className="grid grid-cols-2 gap-3">
        <div>
          <label className="block text-xs text-gray-500">토큰</label>
          <SensitiveInput name="token" placeholder="********" />
        </div>
        <div>
          <label className="block text-xs text-gray-500">리프레시 토큰</label>
          <SensitiveInput name="refreshToken" placeholder="********" />
        </div>
      </div>

      <div>
        <label className="block text-xs text-gray-500">스코프(쉼표 구분)</label>
        <input className="w-full rounded border p-2" value={scopesText} onChange={(e) => setScopesText(e.target.value)} placeholder={(schema.auth.scopesPreset ?? []).join(",")} />
      </div>

      <div className="rounded border border-amber-300 bg-amber-50 p-2 text-xs text-amber-800">
        {localOnly ? "현재 모드: 로컬 토큰 저장(서버 전송 안함). 헬스/테스트 시 X-Token 헤더로 BE에 전달됩니다." : "현재 모드: 서버 저장. 민감정보 노출에 유의하세요."}
      </div>

      <div className="flex gap-2">
        <Button type="submit">저장</Button>
      </div>
    </form>
  );
}

function SensitiveInput({ name, placeholder }: { name: string; placeholder?: string }) {
  const [visible, setVisible] = useState(false);
  const [counter, setCounter] = useState(0);
  useEffect(() => {
    let timer: any;
    if (visible) {
      setCounter(30);
      timer = setInterval(() => {
        setCounter((c) => {
          if (c <= 1) { setVisible(false); return 0; }
          return c - 1;
        });
      }, 1000);
    }
    return () => { if (timer) clearInterval(timer); };
  }, [visible]);

  return (
    <div className="flex items-center gap-2">
      <input name={name} type={visible ? "text" : "password"} className="w-full rounded border p-2" placeholder={placeholder} aria-label={name} />
      <button
        type="button"
        className="text-xs underline"
        onClick={() => setVisible((v) => !v)}
        aria-pressed={visible}
        aria-live="polite"
      >
        {visible ? `숨기기(${counter}s)` : "보기(30s)"}
      </button>
    </div>
  );
}