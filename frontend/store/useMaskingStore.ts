"use client";
import { create } from "zustand";
import { persist } from "zustand/middleware";

type MaskState = {
  // 남겨둠: 필요 시 통합별 전역 마스킹 관리에 사용
  visibleUntil: Record<string, number>;
  reveal: (key: string, ms?: number) => void;
  isVisible: (key: string) => boolean;
};

export const useMaskingStore = create<MaskState>()(
  persist(
    (set, get) => ({
      visibleUntil: {},
      reveal: (key, ms = 30000) => set((s) => ({ visibleUntil: { ...s.visibleUntil, [key]: Date.now() + ms } })),
      isVisible: (key) => (get().visibleUntil[key] ?? 0) > Date.now()
    }),
    { name: "masking-store" }
  )
);