export default function DuplicateClusterView({ open, onOpenChange, onPick }: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onPick: (canon: number) => void;
}) {
  if (!open) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center">
      <div className="fixed inset-0 bg-black bg-opacity-50" onClick={() => onOpenChange(false)}></div>
      <div className="relative w-2xl max-w-4xl rounded-lg bg-white p-6">
        <h2 className="mb-4 text-lg font-semibold">중복 클러스터</h2>
        
        <div className="mb-4 text-sm text-gray-600">
          비슷한 비디오들을 그룹별로 보여줍니다. 대표 비디오를 선택하세요.
        </div>
        
        <div className="max-h-96 space-y-4 overflow-y-auto">
          <div className="rounded border p-3">
            <h3 className="mb-2 text-sm font-semibold">클러스터 #1</h3>
            <div className="grid grid-cols-3 gap-2">
              {[1, 2, 3].map(id => (
                <button 
                  key={id}
                  onClick={() => onPick(id)}
                  className="rounded border p-2 text-left text-xs hover:bg-blue-50"
                >
                  <div className="mb-1 font-medium">Sample Video {id}</div>
                  <div className="text-gray-500">120s, 1920x1080</div>
                </button>
              ))}
            </div>
          </div>
        </div>
        
        <div className="mt-6 flex justify-end">
          <button 
            onClick={() => onOpenChange(false)}
            className="rounded border px-4 py-2 text-sm hover:bg-gray-50"
          >
            닫기
          </button>
        </div>
      </div>
    </div>
  );
}