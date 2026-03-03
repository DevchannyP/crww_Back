export default function VideoDetailDrawer({ videoId, onClose }: {
  videoId: number | null;
  onClose: () => void;
}) {
  if (!videoId) return null;

  return (
    <div className="fixed inset-0 z-50 flex">
      <div className="fixed inset-0 bg-black bg-opacity-50" onClick={onClose}></div>
      <div className="ml-auto h-full w-96 bg-white shadow-xl">
        <div className="flex items-center justify-between border-b p-4">
          <h2 className="text-lg font-semibold">비디오 상세정보</h2>
          <button 
            onClick={onClose}
            className="text-gray-500 hover:text-gray-700"
          >
            ✕
          </button>
        </div>
        
        <div className="p-4">
          <div className="mb-4 aspect-video w-full rounded bg-gray-100 text-center text-sm leading-[200px] text-gray-400">
            비디오 플레이어
          </div>
          
          <div className="space-y-3">
            <div>
              <label className="text-sm font-semibold text-gray-600">제목</label>
              <p className="text-sm">Sample Video #{videoId}</p>
            </div>
            
            <div>
              <label className="text-sm font-semibold text-gray-600">경로</label>
              <p className="text-sm text-gray-500">/videos/sample{videoId}.mp4</p>
            </div>
            
            <div>
              <label className="text-sm font-semibold text-gray-600">태그</label>
              <div className="mt-1 flex gap-1">
                <span className="rounded bg-blue-100 px-2 py-1 text-xs text-blue-700">sample</span>
                <span className="rounded bg-green-100 px-2 py-1 text-xs text-green-700">demo</span>
              </div>
            </div>
            
            <div>
              <label className="text-sm font-semibold text-gray-600">메모</label>
              <textarea 
                className="mt-1 w-full rounded border p-2 text-sm" 
                rows={4}
                placeholder="메모를 입력하세요..."
              ></textarea>
            </div>
          </div>
          
          <div className="mt-6 flex gap-2">
            <button className="flex-1 rounded bg-blue-600 py-2 text-sm text-white hover:bg-blue-700">
              편집
            </button>
            <button className="flex-1 rounded border py-2 text-sm hover:bg-gray-50">
              다운로드
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}