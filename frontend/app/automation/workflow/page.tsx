"use client";
import { Suspense } from "react";
import WorkflowContent from "./WorkflowContent";

export default function WorkflowPage() {
  return (
    <Suspense
      fallback={
        <div
          style={{
            display: "flex",
            justifyContent: "center",
            alignItems: "center",
            height: "100vh",
            flexDirection: "column",
            gap: "var(--space-4)",
          }}
        >
          <div style={{ color: "var(--muted)" }}>Loading...</div>
        </div>
      }
    >
      <WorkflowContent />
    </Suspense>
  );
}
