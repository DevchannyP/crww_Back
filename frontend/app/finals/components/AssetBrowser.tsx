"use client";
import type { FinalDTO } from "@/src/models/dto";

interface AssetBrowserProps {
  finals: FinalDTO[];
}

export default function AssetBrowser({ finals }: AssetBrowserProps) {
  return (
    <div className="space-y-4">
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        {/* Asset List */}
        <div className="lg:col-span-2">
          <div className="rounded-lg border p-4">
            <h3 className="font-medium mb-3">완료된 영상 에셋</h3>
            <div className="space-y-2">
              {Array.isArray(finals) && finals.map(final => (
                <div key={final.id} className="flex items-center justify-between p-3 border rounded hover:bg-gray-50">
                  <div>
                    <div className="font-medium">{final.title}</div>
                    <div className="text-sm text-gray-500">
                      {final.resolution} • {final.duration}s • {final.fileSize}MB
                    </div>
                  </div>
                  <div className="flex items-center space-x-2">
                    <span className={`px-2 py-1 text-xs rounded ${
                      final.status === "READY" ? "bg-green-100 text-green-800" :
                      final.status === "PROCESSING" ? "bg-blue-100 text-blue-800" :
                      "bg-gray-100 text-gray-800"
                    }`}>
                      {final.status}
                    </span>
                    <button className="text-blue-600 hover:text-blue-800 text-sm">
                      다운로드
                    </button>
                  </div>
                </div>
              ))}
              {(!Array.isArray(finals) || finals.length === 0) && (
                <div className="text-center py-8 text-gray-500">
                  완료된 영상이 없습니다.
                </div>
              )}
            </div>
          </div>
        </div>

        {/* Asset Details */}
        <div className="space-y-4">
          <div className="rounded-lg border p-4">
            <h3 className="font-medium mb-3">메타데이터</h3>
            <div className="space-y-2 text-sm">
              <div>
                <span className="text-gray-500">총 에셋:</span>
                <span className="ml-2 font-medium">{Array.isArray(finals) ? finals.length : 0}개</span>
              </div>
              <div>
                <span className="text-gray-500">준비 완료:</span>
                <span className="ml-2 font-medium">
                  {Array.isArray(finals) ? finals.filter(f => f.status === "READY").length : 0}개
                </span>
              </div>
              <div>
                <span className="text-gray-500">처리 중:</span>
                <span className="ml-2 font-medium">
                  {Array.isArray(finals) ? finals.filter(f => f.status === "PROCESSING").length : 0}개
                </span>
              </div>
            </div>
          </div>

          <div className="rounded-lg border p-4">
            <h3 className="font-medium mb-3">필터</h3>
            <div className="space-y-2">
              <select className="w-full p-2 border rounded text-sm">
                <option>모든 상태</option>
                <option>준비 완료</option>
                <option>처리 중</option>
              </select>
              <select className="w-full p-2 border rounded text-sm">
                <option>모든 해상도</option>
                <option>1920x1080</option>
                <option>1080x1920</option>
              </select>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}