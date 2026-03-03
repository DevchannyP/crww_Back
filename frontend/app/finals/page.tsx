"use client";
import { useState } from "react";
import { useFinals, useFinalsScheduler, usePatchApply } from "@/hooks/useFinals";
import AssetBrowser from "./components/AssetBrowser";
import PatchPanel from "./components/PatchPanel";
import SchedulerView from "./components/SchedulerView";

export default function FinalsPage() {
  const [activeTab, setActiveTab] = useState<"assets" | "patches" | "scheduler">("assets");
  const { data: finals = [], isLoading } = useFinals();
  const { data: scheduler = null } = useFinalsScheduler();
  const patchMutation = usePatchApply();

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
        <h2 className="text-xl font-semibold">완료 영상 관리 (UI-06)</h2>
        <p className="text-sm text-gray-600">영상 에셋, 패치, 스케줄러를 관리합니다</p>
      </div>

      {/* Tab Navigation */}
      <div className="border-b">
        <nav className="-mb-px flex space-x-8">
          {[
            { key: "assets", label: "에셋 브라우저" },
            { key: "patches", label: "패치 관리" },
            { key: "scheduler", label: "스케줄러" }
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
        {activeTab === "assets" && (
          <AssetBrowser finals={finals} />
        )}
        
        {activeTab === "patches" && (
          <PatchPanel 
            finals={finals} 
            onApplyPatch={(patch) => patchMutation.mutate(patch)}
            isApplying={patchMutation.isPending}
          />
        )}
        
        {activeTab === "scheduler" && (
          <SchedulerView scheduler={scheduler} />
        )}
      </div>
    </main>
  );
}