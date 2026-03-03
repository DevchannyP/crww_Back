"use client";
import { usePipelineStatus } from "@/hooks/useSchedules";

export default function PipelineMonitor() {
  const { data: pipelines = [], isLoading } = usePipelineStatus();

  if (isLoading) {
    return <div className="text-center text-gray-500">파이프라인 상태를 로드하는 중...</div>;
  }

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        {Array.isArray(pipelines) && pipelines.map(pipeline => (
          <div key={pipeline.id} className="border rounded-lg p-4">
            <div className="flex items-center justify-between mb-3">
              <h3 className="font-medium">{pipeline.name}</h3>
              <span className={`px-2 py-1 text-xs rounded ${
                pipeline.status === "RUNNING" ? "bg-green-100 text-green-800" :
                pipeline.status === "PAUSED" ? "bg-yellow-100 text-yellow-800" :
                pipeline.status === "ERROR" ? "bg-red-100 text-red-800" :
                "bg-gray-100 text-gray-800"
              }`}>
                {pipeline.status}
              </span>
            </div>

            <div className="space-y-2 text-sm">
              <div className="flex justify-between">
                <span className="text-gray-600">처리된 작업:</span>
                <span className="font-medium">{pipeline.processed}/{pipeline.total}</span>
              </div>
              
              <div className="w-full bg-gray-200 rounded-full h-2">
                <div 
                  className={`h-2 rounded-full ${
                    pipeline.status === "ERROR" ? "bg-red-500" :
                    pipeline.status === "RUNNING" ? "bg-green-500" :
                    "bg-gray-400"
                  }`}
                  style={{ width: `${pipeline.total ? (pipeline.processed / pipeline.total) * 100 : 0}%` }}
                />
              </div>

              <div className="flex justify-between">
                <span className="text-gray-600">처리 속도:</span>
                <span className="font-medium">{pipeline.throughput || 0} 작업/분</span>
              </div>

              <div className="flex justify-between">
                <span className="text-gray-600">평균 처리 시간:</span>
                <span className="font-medium">{pipeline.avgProcessTime || 0}초</span>
              </div>

              {pipeline.lastError && (
                <div className="mt-2 p-2 bg-red-50 border border-red-200 rounded text-xs text-red-700">
                  <div className="font-medium">최근 오류:</div>
                  <div>{pipeline.lastError}</div>
                </div>
              )}
            </div>

            <div className="flex space-x-2 mt-3 pt-3 border-t">
              <button className="flex-1 text-xs bg-blue-100 text-blue-700 py-1 px-2 rounded hover:bg-blue-200">
                세부 정보
              </button>
              <button className="flex-1 text-xs bg-gray-100 text-gray-700 py-1 px-2 rounded hover:bg-gray-200">
                로그 보기
              </button>
            </div>
          </div>
        ))}
      </div>

      {(!Array.isArray(pipelines) || pipelines.length === 0) && (
        <div className="text-center py-12 text-gray-500">
          실행 중인 파이프라인이 없습니다.
        </div>
      )}

      {/* Overall Statistics */}
      <div className="border rounded-lg p-4">
        <h3 className="font-medium mb-3">전체 통계</h3>
        <div className="grid grid-cols-2 md:grid-cols-4 gap-4 text-center">
          <div>
            <div className="text-2xl font-bold text-green-600">
              {Array.isArray(pipelines) ? pipelines.filter(p => p.status === "RUNNING").length : 0}
            </div>
            <div className="text-sm text-gray-600">실행 중</div>
          </div>
          <div>
            <div className="text-2xl font-bold text-yellow-600">
              {Array.isArray(pipelines) ? pipelines.filter(p => p.status === "PAUSED").length : 0}
            </div>
            <div className="text-sm text-gray-600">일시정지</div>
          </div>
          <div>
            <div className="text-2xl font-bold text-red-600">
              {Array.isArray(pipelines) ? pipelines.filter(p => p.status === "ERROR").length : 0}
            </div>
            <div className="text-sm text-gray-600">오류</div>
          </div>
          <div>
            <div className="text-2xl font-bold text-blue-600">
              {Array.isArray(pipelines) ? pipelines.reduce((sum, p) => sum + (p.throughput || 0), 0) : 0}
            </div>
            <div className="text-sm text-gray-600">총 처리량/분</div>
          </div>
        </div>
      </div>
    </div>
  );
}