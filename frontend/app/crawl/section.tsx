"use client";
import QuickRunForm from "@/app/crawl/components/QuickRunForm";
import SchedulePanel from "@/app/crawl/components/SchedulePanel";
import JobTable from "@/app/crawl/components/JobTable";
import JobLogDrawer from "@/app/crawl/components/JobLogDrawer";
import AutoSchedulerBar from "@/app/crawl/components/AutoSchedulerBar";
import { useState } from "react";
import { useCrawlJobs } from "@/hooks/useCrawl";

export default function Section() {
  const [openJobId, setOpenJobId] = useState<number|null>(null);
  const jobs = useCrawlJobs();

  return (
    <main className="grid grid-cols-1 gap-6 lg:grid-cols-2">
      <section className="rounded-2xl border p-4">
        <header className="mb-3">
          <h2 className="text-lg font-semibold">크롤링 빠른 실행</h2>
          <p className="text-xs text-gray-500">소스/모델 선택 후 즉시 시작. 완료 시 STT 자동 연계 가능.</p>
        </header>
        <QuickRunForm />
        <div className="mt-4"><AutoSchedulerBar /></div>
      </section>

      <section className="rounded-2xl border p-4">
        <header className="mb-3 flex items-center justify-between">
          <h2 className="text-lg font-semibold">최근 실행</h2>
          <span className="text-xs text-gray-500">자동 새로고침</span>
        </header>
        <JobTable items={jobs.data?.data ?? []} onOpen={(id) => setOpenJobId(id)} />
        <div className="mt-4"><SchedulePanel /></div>
      </section>

      <JobLogDrawer jobId={openJobId} onClose={() => setOpenJobId(null)} />
    </main>
  );
}