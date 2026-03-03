export default function SnapshotToolbar({ snapshotId, onChangeSnapshot }: {
  snapshotId: string | null;
  onChangeSnapshot: (id: string | null) => void;
}) {
  return (
    <div className="space-y-2">
      <h3 className="text-xs font-semibold text-gray-600">스냅샷</h3>
      <select 
        className="w-full rounded border p-2 text-sm"
        value={snapshotId || ""}
        onChange={(e) => onChangeSnapshot(e.target.value || null)}
      >
        <option value="">현재 상태</option>
        <option value="snap1">2024-01-15 스냅샷</option>
        <option value="snap2">2024-01-10 스냅샷</option>
        <option value="snap3">2024-01-05 스냅샷</option>
      </select>
      
      <button className="w-full rounded border py-1.5 text-sm hover:bg-gray-50">
        새 스냅샷 생성
      </button>
    </div>
  );
}