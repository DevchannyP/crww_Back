"use client";
import type { SchedulerDTO } from "@/src/models/dto";

interface SchedulerViewProps {
  scheduler: SchedulerDTO | null;
}

export default function SchedulerView({ scheduler }: SchedulerViewProps) {
  if (!scheduler) {
    return (
      <div className="text-center py-8 text-gray-500">
        스케줄러 데이터를 로드하는 중...
      </div>
    );
  }

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        {/* Pipeline Status */}
        <div className="lg:col-span-2">
          <div className="rounded-lg border p-4">
            <h3 className="font-medium mb-3">파이프라인 상태</h3>
            <div className="space-y-3">
              {Array.isArray(scheduler.pipelines) && scheduler.pipelines.map(pipeline => (
                <div key={pipeline.id} className="border rounded p-3">
                  <div className="flex items-center justify-between mb-2">
                    <span className="font-medium">{pipeline.name}</span>
                    <span className={`px-2 py-1 text-xs rounded ${
                      pipeline.status === "RUNNING" ? "bg-green-100 text-green-800" :
                      pipeline.status === "PAUSED" ? "bg-yellow-100 text-yellow-800" :
                      "bg-gray-100 text-gray-800"
                    }`}>
                      {pipeline.status}
                    </span>
                  </div>
                  <div className="text-sm text-gray-600">
                    처리된 작업: {pipeline.processed}/{pipeline.total}
                  </div>
                  <div className="w-full bg-gray-200 rounded-full h-2 mt-2">
                    <div 
                      className="bg-blue-600 h-2 rounded-full"
                      style={{ width: `${(pipeline.processed / pipeline.total) * 100}%` }}
                    />
                  </div>
                </div>
              )) || (
                <div className="text-center py-4 text-gray-500">
                  활성 파이프라인이 없습니다.
                </div>
              )}
            </div>
          </div>
        </div>

        {/* Scheduler Controls */}
        <div className="space-y-4">
          <div className="rounded-lg border p-4">
            <h3 className="font-medium mb-3">스케줄러 제어</h3>
            <div className="space-y-2">
              <button className="w-full bg-green-600 text-white py-2 rounded hover:bg-green-700">
                모든 파이프라인 시작
              </button>
              <button className="w-full bg-yellow-600 text-white py-2 rounded hover:bg-yellow-700">
                일시 정지
              </button>
              <button className="w-full bg-red-600 text-white py-2 rounded hover:bg-red-700">
                모든 파이프라인 중지
              </button>
            </div>
          </div>

          <div className="rounded-lg border p-4">
            <h3 className="font-medium mb-3">통계</h3>
            <div className="space-y-2 text-sm">
              <div>
                <span className="text-gray-500">총 작업:</span>
                <span className="ml-2 font-medium">{scheduler.stats?.totalJobs || 0}</span>
              </div>
              <div>
                <span className="text-gray-500">완료:</span>
                <span className="ml-2 font-medium">{scheduler.stats?.completed || 0}</span>
              </div>
              <div>
                <span className="text-gray-500">실패:</span>
                <span className="ml-2 font-medium">{scheduler.stats?.failed || 0}</span>
              </div>
              <div>
                <span className="text-gray-500">평균 처리 시간:</span>
                <span className="ml-2 font-medium">{scheduler.stats?.avgProcessTime || 0}s</span>
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* Recent Activity */}
      <div className="rounded-lg border p-4">
        <h3 className="font-medium mb-3">최근 활동</h3>
        <div className="space-y-2">
          {Array.isArray(scheduler.recentActivity) && scheduler.recentActivity.map((activity, index) => (
            <div key={index} className="flex items-center justify-between py-2 border-b last:border-b-0">
              <div>
                <span className="font-medium">{activity.action}</span>
                <span className="text-sm text-gray-500 ml-2">{activity.target}</span>
              </div>
              <span className="text-xs text-gray-400">{activity.timestamp}</span>
            </div>
          )) || (
            <div className="text-center py-4 text-gray-500">
              최근 활동이 없습니다.
            </div>
          )}
        </div>
      </div>
    </div>
  );
}