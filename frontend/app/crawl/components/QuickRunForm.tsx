"use client";
import { useForm } from "react-hook-form";
import { useCreateCrawlJob, useCrawlModels, useSttEngines } from "@/hooks/useCrawl";
import type { CrawlJob } from "@/src/models/dto";
import { useMemo } from "react";

type FormV = Partial<CrawlJob> & { sttEnabled?: boolean };

export default function QuickRunForm() {
  const { register, handleSubmit, watch } = useForm<FormV>({ defaultValues: {
    source: "youtube", model: "official-api", options: { rps: 2, concurrency: 2, collect: { comments: true, reviews: false, maxDepth: 2, sample: 200 } }
  } as any});
  const create = useCreateCrawlJob();
  const models = useCrawlModels();
  const sttEngines = useSttEngines();
  const source = watch("source");
  const sourceModels = useMemo(() => (models.data?.data ?? []).filter((m: any) => m.sources?.includes(String(source))), [models.data, source]);

  return (
    <form
      className="space-y-3"
      onSubmit={handleSubmit(async (v) => {
        const payload: Partial<CrawlJob> = {
          source: v.source!, model: v.model!, url: v.url, query: v.query, folder: v.folder,
          options: {
            rps: v.options?.rps, concurrency: v.options?.concurrency,
            collect: v.options?.collect,
            stt: v.sttEnabled ? { enabled: true, engine: (v.options as any)?.stt?.engine ?? "whisper-local", lang: (v.options as any)?.stt?.lang ?? "ko", outputFormat: (v.options as any)?.stt?.outputFormat ?? "json" } : { enabled: false }
          }
        };
        await create.mutateAsync(payload);
      })}
    >
      <div className="grid grid-cols-2 gap-3">
        <div>
          <label className="block text-xs text-gray-600">소스</label>
          <select className="w-full rounded border p-2" {...register("source" as any, { required: true })}>
            <option value="youtube">YouTube</option><option value="tiktok">TikTok</option>
            <option value="reddit">Reddit</option><option value="x">X(Twitter)</option>
            <option value="web-embed">웹 임베드</option>
          </select>
        </div>
        <div>
          <label className="block text-xs text-gray-600">모델</label>
          <select className="w-full rounded border p-2" {...register("model" as any, { required: true })}>
            {sourceModels.map((m: any) => <option key={m.id} value={m.id}>{m.label}</option>)}
          </select>
        </div>
      </div>

      <div className="grid grid-cols-2 gap-3">
        <div>
          <label className="block text-xs text-gray-600">URL</label>
          <input className="w-full rounded border p-2" placeholder="https://..." {...register("url")} />
        </div>
        <div>
          <label className="block text-xs text-gray-600">검색 쿼리</label>
          <input className="w-full rounded border p-2" placeholder="AI news" {...register("query")} />
        </div>
      </div>

      <div className="grid grid-cols-3 gap-3">
        <div>
          <label className="block text-xs text-gray-600">폴더</label>
          <input className="w-full rounded border p-2" placeholder="/library/ai-news" {...register("folder")} />
        </div>
        <div>
          <label className="block text-xs text-gray-600">RPS</label>
          <input type="number" className="w-full rounded border p-2" defaultValue={2} {...register("options.rps" as any)} />
        </div>
        <div>
          <label className="block text-xs text-gray-600">동시성</label>
          <input type="number" className="w-full rounded border p-2" defaultValue={2} {...register("options.concurrency" as any)} />
        </div>
      </div>

      <fieldset className="rounded border p-3">
        <legend className="px-1 text-xs text-gray-600">수집 옵션</legend>
        <div className="grid grid-cols-4 gap-3">
          <label className="flex items-center gap-2 text-sm"><input type="checkbox" defaultChecked {...register("options.collect.comments" as any)} />댓글</label>
          <label className="flex items-center gap-2 text-sm"><input type="checkbox" {...register("options.collect.reviews" as any)} />리뷰</label>
          <div><label className="block text-xs text-gray-600">깊이</label><input type="number" className="w-full rounded border p-2" defaultValue={2} {...register("options.collect.maxDepth" as any)} /></div>
          <div><label className="block text-xs text-gray-600">샘플수</label><input type="number" className="w-full rounded border p-2" defaultValue={200} {...register("options.collect.sample" as any)} /></div>
        </div>
      </fieldset>

      <fieldset className="rounded border p-3">
        <legend className="px-1 text-xs text-gray-600">STT 연계</legend>
        <label className="mb-2 flex items-center gap-2 text-sm"><input type="checkbox" {...register("sttEnabled")} />크롤 완료 후 STT 실행</label>
        <div className="grid grid-cols-3 gap-3">
          <div>
            <label className="block text-xs text-gray-600">엔진</label>
            <select className="w-full rounded border p-2" {...register("options.stt.engine" as any)}>
              {(sttEngines.data?.data ?? []).map((e: any) => <option key={e} value={e}>{e}</option>)}
            </select>
          </div>
          <div><label className="block text-xs text-gray-600">언어</label><input className="w-full rounded border p-2" defaultValue="ko" {...register("options.stt.lang" as any)} /></div>
          <div>
            <label className="block text-xs text-gray-600">출력</label>
            <select className="w-full rounded border p-2" {...register("options.stt.outputFormat" as any)} defaultValue="json">
              <option value="json">JSON</option><option value="srt">SRT</option><option value="vtt">VTT</option>
            </select>
          </div>
        </div>
      </fieldset>

      <div className="flex gap-2">
        <button className="rounded bg-brand px-4 py-2 text-sm font-semibold text-white hover:bg-brand/90" type="submit">실행</button>
        <span className="text-xs text-gray-500">※ 공식 API 우선, 약관 준수</span>
      </div>
    </form>
  );
}