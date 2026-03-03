"use client";
import type { TestCallResult } from "@/models/dto";
export default function TestCallPanel({ result }: { result?: TestCallResult }) {
  if (!result) return null;
  return (
    <div className="rounded-lg border p-3 text-xs">
      <div className="mb-1 font-semibold">샘플 호출 결과: {result.status}</div>
      <pre className="overflow-auto rounded bg-gray-50 p-2">{JSON.stringify(result, null, 2)}</pre>
    </div>
  );
}