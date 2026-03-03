"use client";
import { Button } from "@/components/Button";
import { IntegrationsAPI } from "@/api/endpoints";

export default function ImportExportControls() {
  const exportAll = async () => {
    const blob = await IntegrationsAPI.exportAll();
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url; a.download = `integrations-${new Date().toISOString()}.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const importJson = async (dryRun: boolean) => {
    const input = document.createElement("input");
    input.type = "file"; input.accept = "application/json";
    input.onchange = async () => {
      if (!input.files?.[0]) return;
      const text = await input.files[0].text();
      const data = JSON.parse(text);
      const res = await IntegrationsAPI.import({ dryRun, merge: "byNameOrDriver", ...data });
      if (dryRun) {
        alert(`미리보기: 추가 ${res.preview?.added?.length ?? 0}, 갱신 ${res.preview?.updated?.length ?? 0}, 스킵 ${res.preview?.skipped?.length ?? 0}`);
      } else {
        alert(`적용 완료: imported=${res.imported}, updated=${res.updated}, skipped=${res.skipped}`);
      }
    };
    input.click();
  };

  return (
    <div className="flex gap-2">
      <Button onClick={exportAll}>Export</Button>
      <Button variant="ghost" onClick={() => importJson(true)}>Import(드라이런)</Button>
      <Button variant="ghost" onClick={() => importJson(false)}>Import(적용)</Button>
    </div>
  );
}