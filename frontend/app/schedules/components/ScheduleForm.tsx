"use client";
import { useState } from "react";
import type { ScheduleDTO } from "@/src/models/dto";

interface ScheduleFormProps {
  onSubmit: (schedule: Omit<ScheduleDTO, "id" | "createdAt" | "updatedAt">) => void;
  isSubmitting: boolean;
}

export default function ScheduleForm({ onSubmit, isSubmitting }: ScheduleFormProps) {
  const [formData, setFormData] = useState({
    name: "",
    cronExpression: "",
    jobType: "CRAWL" as const,
    status: "ACTIVE" as const,
    config: {}
  });

  const [configJson, setConfigJson] = useState("{}");

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    
    try {
      const config = JSON.parse(configJson);
      onSubmit({
        ...formData,
        config,
        nextRun: calculateNextRun(formData.cronExpression)
      });
      
      // Reset form
      setFormData({
        name: "",
        cronExpression: "",
        jobType: "CRAWL",
        status: "ACTIVE",
        config: {}
      });
      setConfigJson("{}");
    } catch (error) {
      alert("설정 JSON이 유효하지 않습니다.");
    }
  };

  const calculateNextRun = (cron: string): string => {
    // Simple next run calculation (in real implementation, use cron parser)
    return new Date(Date.now() + 60 * 60 * 1000).toISOString();
  };

  const cronPresets = [
    { label: "매 5분", value: "*/5 * * * *" },
    { label: "매시간", value: "0 * * * *" },
    { label: "매일 오전 9시", value: "0 9 * * *" },
    { label: "매주 월요일 오전 9시", value: "0 9 * * 1" },
    { label: "매월 1일 오전 9시", value: "0 9 1 * *" }
  ];

  return (
    <div className="max-w-2xl">
      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {/* Basic Info */}
          <div>
            <label className="block text-sm font-medium mb-1">스케줄 이름</label>
            <input
              type="text"
              value={formData.name}
              onChange={(e) => setFormData(prev => ({ ...prev, name: e.target.value }))}
              placeholder="예: 일일 크롤링 작업"
              className="w-full p-2 border rounded"
              required
            />
          </div>

          <div>
            <label className="block text-sm font-medium mb-1">작업 유형</label>
            <select
              value={formData.jobType}
              onChange={(e) => setFormData(prev => ({ ...prev, jobType: e.target.value as any }))}
              className="w-full p-2 border rounded"
            >
              <option value="CRAWL">크롤링</option>
              <option value="SCRIPT_GENERATION">대사 생성</option>
              <option value="TTS">TTS 변환</option>
              <option value="RENDER">렌더링</option>
              <option value="UPLOAD">업로드</option>
            </select>
          </div>
        </div>

        {/* Cron Expression */}
        <div>
          <label className="block text-sm font-medium mb-1">크론 표현식</label>
          <div className="space-y-2">
            <input
              type="text"
              value={formData.cronExpression}
              onChange={(e) => setFormData(prev => ({ ...prev, cronExpression: e.target.value }))}
              placeholder="예: 0 9 * * * (매일 오전 9시)"
              className="w-full p-2 border rounded font-mono text-sm"
              required
            />
            <div className="flex flex-wrap gap-2">
              {cronPresets.map(preset => (
                <button
                  key={preset.label}
                  type="button"
                  onClick={() => setFormData(prev => ({ ...prev, cronExpression: preset.value }))}
                  className="text-xs bg-gray-100 hover:bg-gray-200 px-2 py-1 rounded"
                >
                  {preset.label}
                </button>
              ))}
            </div>
          </div>
        </div>

        {/* Status */}
        <div>
          <label className="block text-sm font-medium mb-1">상태</label>
          <select
            value={formData.status}
            onChange={(e) => setFormData(prev => ({ ...prev, status: e.target.value as any }))}
            className="w-full p-2 border rounded"
          >
            <option value="ACTIVE">활성</option>
            <option value="PAUSED">일시정지</option>
            <option value="DISABLED">비활성</option>
          </select>
        </div>

        {/* Job Configuration */}
        <div>
          <label className="block text-sm font-medium mb-1">작업 설정 (JSON)</label>
          <textarea
            value={configJson}
            onChange={(e) => setConfigJson(e.target.value)}
            placeholder={`{
  "source": "youtube",
  "query": "trending videos",
  "maxItems": 10,
  "options": {
    "stt": true,
    "quality": "1080p"
  }
}`}
            className="w-full p-2 border rounded font-mono text-sm h-32 resize-none"
          />
          <div className="text-xs text-gray-500 mt-1">
            작업 유형에 따른 설정을 JSON 형태로 입력하세요.
          </div>
        </div>

        {/* Submit */}
        <div className="flex space-x-3 pt-4">
          <button
            type="submit"
            disabled={isSubmitting || !formData.name || !formData.cronExpression}
            className="bg-blue-600 text-white px-4 py-2 rounded hover:bg-blue-700 disabled:bg-gray-400"
          >
            {isSubmitting ? "생성 중..." : "스케줄 생성"}
          </button>
          <button
            type="button"
            onClick={() => {
              setFormData({
                name: "",
                cronExpression: "",
                jobType: "CRAWL",
                status: "ACTIVE",
                config: {}
              });
              setConfigJson("{}");
            }}
            className="bg-gray-200 text-gray-700 px-4 py-2 rounded hover:bg-gray-300"
          >
            초기화
          </button>
        </div>
      </form>
    </div>
  );
}