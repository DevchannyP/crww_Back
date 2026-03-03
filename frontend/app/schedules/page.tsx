"use client";
import { useState } from "react";
import { useSchedules, useCreateSchedule, useDeleteSchedule } from "@/hooks/useSchedules";
import ScheduleList from "./components/ScheduleList";
import ScheduleForm from "./components/ScheduleForm";
import PipelineMonitor from "./components/PipelineMonitor";

export default function SchedulesPage() {
  const [activeTab, setActiveTab] = useState<"list" | "create" | "monitor">("list");
  const { data: schedules = [], isLoading } = useSchedules();
  const createMutation = useCreateSchedule();
  const deleteMutation = useDeleteSchedule();

  if (isLoading) {
    return (
      <main className="p-4">
        <div className="text-center text-gray-500">로딩 중...</div>
      </main>
    );
  }

  return (
    <main className="p-4 space-y-4">
      <div>
        <h2 className="text-xl font-semibold">스케줄 관리 (UI-10)</h2>
        <p className="text-sm text-gray-600">자동화 스케줄과 파이프라인을 관리합니다</p>
      </div>

      {/* Tab Navigation */}
      <div className="border-b">
        <nav className="-mb-px flex space-x-8">
          {[
            { key: "list", label: "스케줄 목록" },
            { key: "create", label: "스케줄 생성" },
            { key: "monitor", label: "파이프라인 모니터" }
          ].map(tab => (
            <button
              key={tab.key}
              onClick={() => setActiveTab(tab.key as any)}
              className={`py-2 px-1 border-b-2 font-medium text-sm ${
                activeTab === tab.key
                  ? "border-blue-500 text-blue-600"
                  : "border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300"
              }`}
            >
              {tab.label}
            </button>
          ))}
        </nav>
      </div>

      {/* Tab Content */}
      <div className="mt-4">
        {activeTab === "list" && (
          <ScheduleList 
            schedules={schedules}
            onDelete={(id) => deleteMutation.mutate(id)}
            isDeleting={deleteMutation.isPending}
          />
        )}
        
        {activeTab === "create" && (
          <ScheduleForm 
            onSubmit={(schedule) => createMutation.mutate(schedule)}
            isSubmitting={createMutation.isPending}
          />
        )}
        
        {activeTab === "monitor" && (
          <PipelineMonitor />
        )}
      </div>
    </main>
  );
}