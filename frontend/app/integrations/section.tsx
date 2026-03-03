"use client";
import { useMemo, useState } from "react";
import { useIntegrationList, useCreateIntegration, useUpdateIntegration, useRemoveIntegration, useRunHealthcheck, useRunTestCall } from "@/hooks/useIntegrations";
import IntegrationTable from "@/app/integrations/components/IntegrationTable";
import IntegrationForm from "@/app/integrations/components/IntegrationForm";
import ImportExportControls from "@/app/integrations/components/ImportExportControls";
import DriverPicker from "@/app/integrations/components/DriverPicker";
import { DRIVER_CATALOG } from "@/lib/drivers/catalog";
import type { DriverSchema, Integration } from "@/models/dto";
import { Button } from "@/components/Button";

export default function Section() {
  const [selected, setSelected] = useState<Integration | null>(null);
  const [schema, setSchema] = useState<DriverSchema | null>(DRIVER_CATALOG[0]);
  const list = useIntegrationList();
  const create = useCreateIntegration();
  const update = useUpdateIntegration();
  const remove = useRemoveIntegration();
  const hc = useRunHealthcheck();
  const test = useRunTestCall();
  const items = useMemo(() => list.data ?? [], [list.data]);

  const onSubmit = async (data: Partial<Integration> & { metadata?: Record<string, any> }) => {
    if (selected) await update.mutateAsync({ id: selected.id, patch: data });
    else await create.mutateAsync(data);
    setSelected(null);
  };

  return (
    <main className="grid grid-cols-1 gap-6 lg:grid-cols-2">
      <section className="rounded-2xl border p-4">
        <header className="mb-3 flex items-center justify-between">
          <h2 className="text-lg font-semibold">통합 목록</h2>
          <div className="flex gap-2">
            <Button onClick={() => setSelected(null)}>새로 만들기</Button>
          </div>
        </header>
        <IntegrationTable
          items={items}
          onSelect={(it) => setSelected(it)}
          onDelete={(id) => remove.mutate(id)}
          onHealthcheck={(it) => hc.mutate({ id: it.id, name: it.name })}
          onTest={(it) => test.mutate({ id: it.id, name: it.name })}
        />
        <div className="mt-4">
          <ImportExportControls />
        </div>
      </section>

      <section className="rounded-2xl border p-4">
        <header className="mb-3">
          <h2 className="text-lg font-semibold">{selected ? "통합 수정" : "통합 등록"}</h2>
          <p className="text-xs text-gray-500">로그인 없이 사용하는 개인 PC 전용 화면입니다. 민감정보 평문 저장에 유의하세요.</p>
        </header>
        <div className="mb-3">
          <DriverPicker catalog={DRIVER_CATALOG} value={schema} onChange={setSchema} />
        </div>
        {schema && (
          <IntegrationForm
            schema={schema}
            value={selected ?? undefined}
            onSubmit={(v) => {
              const meta: Record<string, any> = { ...(v.metadata ?? {}) };
              for (const f of schema.fields) {
                if ((v as any)[f.key] !== undefined) {
                  meta[f.key] = (v as any)[f.key];
                  delete (v as any)[f.key];
                }
              }
              const payload: Partial<Integration> & { metadata?: Record<string, any> } = {
                ...v,
                metadata: Object.keys(meta).length ? meta : undefined,
                driver: schema.$id.replace("driver.", ""),
                authType: schema.auth.type ?? "none"
              };
              return onSubmit(payload);
            }}
          />
        )}
      </section>
    </main>
  );
}