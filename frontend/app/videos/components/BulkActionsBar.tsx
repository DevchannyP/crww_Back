export default function BulkActionsBar({ selected, onOpenPreflight, onClear }: {
  selected: number[];
  onOpenPreflight: () => void;
  onClear: () => void;
}) {
  if (!selected || selected.length === 0) return null;

  return (
    <div className="sticky bottom-0 mt-4 flex items-center justify-between rounded-lg border bg-white p-3 shadow-lg">
      <div className="flex items-center gap-3">
        <span className="text-sm font-medium">{selected.length}개 선택됨</span>
        <button 
          onClick={onClear}
          className="text-xs text-gray-500 hover:text-gray-700"
        >
          선택해제
        </button>
      </div>
      
      <div className="flex items-center gap-2">
        <button 
          onClick={onOpenPreflight}
          className="rounded bg-blue-600 px-4 py-2 text-sm text-white hover:bg-blue-700"
        >
          일괄 처리
        </button>
        <button className="rounded border px-4 py-2 text-sm hover:bg-gray-50">
          다운로드
        </button>
        <button className="rounded border px-4 py-2 text-sm hover:bg-gray-50">
          삭제
        </button>
      </div>
    </div>
  );
}