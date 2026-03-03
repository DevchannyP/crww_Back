"use client";
import { useCreatePresetDaily } from "@/hooks/useCrawl";
import { useForm } from "react-hook-form";

export default function SchedulePanel() {
  const { register, handleSubmit } = useForm({ defaultValues: { hour: 3, minute: 0, includeStt: true } });
  const preset = useCreatePresetDaily();
  return (
    <form
      className="rounded-2xl border p-3 text-sm"
      onSubmit={handleSubmit(async (v:any) => {
        await preset.mutateAsync({ hour: Number(v.hour), minute: Number(v.minute), includeStt: !!v.includeStt });
        alert("매일 크롤링 스케줄을 저장했습니다.");
      })}
    >
      <div className="mb-2 font-semibold">원클릭 스케줄 (매일)</div>
      <div className="grid grid-cols-3 gap-2">
        <div><label className="block text-xs text-gray-600">시</label><input type="number" className="w-full rounded border p-2" {...register("hour")} /></div>
        <div><label className="block text-xs text-gray-600">분</label><input type="number" className="w-full rounded border p-2" {...register("minute")} /></div>
        <label className="mt-5 flex items-center gap-2 text-xs"><input type="checkbox" {...register("includeStt")} />STT 포함</label>
      </div>
      <div className="mt-2">
        <button className="rounded bg-brand px-3 py-1.5 text-white">저장</button>
      </div>
    </form>
  );
}