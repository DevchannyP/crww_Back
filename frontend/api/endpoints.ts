import { api } from "@/lib/api/client";
import type { Integration, HealthcheckResult, TestCallResult } from "@/models/dto";

export const IntegrationsAPI = {
  list: (params?: { q?: string; driver?: string; status?: string; sort?: string }) => {
    const usp = new URLSearchParams(params as any);
    return api<Integration[]>(`/integrations${usp.toString() ? `?${usp}` : ""}`, { method: "GET" });
  },
  create: (payload: Partial<Integration>) => api<Integration>("/integrations", { method: "POST", body: JSON.stringify(payload) }),
  update: (id: number, patch: Partial<Integration>) => api<Integration>(`/integrations/${id}`, { method: "PATCH", body: JSON.stringify(patch) }),
  remove: (id: number) => api<void>(`/integrations/${id}`, { method: "DELETE" }),
  healthcheck: (id: number, xToken?: string) =>
    api<HealthcheckResult>(`/integrations/${id}/healthcheck`, { method: "POST", headers: xToken ? { "X-Token": xToken } : undefined }),
  test: (id: number, xToken?: string) =>
    api<TestCallResult>(`/integrations/${id}/test`, { method: "POST", headers: xToken ? { "X-Token": xToken } : undefined }),
  exportAll: () => api<Blob>("/integrations/export", { method: "GET", parseAs: "blob" }),
  import: (payload: any) => api<{ imported: number; updated: number; skipped: number; preview?: any }>(`/integrations/import`, { method: "POST", body: JSON.stringify(payload) })
};