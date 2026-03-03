"use client";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { IntegrationsAPI } from "@/api/endpoints";
import type { Integration } from "@/models/dto";
import { localTokenMode, useTokenStore } from "@/store/tokenStore";

const keys = {
  all: ["integrations"] as const,
  list: (p?: any) => [...keys.all, "list", p] as const
};

export function useIntegrationList(params?: { q?: string; driver?: string; status?: string; sort?: string }) {
  return useQuery({ queryKey: keys.list(params), queryFn: () => IntegrationsAPI.list(params), staleTime: 20000, gcTime: 60000 });
}

export function useCreateIntegration() {
  const qc = useQueryClient();
  const tokens = useTokenStore();
  const localOnly = localTokenMode();
  return useMutation({
    mutationFn: async (payload: Partial<Integration>) => {
      const key = payload.name ?? `new-${Date.now()}`;
      if (localOnly) {
        if (payload.token || payload.refreshToken) {
          tokens.set(key, { token: payload.token ?? undefined, refreshToken: payload.refreshToken ?? undefined });
        }
        const { token, refreshToken, ...rest } = payload;
        return IntegrationsAPI.create(rest);
      }
      return IntegrationsAPI.create(payload);
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: keys.all })
  });
}

export function useUpdateIntegration() {
  const qc = useQueryClient();
  const tokens = useTokenStore();
  const localOnly = localTokenMode();
  return useMutation({
    mutationFn: async ({ id, patch }: { id: number; patch: Partial<Integration> }) => {
      const key = patch.name ?? String(id);
      if (localOnly) {
        if (patch.token || patch.refreshToken) {
          tokens.set(key, { token: patch.token ?? undefined, refreshToken: patch.refreshToken ?? undefined });
        }
        const { token, refreshToken, ...rest } = patch;
        return IntegrationsAPI.update(id, rest);
      }
      return IntegrationsAPI.update(id, patch);
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: keys.all })
  });
}

export function useRemoveIntegration() {
  const qc = useQueryClient();
  const tokens = useTokenStore();
  return useMutation({
    mutationFn: async (id: number) => {
      tokens.remove(String(id));
      return IntegrationsAPI.remove(id);
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: keys.all })
  });
}

export function useRunHealthcheck() {
  const tokens = useTokenStore();
  return useMutation({
    mutationFn: async ({ id, name }: { id: number; name?: string }) => {
      const tk = tokens.get(name ?? String(id))?.token;
      return IntegrationsAPI.healthcheck(id, tk);
    }
  });
}

export function useRunTestCall() {
  const tokens = useTokenStore();
  return useMutation({
    mutationFn: async ({ id, name }: { id: number; name?: string }) => {
      const tk = tokens.get(name ?? String(id))?.token;
      return IntegrationsAPI.test(id, tk);
    }
  });
}