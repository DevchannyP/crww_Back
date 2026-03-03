"use client";
import type { DriverSchema } from "@/models/dto";
export default function DriverPicker({ catalog, value, onChange }: { catalog: DriverSchema[]; value: DriverSchema | null; onChange: (s: DriverSchema) => void; }) {
  return (
    <div className="flex items-center gap-2">
      <label className="text-sm text-gray-600">드라이버</label>
      <select
        className="rounded border p-2"
        value={value?.$id ?? ""}
        onChange={(e) => {
          const s = catalog.find((c) => c.$id === e.target.value);
          if (s) onChange(s);
        }}
      >
        {catalog.map((s) => <option key={s.$id} value={s.$id}>{s.name}</option>)}
      </select>
    </div>
  );
}