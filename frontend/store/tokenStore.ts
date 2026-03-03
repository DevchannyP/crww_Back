"use client";
import { create } from "zustand";
import { persist } from "zustand/middleware";

type TokenState = {
  byKey: Record<string, { token?: string; refreshToken?: string }>;
  set: (key: string, v: { token?: string; refreshToken?: string }) => void;
  get: (key: string) => { token?: string; refreshToken?: string } | undefined;
  remove: (key: string) => void;
};

export const useTokenStore = create<TokenState>()(
  persist(
    (set, get) => ({
      byKey: {},
      set: (key, v) => set((s) => ({ byKey: { ...s.byKey, [key]: { ...s.byKey[key], ...v } } })),
      get: (key) => get().byKey[key],
      remove: (key) => set((s) => { const c = { ...s.byKey }; delete c[key]; return { byKey: c }; })
    }),
    { name: "integration-secret-store" }
  )
);

export const localTokenMode = () => (process.env.NEXT_PUBLIC_LOCAL_TOKEN_ONLY ?? "").toLowerCase() === "true";