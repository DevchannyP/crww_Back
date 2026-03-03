export default function DiffToggle({ value, onChange }: {
  value: "none" | "added" | "removed" | "changed";
  onChange: (value: "none" | "added" | "removed" | "changed") => void;
}) {
  return (
    <div className="space-y-2">
      <h3 className="text-xs font-semibold text-gray-600">비교 모드</h3>
      <select 
        className="w-full rounded border p-2 text-sm"
        value={value}
        onChange={(e) => onChange(e.target.value as any)}
      >
        <option value="none">비교 없음</option>
        <option value="added">추가된 항목만</option>
        <option value="removed">삭제된 항목만</option>
        <option value="changed">변경된 항목만</option>
      </select>
    </div>
  );
}