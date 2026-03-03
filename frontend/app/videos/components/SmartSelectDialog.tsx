export default function SmartSelectDialog({ open, onOpenChange, onApply }: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onApply: (rule: any, ids: number[]) => void;
}) {
  if (!open) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center">
      <div className="fixed inset-0 bg-black bg-opacity-50" onClick={() => onOpenChange(false)}></div>
      <div className="relative w-96 rounded-lg bg-white p-6">
        <h2 className="mb-4 text-lg font-semibold">스마트 선택</h2>
        
        <div className="space-y-3">
          <div>
            <label className="text-sm font-medium">조건</label>
            <select className="mt-1 w-full rounded border p-2 text-sm">
              <option>별점 4 이상</option>
              <option>길이 120초 이상</option>
              <option>STT 신뢰도 90% 이상</option>
            </select>
          </div>
          
          <div>
            <label className="text-sm font-medium">태그 포함</label>
            <input className="mt-1 w-full rounded border p-2 text-sm" placeholder="tutorial, frontend" />
          </div>
        </div>
        
        <div className="mt-6 flex justify-end gap-2">
          <button 
            onClick={() => onOpenChange(false)}
            className="rounded border px-4 py-2 text-sm hover:bg-gray-50"
          >
            취소
          </button>
          <button 
            onClick={() => {
              onApply('smart-rule', [1, 2]); // Mock selection
            }}
            className="rounded bg-blue-600 px-4 py-2 text-sm text-white hover:bg-blue-700"
          >
            적용
          </button>
        </div>
      </div>
    </div>
  );
}