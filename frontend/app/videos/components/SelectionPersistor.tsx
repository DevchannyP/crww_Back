export default function SelectionPersistor({ selected, onLoad }: {
  selected: number[];
  onLoad: (ids: number[]) => void;
}) {
  return (
    <div className="space-y-2">
      <h3 className="text-xs font-semibold text-gray-600">선택 저장</h3>
      <div className="flex gap-1">
        <button 
          className="flex-1 rounded border py-1 text-xs hover:bg-gray-50"
          onClick={() => {
            localStorage.setItem('saved-selection', JSON.stringify(selected));
          }}
        >
          저장
        </button>
        <button 
          className="flex-1 rounded border py-1 text-xs hover:bg-gray-50"
          onClick={() => {
            const saved = localStorage.getItem('saved-selection');
            if (saved) onLoad(JSON.parse(saved));
          }}
        >
          불러오기
        </button>
      </div>
    </div>
  );
}