"use client";

import dynamic from "next/dynamic";
import { Suspense } from "react";

const CrawlSection = dynamic(() => import("./section"), { ssr: false });

export default function Page() {
  return (
    <Suspense fallback={<div>불러오는 중...</div>}>
      <CrawlSection />
    </Suspense>
  );
}
