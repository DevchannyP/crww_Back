"use client";
import { useState } from "react";
import type { FinalDTO, PatchDTO } from "@/src/models/dto";

interface PatchPanelProps {
  finals: FinalDTO[];
  onApplyPatch: (patch: PatchDTO) => void;
  isApplying: boolean;
}

export default function PatchPanel({ finals, onApplyPatch, isApplying }: PatchPanelProps) {
  const [selectedFinal, setSelectedFinal] = useState<number | null>(null);
  const [patchType, setPatchType] = useState<"subtitle" | "audio" | "video">("subtitle");
  const [patchContent, setPatchContent] = useState("");

  const handleApply = () => {
    if (!selectedFinal || !patchContent) return;
    
    onApplyPatch({
      id: Date.now(),
      finalId: selectedFinal,
      type: patchType,
      content: patchContent,
      status: "PENDING",
      createdAt: new Date().toISOString()
    });
    
    setPatchContent("");
  };

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        {/* Patch Creation */}
        <div className="rounded-lg border p-4">
          <h3 className="font-medium mb-3">패치 생성</h3>
          <div className="space-y-3">
            <div>
              <label className="block text-sm font-medium mb-1">대상 영상</label>
              <select 
                value={selectedFinal || ""} 
                onChange={(e) => setSelectedFinal(Number(e.target.value))}
                className="w-full p-2 border rounded"
              >
                <option value="">선택하세요</option>
                {Array.isArray(finals) && finals.map(final => (
                  <option key={final.id} value={final.id}>
                    {final.title}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="block text-sm font-medium mb-1">패치 유형</label>
              <select 
                value={patchType} 
                onChange={(e) => setPatchType(e.target.value as any)}
                className="w-full p-2 border rounded"
              >
                <option value="subtitle">자막 수정</option>
                <option value="audio">오디오 조정</option>
                <option value="video">비디오 효과</option>
              </select>
            </div>

            <div>
              <label className="block text-sm font-medium mb-1">패치 내용</label>
              <textarea 
                value={patchContent}
                onChange={(e) => setPatchContent(e.target.value)}
                placeholder="패치 내용을 입력하세요..."
                className="w-full p-2 border rounded h-24 resize-none"
              />
            </div>

            <button
              onClick={handleApply}
              disabled={!selectedFinal || !patchContent || isApplying}
              className="w-full bg-blue-600 text-white py-2 rounded hover:bg-blue-700 disabled:bg-gray-400"
            >
              {isApplying ? "적용 중..." : "패치 적용"}
            </button>
          </div>
        </div>

        {/* Patch History */}
        <div className="rounded-lg border p-4">
          <h3 className="font-medium mb-3">패치 히스토리</h3>
          <div className="space-y-2 max-h-96 overflow-y-auto">
            <div className="text-sm text-gray-500 text-center py-4">
              적용된 패치가 없습니다.
            </div>
          </div>
        </div>
      </div>

      {/* Batch Operations */}
      <div className="rounded-lg border p-4">
        <h3 className="font-medium mb-3">배치 작업</h3>
        <div className="flex items-center space-x-2">
          <select className="p-2 border rounded">
            <option>모든 영상에 적용</option>
            <option>선택된 영상에만 적용</option>
          </select>
          <select className="p-2 border rounded">
            <option>자막 일괄 수정</option>
            <option>오디오 레벨 조정</option>
            <option>컬러 그레이딩</option>
          </select>
          <button className="bg-green-600 text-white px-4 py-2 rounded hover:bg-green-700">
            배치 실행
          </button>
        </div>
      </div>
    </div>
  );
}