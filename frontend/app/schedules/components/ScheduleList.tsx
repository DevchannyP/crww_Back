"use client";
import type { ScheduleDTO } from "@/src/models/dto";

interface ScheduleListProps {
  schedules: ScheduleDTO[];
  onDelete: (id: number) => void;
  isDeleting: boolean;
}

export default function ScheduleList({ schedules, onDelete, isDeleting }: ScheduleListProps) {
  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <h3 className="font-medium">등록된 스케줄</h3>
        <span className="text-sm text-gray-500">총 {Array.isArray(schedules) ? schedules.length : 0}개</span>
      </div>

      <div className="grid gap-4">
        {Array.isArray(schedules) && schedules.map(schedule => (
          <div key={schedule.id} className="border rounded-lg p-4">
            <div className="flex items-start justify-between">
              <div className="flex-1">
                <div className="flex items-center space-x-3 mb-2">
                  <h4 className="font-medium">{schedule.name}</h4>
                  <span className={`px-2 py-1 text-xs rounded ${
                    schedule.status === "ACTIVE" ? "bg-green-100 text-green-800" :
                    schedule.status === "PAUSED" ? "bg-yellow-100 text-yellow-800" :
                    "bg-gray-100 text-gray-800"
                  }`}>
                    {schedule.status}
                  </span>
                </div>
                
                <div className="text-sm text-gray-600 mb-2">
                  <div>크론: {schedule.cronExpression}</div>
                  <div>다음 실행: {schedule.nextRun}</div>
                </div>
                
                <div className="text-xs text-gray-500">
                  작업 유형: {schedule.jobType} • 
                  생성: {new Date(schedule.createdAt).toLocaleDateString()}
                </div>
              </div>
              
              <div className="flex items-center space-x-2 ml-4">
                <button className="text-blue-600 hover:text-blue-800 text-sm">
                  수정
                </button>
                <button className="text-green-600 hover:text-green-800 text-sm">
                  {schedule.status === "ACTIVE" ? "일시정지" : "활성화"}
                </button>
                <button 
                  onClick={() => onDelete(schedule.id)}
                  disabled={isDeleting}
                  className="text-red-600 hover:text-red-800 text-sm disabled:opacity-50"
                >
                  삭제
                </button>
              </div>
            </div>
            
            {/* Job Configuration */}
            {schedule.config && (
              <div className="mt-3 pt-3 border-t">
                <div className="text-xs text-gray-500 mb-1">작업 설정:</div>
                <div className="text-sm text-gray-600">
                  {JSON.stringify(schedule.config, null, 2).length > 100
                    ? JSON.stringify(schedule.config).substring(0, 100) + "..."
                    : JSON.stringify(schedule.config, null, 2)
                  }
                </div>
              </div>
            )}
            
            {/* Execution History */}
            <div className="mt-3 pt-3 border-t">
              <div className="text-xs text-gray-500 mb-2">최근 실행 기록:</div>
              <div className="space-y-1">
                {Array.isArray(schedule.lastExecutions) && schedule.lastExecutions.slice(0, 3).map((execution, index) => (
                  <div key={index} className="flex items-center justify-between text-xs">
                    <span>{execution.timestamp}</span>
                    <span className={`px-1 py-0.5 rounded ${
                      execution.status === "SUCCESS" ? "bg-green-100 text-green-700" :
                      execution.status === "ERROR" ? "bg-red-100 text-red-700" :
                      "bg-gray-100 text-gray-700"
                    }`}>
                      {execution.status}
                    </span>
                  </div>
                )) || (
                  <div className="text-xs text-gray-400">실행 기록이 없습니다.</div>
                )}
              </div>
            </div>
          </div>
        ))}
        
        {(!Array.isArray(schedules) || schedules.length === 0) && (
          <div className="text-center py-12 text-gray-500">
            등록된 스케줄이 없습니다.
          </div>
        )}
      </div>
    </div>
  );
}