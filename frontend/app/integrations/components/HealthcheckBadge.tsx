"use client";
export default function HealthcheckBadge({ status }: { status: "OK" | "FAIL" | "DEGRADED" | "UNKNOWN" }) {
  const color =
    status === "OK" ? "bg-green-100 text-green-700" :
    status === "FAIL" ? "bg-red-100 text-red-700" :
    status === "DEGRADED" ? "bg-amber-100 text-amber-700" : "bg-gray-100 text-gray-700";
  return <span className={`inline-flex items-center rounded-full px-2 py-0.5 text-xs ${color}`}>{status}</span>;
}