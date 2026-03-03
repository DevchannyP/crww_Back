export default function PreflightChecklistModal({ open, onOpenChange, videoIds }: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  videoIds: number[];
}) {
  if (!open) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center">
      <div className="fixed inset-0 bg-black bg-opacity-50" onClick={() => onOpenChange(false)}></div>
      <div className="relative w-96 rounded-lg bg-white p-6">
        <h2 className="mb-4 text-lg font-semibold">사전 체크 리스트</h2>
        
        <div className="mb-4">
          <p className="text-sm text-gray-600">{videoIds.length}개 비디오에 대한 일괄 처리를 시작합니다.</p>
        </div>
        
        <div className="space-y-2">
          <label className="flex items-center gap-2 text-sm">
            <input type="checkbox" defaultChecked />
            STT 처리 준비 완료
          </label>
          <label className="flex items-center gap-2 text-sm">
            <input type="checkbox" defaultChecked />
            중복 항목 확인 완료
          </label>
          <label className="flex items-center gap-2 text-sm">
            <input type="checkbox" defaultChecked />
            대상 스크립트 선택 완료
          </label>
        </div>
        
        <div className="mt-6 flex justify-end gap-2">
          <button 
            onClick={() => onOpenChange(false)}
            className="rounded border px-4 py-2 text-sm hover:bg-gray-50"
          >
            취소
          </button>
          <button 
            onClick={() => onOpenChange(false)}
            className="rounded bg-green-600 px-4 py-2 text-sm text-white hover:bg-green-700"
          >
            시작
          </button>
        </div>
      </div>
    </div>
  );
}