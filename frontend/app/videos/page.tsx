/* 📄 frontend/app/videos/page.tsx (UI-03) */
"use client";
import { useEffect, useState } from "react";
import FolderTree from "./components/FolderTree";
import VideoCardList from "./components/VideoCardList";
import VideoDetailDrawer from "./components/VideoDetailDrawer";
import BulkActionsBar from "./components/BulkActionsBar";
import SnapshotToolbar from "./components/SnapshotToolbar";
import DiffToggle from "./components/DiffToggle";
import SmartSelectDialog from "./components/SmartSelectDialog";
import SelectionPersistor from "./components/SelectionPersistor";
import PreflightChecklistModal from "./components/PreflightChecklistModal";
import DuplicateClusterView from "./components/DuplicateClusterView";
import { useLibraryList, useFolders, useTags, useCreateSnapshot, useSelections, useDiffList } from "@/hooks/useLibrary";
import type { VideoItemDTO } from "@/src/models/dto";

export default function VideosPage() {
  const folders = useFolders();
  const tags = useTags();
  const [filters, setFilters] = useState<any>({ folders: [], tags: [], sort: "recent", q: "" });
  const [snapshotId, setSnapshotId] = useState<string | null>(null);
  const [diffMode, setDiffMode] = useState<"none" | "added" | "removed" | "changed">("none");
  const [openDetail, setOpenDetail] = useState<null | number>(null);
  const [selected, setSelected] = useState<number[]>([]);
  const [smartOpen, setSmartOpen] = useState(false);
  const [preflightOpen, setPreflightOpen] = useState(false);
  const [dupViewOpen, setDupViewOpen] = useState(false);

  const listQuery = useLibraryList({ ...filters, page: 1, pageSize: 40, snapshotId, diff: diffMode==="none" ? undefined : diffMode });
  const diffQuery = useDiffList(snapshotId ?? undefined, diffMode !== "none", { ...filters, page: 1, pageSize: 40, diff: diffMode });
  const items = (diffMode==="none" ? (listQuery.data?.data?.items ?? []) : (diffQuery.data?.data?.items ?? [])) as VideoItemDTO[];

  useEffect(()=>{ setSelected([]); }, [filters, snapshotId, diffMode]);

  return (
    <main className="grid grid-cols-1 gap-4 lg:grid-cols-[280px_1fr]">
      <aside className="rounded-2xl border p-3">
        <h2 className="mb-2 text-sm font-semibold">폴더/태그</h2>
        <FolderTree folders={folders.data ?? []} tags={tags.data ?? []} value={filters} onChange={setFilters}/>
        <div className="mt-4"><SnapshotToolbar snapshotId={snapshotId} onChangeSnapshot={setSnapshotId}/></div>
        <div className="mt-2"><DiffToggle value={diffMode} onChange={setDiffMode}/></div>
        <div className="mt-3"><SelectionPersistor selected={selected} onLoad={(ids)=>setSelected(ids)} /></div>
      </aside>

      <section className="rounded-2xl border p-3">
        <header className="mb-2 flex items-center justify-between gap-2">
          <input className="w-72 rounded border p-2 text-sm" placeholder="검색 (제목/태그)"
            value={filters.q ?? ""} onChange={(e)=>setFilters((f:any)=>({...f, q:e.target.value}))}/>
          <div className="flex items-center gap-2">
            <select className="rounded border p-2 text-sm" value={filters.sort}
              onChange={(e)=>setFilters((f:any)=>({...f, sort:e.target.value}))}>
              <option value="recent">최신순</option>
              <option value="rating">별점순</option>
              <option value="stt">STT 신뢰도</option>
              <option value="duration">길이</option>
            </select>
            <button className="rounded px-3 py-1.5 text-sm hover:bg-gray-100" onClick={()=>setSmartOpen(true)}>스마트선택</button>
            <button className="rounded px-3 py-1.5 text-sm hover:bg-gray-100" onClick={()=>setDupViewOpen(true)}>중복클러스터</button>
          </div>
        </header>

        <VideoCardList
          items={items}
          selected={selected}
          onToggle={(id)=>setSelected((prev)=> prev.includes(id) ? prev.filter(x=>x!==id) : prev.concat(id))}
          onOpenDetail={(id)=>setOpenDetail(id)}
        />

        <BulkActionsBar selected={selected} onOpenPreflight={()=>setPreflightOpen(true)} onClear={()=>setSelected([])} />
      </section>

      <VideoDetailDrawer videoId={openDetail} onClose={()=>setOpenDetail(null)} />
      <SmartSelectDialog open={smartOpen} onOpenChange={setSmartOpen} onApply={(rule, ids)=>{ setSelected(ids); setSmartOpen(false); }}/>
      <PreflightChecklistModal open={preflightOpen} onOpenChange={setPreflightOpen} videoIds={selected} />
      <DuplicateClusterView open={dupViewOpen} onOpenChange={setDupViewOpen} onPick={(canon)=> { setSelected([canon]); }}/>
    </main>
  );
}