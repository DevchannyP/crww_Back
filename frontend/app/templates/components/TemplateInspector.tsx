"use client";
import type { TemplateDTO } from "@/src/models/dto";

export default function TemplateInspector({ template }:{ template:TemplateDTO|null }){
  if(!template) return (
    <div className="rounded-xl border p-3 text-sm text-gray-500">
      템플릿을 선택하세요.
    </div>
  );

  return (
    <div className="rounded-xl border p-3">
      <div className="mb-1 text-sm font-semibold">템플릿 검사/미리보기</div>
      <div className="grid grid-cols-2 gap-2 text-xs">
        <div className="rounded border bg-gray-50 p-2">
          <div className="font-semibold mb-1">메타데이터</div>
          <pre className="whitespace-pre-wrap text-[10px]">{JSON.stringify({
            id: template.id,
            name: template.name,
            tags: template.tags,
            constraints: template.constraints
          }, null, 2)}</pre>
        </div>
        <div className="rounded border bg-gray-50 p-2">
          <div className="font-semibold mb-1">엔진 매핑</div>
          <pre className="whitespace-pre-wrap text-[10px]">{JSON.stringify(
            template.engineOverrides ?? {}, null, 2
          )}</pre>
        </div>
      </div>
      
      {template.variables && (
        <div className="mt-2 rounded border bg-gray-50 p-2">
          <div className="font-semibold mb-1 text-xs">변수</div>
          <pre className="whitespace-pre-wrap text-[10px]">{JSON.stringify(
            template.variables, null, 2
          )}</pre>
        </div>
      )}
    </div>
  );
}