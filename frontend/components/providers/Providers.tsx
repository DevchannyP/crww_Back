"use client";
import { ErrorBoundary } from "react-error-boundary";
import { QueryClientProvider } from "@tanstack/react-query";
import { ReactNode, useState } from "react";
import { getQueryClient } from "@/lib/queryClient";

export default function Providers({ children }: { children: ReactNode }) {
  const [client] = useState(() => getQueryClient());
  return (
    <ErrorBoundary fallbackRender={({ error }) => (
      <div className="rounded-xl border border-red-300 bg-red-50 p-4 text-sm text-red-700">
        <b>에러</b>: {error.message}
      </div>
    )}>
      <QueryClientProvider client={client}>{children}</QueryClientProvider>
    </ErrorBoundary>
  );
}