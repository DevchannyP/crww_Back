"use client";
import { useState, useEffect } from "react";
import { api } from "@/lib/api/client";
import VideoDetailPage from "./VideoDetailPage";

interface VideoItem {
  id: number;
  title: string;
  category: string;
  folderDate: string;
  score: number;
  numComments: number;
  videoDuration: number;
  subreddit: string;
  hasTranscript: boolean;
  downloadPath: string;
  fileName: string;
  filePath: string;
  fileSize: number;
  transcriptPath: string;
  transcriptPreview: string;
  transcriptLength: number;
  ttsProcessed: boolean;
}

interface EditableVideo {
  id: number;
  title: string;
  category: string;
  folderDate: string;
  score: number;
  numComments: number;
  videoDuration: number;
  subreddit: string;
  ttsEnhancedPath: string;
  hasSubtitles: boolean;
  fileSize: number;
  fileSizeMB: number;
}

interface ProcessedVideo {
  id: number;
  title: string;
  category: string;
  folderDate: string;
  originalPath: string;
  enhancedPath: string;
  subtitlePath: string;
  hasDavinciScript: boolean;
}

interface FinalVideo {
  id: number;
  fileName: string;
  filePath: string;
  fileSize: number;
  fileSizeMB: number;
  date: string;
  category: string;
  title: string;
  subreddit?: string;
  author?: string;
  score?: number;
  numComments?: number;
  upvoteRatio?: number;
  videoDuration?: number;
  lastModified: number;
  source: string;
  hasOriginal?: boolean;
  hasTtsVersion?: boolean;
  hasSubtitles?: boolean;
}

interface FinalVideoLibrary {
  videos: FinalVideo[];
  totalCount: number;
  dailyCounts: Record<string, number>;
  categoryCounts: Record<string, number>;
  dailySizes: Record<string, number>;
  totalSizeGB: number;
}

export default function TtsStPipelineControl() {
  const [availableVideos, setAvailableVideos] = useState<VideoItem[]>([]);
  const [processedVideos, setProcessedVideos] = useState<ProcessedVideo[]>([]);
  const [editableVideos, setEditableVideos] = useState<EditableVideo[]>([]);
  const [finalVideoLibrary, setFinalVideoLibrary] = useState<FinalVideoLibrary | null>(null);
  const [selectedVideoIds, setSelectedVideoIds] = useState<number[]>([]);
  const [selectedEditableIds, setSelectedEditableIds] = useState<number[]>([]);
  const [selectedFinalIds, setSelectedFinalIds] = useState<number[]>([]);
  const [isProcessing, setIsProcessing] = useState(false);
  const [isEditing, setIsEditing] = useState(false);
  const [isManaging, setIsManaging] = useState(false);
  const [message, setMessage] = useState<string>("");
  const [loading, setLoading] = useState(true);
  const [activeTab, setActiveTab] = useState<"select" | "editing" | "final">("select");
  const [filterDate, setFilterDate] = useState<string>("");
  const [filterCategory, setFilterCategory] = useState<string>("");
  const [finalFilterDate, setFinalFilterDate] = useState<string>("");
  const [finalFilterCategory, setFinalFilterCategory] = useState<string>("");
  const [folderStructure, setFolderStructure] = useState<any>({});
  const [selectedVideoDetail, setSelectedVideoDetail] = useState<number | null>(null);
  const [editingOptions, setEditingOptions] = useState({
    addIntroOutro: false,
    enhanceAudio: true,
    addTransitions: false,
    quality: "high"
  });

  useEffect(() => {
    loadAvailableVideos();
    loadProcessedVideos();
    loadEditableVideos();
    loadFinalVideoLibrary();
  }, []);

  useEffect(() => {
    loadAvailableVideos();
  }, [filterDate, filterCategory]);

  useEffect(() => {
    loadFinalVideoLibrary();
  }, [finalFilterDate, finalFilterCategory]);

  async function loadAvailableVideos() {
    try {
      const params = new URLSearchParams();
      if (filterDate) params.append("folderDate", filterDate);
      if (filterCategory) params.append("category", filterCategory);
      
      const result = await api(`/automation/tts-stt/available-videos?${params}`, { method: "GET" });
      setAvailableVideos((result as any).videos || []);
      setFolderStructure((result as any).folderStructure || {});
    } catch (error) {
      console.error("사용 가능한 비디오 로드 실패:", error);
    } finally {
      setLoading(false);
    }
  }

  async function loadProcessedVideos() {
    try {
      const params = filterDate ? `?folderDate=${filterDate}` : "";
      const result = await api(`/automation/tts-stt/processed${params}`, { method: "GET" });
      setProcessedVideos((result as any).processedVideos || []);
    } catch (error) {
      console.error("처리된 비디오 로드 실패:", error);
    }
  }

  async function loadEditableVideos() {
    try {
      const params = new URLSearchParams();
      if (filterDate) params.append("folderDate", filterDate);
      if (filterCategory) params.append("category", filterCategory);
      
      const result = await api(`/automation/editing/available-videos?${params}`, { method: "GET" });
      setEditableVideos((result as any).videos || []);
    } catch (error) {
      console.error("편집 가능한 비디오 로드 실패:", error);
    }
  }

  async function loadFinalVideoLibrary() {
    try {
      const params = new URLSearchParams();
      if (finalFilterDate) params.append("filterDate", finalFilterDate);
      if (finalFilterCategory) params.append("filterCategory", finalFilterCategory);
      
      const result = await api(`/automation/final-videos/library?${params}`, { method: "GET" });
      setFinalVideoLibrary(result as FinalVideoLibrary);
    } catch (error) {
      console.error("최종 비디오 라이브러리 로드 실패:", error);
      setFinalVideoLibrary(null);
    }
  }

  async function runTtsStPipeline() {
    if (selectedVideoIds.length === 0) {
      setMessage("😅 처리할 비디오를 선택해주세요");
      return;
    }

    setIsProcessing(true);
    setMessage(`🚀 TTS/STT 파이프라인 시작... ${selectedVideoIds.length}개 비디오 처리 중`);

    try {
      const result = await api("/automation/tts-stt/run", { 
        method: "POST",
        body: JSON.stringify({ videoIds: selectedVideoIds }),
        headers: { "Content-Type": "application/json" }
      });
      
      setMessage("✨ " + ((result as any).message || "TTS/STT 파이프라인이 시작되었습니다! '📊 진행 상황'에서 확인하세요."));
      
      // 선택 초기화
      setSelectedVideoIds([]);
      
      // 리스트 새로고침 (처리 시작된 비디오들은 목록에서 제거될 수 있음)
      setTimeout(() => {
        loadAvailableVideos();
        loadProcessedVideos();
        loadEditableVideos();
      }, 2000);
      
    } catch (error: any) {
      setMessage("😅 파이프라인 시작 실패: " + (error.message || "다시 시도해주세요"));
    } finally {
      setIsProcessing(false);
    }
  }

  async function runVideoEditing() {
    if (selectedEditableIds.length === 0) {
      setMessage("😅 편집할 비디오를 선택해주세요");
      return;
    }

    setIsEditing(true);
    setMessage(`🎬 편집 자동화 시작... ${selectedEditableIds.length}개 비디오 편집 중`);

    try {
      const result = await api("/automation/editing/run", { 
        method: "POST",
        body: JSON.stringify({ 
          videoIds: selectedEditableIds,
          editingOptions: editingOptions 
        }),
        headers: { "Content-Type": "application/json" }
      });
      
      setMessage("✨ " + ((result as any).message || "편집 자동화가 시작되었습니다! '📊 진행 상황'에서 확인하세요."));
      
      // 선택 초기화
      setSelectedEditableIds([]);
      
      // 리스트 새로고침
      setTimeout(() => {
        loadEditableVideos();
        loadProcessedVideos();
      }, 2000);
      
    } catch (error: any) {
      setMessage("😅 편집 자동화 시작 실패: " + (error.message || "다시 시도해주세요"));
    } finally {
      setIsEditing(false);
    }
  }

  async function stopTtsStPipeline() {
    setMessage("⛔ TTS/STT 파이프라인을 중지하고 있습니다...");
    
    try {
      const result = await api("/automation/tts-stt/stop", { method: "POST" });
      setMessage("🛑 " + ((result as any).message || "TTS/STT 파이프라인이 중지되었습니다."));
    } catch (error: any) {
      setMessage("😅 중지 요청 중 문제가 생겼어요: " + (error.message || "다시 시도해주세요"));
    }
  }

  async function stopVideoEditing() {
    setMessage("⛔ 편집 자동화를 중지하고 있습니다...");
    
    try {
      const result = await api("/automation/editing/stop", { method: "POST" });
      setMessage("🛑 " + ((result as any).message || "편집 자동화가 중지되었습니다."));
    } catch (error: any) {
      setMessage("😅 편집 중지 요청 중 문제가 생겼어요: " + (error.message || "다시 시도해주세요"));
    }
  }

  function toggleVideoSelection(videoId: number) {
    setSelectedVideoIds(prev => 
      prev.includes(videoId) 
        ? prev.filter(id => id !== videoId)
        : [...prev, videoId]
    );
  }

  function toggleEditableVideoSelection(videoId: number) {
    setSelectedEditableIds(prev => 
      prev.includes(videoId) 
        ? prev.filter(id => id !== videoId)
        : [...prev, videoId]
    );
  }

  function selectAllVideos() {
    if (selectedVideoIds.length === availableVideos.length) {
      setSelectedVideoIds([]);
    } else {
      setSelectedVideoIds(availableVideos.map(v => v.id));
    }
  }

  function selectAllEditableVideos() {
    if (selectedEditableIds.length === editableVideos.length) {
      setSelectedEditableIds([]);
    } else {
      setSelectedEditableIds(editableVideos.map(v => v.id));
    }
  }

  function toggleFinalVideoSelection(videoId: number) {
    setSelectedFinalIds(prev => 
      prev.includes(videoId) 
        ? prev.filter(id => id !== videoId)
        : [...prev, videoId]
    );
  }

  function selectAllFinalVideos() {
    if (!finalVideoLibrary?.videos) return;
    
    if (selectedFinalIds.length === finalVideoLibrary.videos.length) {
      setSelectedFinalIds([]);
    } else {
      setSelectedFinalIds(finalVideoLibrary.videos.map(v => v.id));
    }
  }

  async function organizeFinalVideoLibrary() {
    setIsManaging(true);
    setMessage("📦 비디오 라이브러리 정리 중...");

    try {
      const result = await api("/automation/final-videos/organize", { method: "POST" });
      setMessage("✨ " + ((result as any).message || "라이브러리 정리가 완료되었습니다!"));
      
      // 라이브러리 새로고침
      setTimeout(() => {
        loadFinalVideoLibrary();
      }, 1000);
      
    } catch (error: any) {
      setMessage("😅 라이브러리 정리 실패: " + (error.message || "다시 시도해주세요"));
    } finally {
      setIsManaging(false);
    }
  }

  async function exportVideoMetadata() {
    if (selectedFinalIds.length === 0) {
      setMessage("😅 내보낼 비디오를 선택해주세요");
      return;
    }

    setIsManaging(true);
    setMessage(`📤 메타데이터 내보내기 중... ${selectedFinalIds.length}개 비디오`);

    try {
      const result = await api("/automation/final-videos/export", { 
        method: "POST",
        body: JSON.stringify({ videoIds: selectedFinalIds }),
        headers: { "Content-Type": "application/json" }
      });
      
      if ((result as any).success) {
        setMessage(`✨ 메타데이터 내보내기 완료! ${(result as any).exportedCount}개 파일 → ${(result as any).exportPath}`);
        setSelectedFinalIds([]);
      } else {
        setMessage("😅 " + (result as any).error);
      }
      
    } catch (error: any) {
      setMessage("😅 메타데이터 내보내기 실패: " + (error.message || "다시 시도해주세요"));
    } finally {
      setIsManaging(false);
    }
  }

  async function deleteSelectedVideos(deleteSourceFiles: boolean = false) {
    if (selectedFinalIds.length === 0) {
      setMessage("😅 삭제할 비디오를 선택해주세요");
      return;
    }

    if (!confirm(`선택된 ${selectedFinalIds.length}개 비디오를 ${deleteSourceFiles ? '소스 파일과 함께 ' : ''}삭제하시겠습니까?`)) {
      return;
    }

    setIsManaging(true);
    setMessage(`🗑️ 비디오 삭제 중... ${selectedFinalIds.length}개`);

    try {
      const result = await api("/automation/final-videos/delete", { 
        method: "DELETE",
        body: JSON.stringify({ 
          videoIds: selectedFinalIds, 
          deleteSourceFiles: deleteSourceFiles 
        }),
        headers: { "Content-Type": "application/json" }
      });
      
      if ((result as any).success) {
        setMessage("✨ " + ((result as any).message || "선택된 비디오가 삭제되었습니다."));
        setSelectedFinalIds([]);
        
        // 라이브러리 새로고침
        setTimeout(() => {
          loadFinalVideoLibrary();
        }, 1000);
      } else {
        setMessage("😅 " + (result as any).error);
      }
      
    } catch (error: any) {
      setMessage("😅 비디오 삭제 실패: " + (error.message || "다시 시도해주세요"));
    } finally {
      setIsManaging(false);
    }
  }

  function formatDuration(seconds: number): string {
    if (!seconds || seconds <= 0) return "알 수 없음";
    const minutes = Math.floor(seconds / 60);
    const remainingSeconds = seconds % 60;
    return `${minutes}:${remainingSeconds.toString().padStart(2, '0')}`;
  }

  // 새로고침 함수
  function refreshAllData() {
    loadAvailableVideos();
    loadProcessedVideos();
    loadEditableVideos();
    loadFinalVideoLibrary();
  }

  // 날짜 및 카테고리 옵션 생성
  const uniqueDates = Array.from(new Set([
    ...availableVideos.map(v => v.folderDate),
    ...editableVideos.map(v => v.folderDate)
  ])).sort().reverse();
  
  const uniqueCategories = Array.from(new Set([
    ...availableVideos.map(v => v.category),
    ...editableVideos.map(v => v.category)
  ])).sort();

  return (
    <div>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 'var(--space-5)' }}>
        <h3 style={{ fontSize: '20px', fontWeight: 700, margin: 0, color: 'var(--text)' }}>
          🎙️ TTS/STT 파이프라인 (Google TTS + Whisper STT)
        </h3>
        <button 
          className="toss-btn toss-btn-outline"
          onClick={refreshAllData}
        >
          🔄 새로고침
        </button>
      </div>

      {/* 설명 섹션 */}
      <div className="toss-card" style={{ marginBottom: 'var(--space-5)', background: 'rgba(37,99,255,.05)' }}>
        <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-3) 0', color: 'var(--primary)' }}>
          🔬 TTS/STT 파이프라인이란?
        </h4>
        <div style={{ fontSize: '14px', lineHeight: 1.6, color: 'var(--text)' }}>
          <div style={{ marginBottom: 'var(--space-2)' }}>
            🎯 <strong>Google Cloud TTS</strong>로 고품질 한국어 내레이션 생성
          </div>
          <div style={{ marginBottom: 'var(--space-2)' }}>
            🎚️ <strong>FFmpeg + 사이드체인 덕킹</strong>으로 원본 오디오와 완벽 믹싱
          </div>
          <div style={{ marginBottom: 'var(--space-2)' }}>
            🤖 <strong>OpenAI Whisper</strong> 병렬 처리로 정확한 자막 생성
          </div>
          <div style={{ fontSize: '12px', color: 'var(--muted)' }}>
            📝 DaVinci Resolve 프로젝트 스크립트까지 자동 생성하여 완전한 편집 자동화를 제공합니다
          </div>
        </div>
      </div>

      {/* 탭 네비게이션 */}
      <div style={{ display: 'flex', marginBottom: 'var(--space-4)', background: 'rgba(0,0,0,.02)', padding: '6px', borderRadius: 'var(--radius-md)' }}>
        <button
          className={`flex-1 py-2 px-4 rounded-lg font-semibold text-sm transition-all duration-200`}
          style={{
            background: activeTab === "select" ? 'var(--surface)' : 'transparent',
            color: activeTab === "select" ? 'var(--text)' : 'var(--muted)',
            boxShadow: activeTab === "select" ? '0 2px 8px rgba(0,0,0,.06)' : 'none'
          }}
          onClick={() => setActiveTab("select")}
        >
          🎬 TTS/STT 대기 ({availableVideos.length}개)
        </button>
        <button
          className={`flex-1 py-2 px-4 rounded-lg font-semibold text-sm transition-all duration-200`}
          style={{
            background: activeTab === "editing" ? 'var(--surface)' : 'transparent',
            color: activeTab === "editing" ? 'var(--text)' : 'var(--muted)',
            boxShadow: activeTab === "editing" ? '0 2px 8px rgba(0,0,0,.06)' : 'none'
          }}
          onClick={() => setActiveTab("editing")}
        >
          ✂️ 편집 자동화 ({editableVideos.length}개)
        </button>
        <button
          className={`flex-1 py-2 px-4 rounded-lg font-semibold text-sm transition-all duration-200`}
          style={{
            background: activeTab === "final" ? 'var(--surface)' : 'transparent',
            color: activeTab === "final" ? 'var(--text)' : 'var(--muted)',
            boxShadow: activeTab === "final" ? '0 2px 8px rgba(0,0,0,.06)' : 'none'
          }}
          onClick={() => setActiveTab("final")}
        >
          🎬 최종 완성 ({finalVideoLibrary?.totalCount || 0}개)
        </button>
      </div>

      {activeTab === "select" && (
        <>
          {/* 필터 섹션 */}
          <div className="toss-card" style={{ marginBottom: 'var(--space-4)' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-3)', flexWrap: 'wrap' }}>
              <span style={{ fontSize: '14px', fontWeight: 600 }}>🔍 필터:</span>
              
              <select
                value={filterDate}
                onChange={(e) => setFilterDate(e.target.value)}
                style={{ 
                  padding: '6px 12px', 
                  borderRadius: 'var(--radius-sm)', 
                  border: '1px solid var(--border)',
                  fontSize: '12px'
                }}
              >
                <option value="">전체 날짜</option>
                {uniqueDates.map(date => (
                  <option key={date} value={date}>
                    {`${date.slice(0,4)}년 ${date.slice(4,6)}월 ${date.slice(6,8)}일`}
                  </option>
                ))}
              </select>

              <select
                value={filterCategory}
                onChange={(e) => setFilterCategory(e.target.value)}
                style={{ 
                  padding: '6px 12px', 
                  borderRadius: 'var(--radius-sm)', 
                  border: '1px solid var(--border)',
                  fontSize: '12px'
                }}
              >
                <option value="">전체 카테고리</option>
                {uniqueCategories.map(category => (
                  <option key={category} value={category}>{category}</option>
                ))}
              </select>

              {(filterDate || filterCategory) && (
                <button 
                  className="toss-btn toss-btn-ghost"
                  style={{ fontSize: '11px', padding: '4px 8px' }}
                  onClick={() => {
                    setFilterDate("");
                    setFilterCategory("");
                  }}
                >
                  필터 초기화
                </button>
              )}
            </div>
          </div>

          {/* 선택/실행 컨트롤 */}
          <div className="toss-card" style={{ marginBottom: 'var(--space-4)' }}>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 'var(--space-3)' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-3)' }}>
                <button
                  className="toss-btn toss-btn-outline"
                  style={{ fontSize: '12px', padding: '6px 12px' }}
                  onClick={selectAllVideos}
                  disabled={availableVideos.length === 0}
                >
                  {selectedVideoIds.length === availableVideos.length ? "전체 해제" : "전체 선택"}
                </button>
                
                <span style={{ fontSize: '13px', color: 'var(--muted)' }}>
                  {selectedVideoIds.length}개 선택됨
                </span>
              </div>

              <div style={{ display: 'flex', gap: 'var(--space-2)' }}>
                <button
                  className={`toss-btn ${selectedVideoIds.length > 0 && !isProcessing ? 'toss-btn-primary' : ''}`}
                  style={{
                    fontSize: '14px',
                    padding: '10px 20px',
                    background: isProcessing ? 'var(--border)' : undefined,
                    color: isProcessing ? 'var(--muted)' : undefined,
                    cursor: (isProcessing || selectedVideoIds.length === 0) ? 'not-allowed' : 'pointer',
                    opacity: selectedVideoIds.length === 0 ? 0.5 : 1
                  }}
                  onClick={runTtsStPipeline}
                  disabled={isProcessing || selectedVideoIds.length === 0}
                >
                  {isProcessing ? (
                    <>
                      <svg style={{ width: '16px', height: '16px', animation: 'spin 1s linear infinite', marginRight: '6px' }} fill="none" viewBox="0 0 24 24">
                        <circle style={{ opacity: 0.25 }} cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4"/>
                        <path style={{ opacity: 0.75 }} fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"/>
                      </svg>
                      TTS/STT 처리 중...
                    </>
                  ) : (
                    <>🎙️ TTS/STT 파이프라인 시작</>
                  )}
                </button>

                <button 
                  className="toss-btn toss-btn-danger"
                  style={{
                    fontSize: '12px',
                    padding: '8px 16px',
                    opacity: isProcessing ? 1 : 0.5,
                    cursor: isProcessing ? 'pointer' : 'not-allowed'
                  }}
                  onClick={stopTtsStPipeline}
                  disabled={!isProcessing}
                >
                  ⛔ 중지
                </button>
              </div>
            </div>

            {message && (
              <div style={{
                padding: 'var(--space-3)',
                borderRadius: 'var(--radius-md)',
                fontSize: '13px',
                fontWeight: 500,
                background: message.startsWith("✨") ? 'rgba(22,163,74,.08)' :
                           message.startsWith("😅") ? 'rgba(239,68,68,.08)' : 'rgba(37,99,255,.08)',
                color: message.startsWith("✨") ? 'var(--success)' :
                       message.startsWith("😅") ? 'var(--danger)' : 'var(--primary)',
                border: `1px solid ${
                  message.startsWith("✨") ? 'rgba(22,163,74,.2)' :
                  message.startsWith("😅") ? 'rgba(239,68,68,.2)' : 'rgba(37,99,255,.2)'
                }`
              }}>
                {message}
              </div>
            )}
          </div>

          {/* 비디오 목록 */}
          {loading ? (
            <div style={{ textAlign: 'center', padding: 'var(--space-10)', color: 'var(--muted)' }}>
              <div style={{ marginBottom: 'var(--space-3)', fontSize: '24px' }}>⏳</div>
              <div>TTS/STT 처리 가능한 비디오를 로드하고 있어요...</div>
            </div>
          ) : availableVideos.length === 0 ? (
            <div className="toss-card" style={{ textAlign: 'center', padding: 'var(--space-10)' }}>
              <div style={{ fontSize: '48px', marginBottom: 'var(--space-3)' }}>🎬</div>
              <div style={{ fontSize: '18px', fontWeight: 600, marginBottom: 'var(--space-2)' }}>
                TTS/STT 처리 가능한 비디오가 없어요
              </div>
              <div style={{ color: 'var(--muted)', lineHeight: 1.5 }}>
                Reddit 자동화를 먼저 실행하여 비디오를 다운로드하고<br/>
                transcript가 생성된 비디오만 TTS/STT 처리가 가능합니다
              </div>
            </div>
          ) : (
            <div className="toss-card">
              <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-4) 0' }}>
                📹 처리 가능한 비디오 목록 ({availableVideos.length}개)
              </h4>
              
              <div style={{ display: 'grid', gap: 'var(--space-3)' }}>
                {availableVideos.map((video) => (
                  <div 
                    key={video.id}
                    style={{
                      border: selectedVideoIds.includes(video.id) ? '2px solid var(--primary)' : '1px solid var(--border)',
                      borderRadius: 'var(--radius-md)',
                      padding: 'var(--space-3)',
                      cursor: 'pointer',
                      background: selectedVideoIds.includes(video.id) ? 'rgba(37,99,255,.05)' : 'var(--surface)',
                      transition: 'all var(--duration) var(--easing)'
                    }}
                    onClick={() => toggleVideoSelection(video.id)}
                    onDoubleClick={() => setSelectedVideoDetail(video.id)}
                    title="더블클릭으로 상세 페이지 열기"
                  >
                    <div style={{ display: 'flex', alignItems: 'flex-start', gap: 'var(--space-3)' }}>
                      <input
                        type="checkbox"
                        checked={selectedVideoIds.includes(video.id)}
                        onChange={() => toggleVideoSelection(video.id)}
                        style={{ marginTop: '2px' }}
                      />
                      
                      <div style={{ flex: 1, minWidth: 0 }}>
                        <h6 style={{ 
                          fontSize: '14px', 
                          fontWeight: 600, 
                          margin: '0 0 var(--space-2) 0', 
                          color: 'var(--text)',
                          overflow: 'hidden',
                          textOverflow: 'ellipsis',
                          whiteSpace: 'nowrap'
                        }}>
                          {video.title}
                        </h6>
                        
                        <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)', fontSize: '12px', flexWrap: 'wrap' }}>
                          <span className="toss-badge" style={{ fontSize: '10px', background: 'rgba(37,99,255,.1)', color: 'var(--primary)' }}>
                            {video.category}
                          </span>
                          
                          {video.score > 0 && (
                            <span className="toss-badge toss-badge-success" style={{ fontSize: '10px' }}>
                              ⬆️ {video.score.toLocaleString()}
                            </span>
                          )}
                          
                          {video.numComments > 0 && (
                            <span className="toss-badge" style={{ fontSize: '10px' }}>
                              💬 {video.numComments}
                            </span>
                          )}
                          
                          <span className="toss-badge" style={{ fontSize: '10px' }}>
                            ⏱️ {formatDuration(video.videoDuration)}
                          </span>

                          {video.hasTranscript ? (
                            <span className="toss-badge toss-badge-success" style={{ fontSize: '10px' }}>
                              📄 Transcript 준비됨
                            </span>
                          ) : (
                            <span className="toss-badge" style={{ fontSize: '10px', background: 'rgba(245,158,11,.1)', color: 'var(--warning)' }}>
                              📄 Transcript 없음
                            </span>
                          )}
                        </div>
                        
                        <div style={{ marginTop: 'var(--space-2)', fontSize: '11px', color: 'var(--muted)' }}>
                          r/{video.subreddit} • {video.folderDate.slice(0,4)}.{video.folderDate.slice(4,6)}.{video.folderDate.slice(6,8)}
                        </div>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}
        </>
      )}

      {activeTab === "editing" && (
        <>
          {/* 편집 옵션 설정 */}
          <div className="toss-card" style={{ marginBottom: 'var(--space-4)' }}>
            <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-3) 0' }}>
              🎛️ 편집 옵션 설정
            </h4>
            
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: 'var(--space-3)' }}>
              <label style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)' }}>
                <input
                  type="checkbox"
                  checked={editingOptions.addIntroOutro}
                  onChange={(e) => setEditingOptions(prev => ({ ...prev, addIntroOutro: e.target.checked }))}
                />
                <span style={{ fontSize: '14px' }}>🎭 인트로/아웃트로 추가</span>
              </label>
              
              <label style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)' }}>
                <input
                  type="checkbox"
                  checked={editingOptions.enhanceAudio}
                  onChange={(e) => setEditingOptions(prev => ({ ...prev, enhanceAudio: e.target.checked }))}
                />
                <span style={{ fontSize: '14px' }}>🎵 오디오 향상</span>
              </label>
              
              <label style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)' }}>
                <input
                  type="checkbox"
                  checked={editingOptions.addTransitions}
                  onChange={(e) => setEditingOptions(prev => ({ ...prev, addTransitions: e.target.checked }))}
                />
                <span style={{ fontSize: '14px' }}>✨ 전환 효과</span>
              </label>
              
              <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)' }}>
                <span style={{ fontSize: '14px' }}>📺 품질:</span>
                <select
                  value={editingOptions.quality}
                  onChange={(e) => setEditingOptions(prev => ({ ...prev, quality: e.target.value }))}
                  style={{ 
                    padding: '4px 8px', 
                    borderRadius: 'var(--radius-sm)', 
                    border: '1px solid var(--border)',
                    fontSize: '12px'
                  }}
                >
                  <option value="high">고품질</option>
                  <option value="medium">중품질</option>
                  <option value="low">저품질</option>
                </select>
              </div>
            </div>
          </div>

          {/* 편집 제어 섹션 */}
          <div className="toss-card" style={{ marginBottom: 'var(--space-4)' }}>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 'var(--space-3)' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-3)' }}>
                <button
                  className="toss-btn toss-btn-outline"
                  style={{ fontSize: '12px', padding: '6px 12px' }}
                  onClick={selectAllEditableVideos}
                  disabled={editableVideos.length === 0}
                >
                  {selectedEditableIds.length === editableVideos.length ? "전체 해제" : "전체 선택"}
                </button>
                
                <span style={{ fontSize: '13px', color: 'var(--muted)' }}>
                  {selectedEditableIds.length}개 선택됨
                </span>
              </div>

              <div style={{ display: 'flex', gap: 'var(--space-2)' }}>
                <button
                  className={`toss-btn ${selectedEditableIds.length > 0 && !isEditing ? 'toss-btn-primary' : ''}`}
                  style={{
                    fontSize: '14px',
                    padding: '10px 20px',
                    background: isEditing ? 'var(--border)' : undefined,
                    color: isEditing ? 'var(--muted)' : undefined,
                    cursor: (isEditing || selectedEditableIds.length === 0) ? 'not-allowed' : 'pointer',
                    opacity: selectedEditableIds.length === 0 ? 0.5 : 1
                  }}
                  onClick={runVideoEditing}
                  disabled={isEditing || selectedEditableIds.length === 0}
                >
                  {isEditing ? (
                    <>
                      <svg style={{ width: '16px', height: '16px', animation: 'spin 1s linear infinite', marginRight: '6px' }} fill="none" viewBox="0 0 24 24">
                        <circle style={{ opacity: 0.25 }} cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4"/>
                        <path style={{ opacity: 0.75 }} fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"/>
                      </svg>
                      편집 중...
                    </>
                  ) : (
                    <>🎬 편집 자동화 시작</>
                  )}
                </button>

                <button 
                  className="toss-btn toss-btn-danger"
                  style={{
                    fontSize: '12px',
                    padding: '8px 16px',
                    opacity: isEditing ? 1 : 0.5,
                    cursor: isEditing ? 'pointer' : 'not-allowed'
                  }}
                  onClick={stopVideoEditing}
                  disabled={!isEditing}
                >
                  ⛔ 중지
                </button>
              </div>
            </div>

            {message && (
              <div style={{
                padding: 'var(--space-3)',
                borderRadius: 'var(--radius-md)',
                fontSize: '13px',
                fontWeight: 500,
                background: message.startsWith("✨") ? 'rgba(22,163,74,.08)' :
                           message.startsWith("😅") ? 'rgba(239,68,68,.08)' : 'rgba(37,99,255,.08)',
                color: message.startsWith("✨") ? 'var(--success)' :
                       message.startsWith("😅") ? 'var(--danger)' : 'var(--primary)',
                border: `1px solid ${
                  message.startsWith("✨") ? 'rgba(22,163,74,.2)' :
                  message.startsWith("😅") ? 'rgba(239,68,68,.2)' : 'rgba(37,99,255,.2)'
                }`
              }}>
                {message}
              </div>
            )}
          </div>

          {/* 편집 가능한 비디오 목록 */}
          {editableVideos.length === 0 ? (
            <div className="toss-card" style={{ textAlign: 'center', padding: 'var(--space-10)' }}>
              <div style={{ fontSize: '48px', marginBottom: 'var(--space-3)' }}>✂️</div>
              <div style={{ fontSize: '18px', fontWeight: 600, marginBottom: 'var(--space-2)' }}>
                편집 가능한 비디오가 없어요
              </div>
              <div style={{ color: 'var(--muted)', lineHeight: 1.5 }}>
                TTS/STT 처리가 완료된 비디오만 편집할 수 있습니다.<br/>
                먼저 TTS/STT 파이프라인을 실행해주세요.
              </div>
            </div>
          ) : (
            <div className="toss-card">
              <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-4) 0' }}>
                ✂️ 편집 대기 중인 비디오 ({editableVideos.length}개)
              </h4>
              
              <div style={{ display: 'grid', gap: 'var(--space-3)' }}>
                {editableVideos.map((video) => (
                  <div 
                    key={video.id}
                    style={{
                      border: selectedEditableIds.includes(video.id) ? '2px solid var(--primary)' : '1px solid var(--border)',
                      borderRadius: 'var(--radius-md)',
                      padding: 'var(--space-3)',
                      cursor: 'pointer',
                      background: selectedEditableIds.includes(video.id) ? 'rgba(37,99,255,.05)' : 'var(--surface)',
                      transition: 'all var(--duration) var(--easing)'
                    }}
                    onClick={() => toggleEditableVideoSelection(video.id)}
                    onDoubleClick={() => setSelectedVideoDetail(video.id)}
                    title="더블클릭으로 상세 페이지 열기"
                  >
                    <div style={{ display: 'flex', alignItems: 'flex-start', gap: 'var(--space-3)' }}>
                      <input
                        type="checkbox"
                        checked={selectedEditableIds.includes(video.id)}
                        onChange={() => toggleEditableVideoSelection(video.id)}
                        style={{ marginTop: '2px' }}
                      />
                      
                      <div style={{ flex: 1, minWidth: 0 }}>
                        <h6 style={{ 
                          fontSize: '14px', 
                          fontWeight: 600, 
                          margin: '0 0 var(--space-2) 0', 
                          color: 'var(--text)',
                          overflow: 'hidden',
                          textOverflow: 'ellipsis',
                          whiteSpace: 'nowrap'
                        }}>
                          {video.title}
                        </h6>
                        
                        <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)', fontSize: '12px', flexWrap: 'wrap' }}>
                          <span className="toss-badge" style={{ fontSize: '10px', background: 'rgba(37,99,255,.1)', color: 'var(--primary)' }}>
                            {video.category}
                          </span>
                          
                          <span className="toss-badge toss-badge-success" style={{ fontSize: '10px' }}>
                            🎙️ TTS 완료
                          </span>
                          
                          {video.hasSubtitles && (
                            <span className="toss-badge" style={{ fontSize: '10px' }}>
                              📄 자막 있음
                            </span>
                          )}
                          
                          <span className="toss-badge" style={{ fontSize: '10px' }}>
                            📁 {video.fileSizeMB.toFixed(1)}MB
                          </span>
                          
                          <span className="toss-badge" style={{ fontSize: '10px' }}>
                            ⏱️ {formatDuration(video.videoDuration)}
                          </span>
                        </div>
                        
                        <div style={{ marginTop: 'var(--space-2)', fontSize: '11px', color: 'var(--muted)' }}>
                          r/{video.subreddit} • {video.folderDate.slice(0,4)}.{video.folderDate.slice(4,6)}.{video.folderDate.slice(6,8)}
                        </div>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}
        </>
      )}

      {activeTab === "final" && (
        <>
          {/* 통계 대시보드 */}
          {finalVideoLibrary && (
            <div className="toss-card" style={{ marginBottom: 'var(--space-4)' }}>
              <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-3) 0' }}>
                📊 최종 비디오 라이브러리 통계
              </h4>
              
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: 'var(--space-3)' }}>
                <div style={{ textAlign: 'center', padding: 'var(--space-3)', background: 'rgba(37,99,255,.05)', borderRadius: 'var(--radius-md)' }}>
                  <div style={{ fontSize: '24px', fontWeight: 700, color: 'var(--primary)' }}>
                    {finalVideoLibrary.totalCount}
                  </div>
                  <div style={{ fontSize: '12px', color: 'var(--muted)' }}>총 비디오</div>
                </div>
                
                <div style={{ textAlign: 'center', padding: 'var(--space-3)', background: 'rgba(22,163,74,.05)', borderRadius: 'var(--radius-md)' }}>
                  <div style={{ fontSize: '24px', fontWeight: 700, color: 'var(--success)' }}>
                    {finalVideoLibrary.totalSizeGB.toFixed(1)}GB
                  </div>
                  <div style={{ fontSize: '12px', color: 'var(--muted)' }}>총 용량</div>
                </div>
                
                <div style={{ textAlign: 'center', padding: 'var(--space-3)', background: 'rgba(245,158,11,.05)', borderRadius: 'var(--radius-md)' }}>
                  <div style={{ fontSize: '24px', fontWeight: 700, color: 'var(--warning)' }}>
                    {Object.keys(finalVideoLibrary.categoryCounts).length}
                  </div>
                  <div style={{ fontSize: '12px', color: 'var(--muted)' }}>카테고리</div>
                </div>
                
                <div style={{ textAlign: 'center', padding: 'var(--space-3)', background: 'rgba(239,68,68,.05)', borderRadius: 'var(--radius-md)' }}>
                  <div style={{ fontSize: '24px', fontWeight: 700, color: 'var(--danger)' }}>
                    {Object.keys(finalVideoLibrary.dailyCounts).length}
                  </div>
                  <div style={{ fontSize: '12px', color: 'var(--muted)' }}>제작일</div>
                </div>
              </div>
            </div>
          )}

          {/* 필터 및 관리 도구 */}
          <div className="toss-card" style={{ marginBottom: 'var(--space-4)' }}>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: 'var(--space-3)' }}>
              {/* 필터 섹션 */}
              <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-3)', flexWrap: 'wrap' }}>
                <span style={{ fontSize: '14px', fontWeight: 600 }}>🔍 필터:</span>
                
                <select
                  value={finalFilterDate}
                  onChange={(e) => setFinalFilterDate(e.target.value)}
                  style={{ 
                    padding: '6px 12px', 
                    borderRadius: 'var(--radius-sm)', 
                    border: '1px solid var(--border)',
                    fontSize: '12px'
                  }}
                >
                  <option value="">전체 날짜</option>
                  {finalVideoLibrary && Object.keys(finalVideoLibrary.dailyCounts).sort().reverse().map(date => (
                    <option key={date} value={date}>
                      {`${date.slice(0,4)}년 ${date.slice(4,6)}월 ${date.slice(6,8)}일 (${finalVideoLibrary.dailyCounts[date]}개)`}
                    </option>
                  ))}
                </select>

                <select
                  value={finalFilterCategory}
                  onChange={(e) => setFinalFilterCategory(e.target.value)}
                  style={{ 
                    padding: '6px 12px', 
                    borderRadius: 'var(--radius-sm)', 
                    border: '1px solid var(--border)',
                    fontSize: '12px'
                  }}
                >
                  <option value="">전체 카테고리</option>
                  {finalVideoLibrary && Object.entries(finalVideoLibrary.categoryCounts).map(([category, count]) => (
                    <option key={category} value={category}>
                      {category} ({count}개)
                    </option>
                  ))}
                </select>

                {(finalFilterDate || finalFilterCategory) && (
                  <button 
                    className="toss-btn toss-btn-ghost"
                    style={{ fontSize: '11px', padding: '4px 8px' }}
                    onClick={() => {
                      setFinalFilterDate("");
                      setFinalFilterCategory("");
                    }}
                  >
                    필터 초기화
                  </button>
                )}
              </div>

              {/* 관리 도구 */}
              <div style={{ display: 'flex', gap: 'var(--space-2)' }}>
                <button
                  className="toss-btn toss-btn-outline"
                  style={{ fontSize: '12px', padding: '6px 12px' }}
                  onClick={organizeFinalVideoLibrary}
                  disabled={isManaging}
                >
                  📦 라이브러리 정리
                </button>
              </div>
            </div>
          </div>

          {/* 선택 및 액션 컨트롤 */}
          {finalVideoLibrary && finalVideoLibrary.videos.length > 0 && (
            <div className="toss-card" style={{ marginBottom: 'var(--space-4)' }}>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: 'var(--space-3)' }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-3)' }}>
                  <button
                    className="toss-btn toss-btn-outline"
                    style={{ fontSize: '12px', padding: '6px 12px' }}
                    onClick={selectAllFinalVideos}
                  >
                    {selectedFinalIds.length === finalVideoLibrary.videos.length ? "전체 해제" : "전체 선택"}
                  </button>
                  
                  <span style={{ fontSize: '13px', color: 'var(--muted)' }}>
                    {selectedFinalIds.length}개 선택됨
                  </span>
                </div>

                <div style={{ display: 'flex', gap: 'var(--space-2)', flexWrap: 'wrap' }}>
                  <button
                    className="toss-btn toss-btn-primary"
                    style={{ fontSize: '12px', padding: '6px 12px', opacity: selectedFinalIds.length === 0 ? 0.5 : 1 }}
                    onClick={exportVideoMetadata}
                    disabled={selectedFinalIds.length === 0 || isManaging}
                  >
                    📤 메타데이터 내보내기
                  </button>
                  
                  <button
                    className="toss-btn toss-btn-warning"
                    style={{ fontSize: '12px', padding: '6px 12px', opacity: selectedFinalIds.length === 0 ? 0.5 : 1 }}
                    onClick={() => deleteSelectedVideos(false)}
                    disabled={selectedFinalIds.length === 0 || isManaging}
                  >
                    🗑️ DB에서 삭제
                  </button>
                  
                  <button
                    className="toss-btn toss-btn-danger"
                    style={{ fontSize: '12px', padding: '6px 12px', opacity: selectedFinalIds.length === 0 ? 0.5 : 1 }}
                    onClick={() => deleteSelectedVideos(true)}
                    disabled={selectedFinalIds.length === 0 || isManaging}
                  >
                    💀 파일까지 삭제
                  </button>
                </div>
              </div>

              {message && (
                <div style={{
                  padding: 'var(--space-3)',
                  borderRadius: 'var(--radius-md)',
                  fontSize: '13px',
                  fontWeight: 500,
                  marginTop: 'var(--space-3)',
                  background: message.startsWith("✨") ? 'rgba(22,163,74,.08)' :
                             message.startsWith("😅") ? 'rgba(239,68,68,.08)' : 'rgba(37,99,255,.08)',
                  color: message.startsWith("✨") ? 'var(--success)' :
                         message.startsWith("😅") ? 'var(--danger)' : 'var(--primary)',
                  border: `1px solid ${
                    message.startsWith("✨") ? 'rgba(22,163,74,.2)' :
                    message.startsWith("😅") ? 'rgba(239,68,68,.2)' : 'rgba(37,99,255,.2)'
                  }`
                }}>
                  {message}
                </div>
              )}
            </div>
          )}

          {/* 최종 비디오 라이브러리 목록 */}
          {finalVideoLibrary ? (
            finalVideoLibrary.videos.length === 0 ? (
              <div className="toss-card" style={{ textAlign: 'center', padding: 'var(--space-10)' }}>
                <div style={{ fontSize: '48px', marginBottom: 'var(--space-3)' }}>🎬</div>
                <div style={{ fontSize: '18px', fontWeight: 600, marginBottom: 'var(--space-2)' }}>
                  최종 완성된 비디오가 없어요
                </div>
                <div style={{ color: 'var(--muted)', lineHeight: 1.5 }}>
                  편집 자동화가 완료된 비디오만 여기에 표시됩니다.<br/>
                  먼저 편집 자동화를 실행해주세요.
                </div>
              </div>
            ) : (
              <div className="toss-card">
                <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-4) 0' }}>
                  🎬 최종 완성 비디오 라이브러리 ({finalVideoLibrary.videos.length}개)
                </h4>
                
                <div style={{ display: 'grid', gap: 'var(--space-3)' }}>
                  {finalVideoLibrary.videos.map((video) => (
                    <div 
                      key={video.id}
                      style={{
                        border: selectedFinalIds.includes(video.id) ? '2px solid var(--primary)' : '1px solid var(--border)',
                        borderRadius: 'var(--radius-md)',
                        padding: 'var(--space-3)',
                        cursor: 'pointer',
                        background: selectedFinalIds.includes(video.id) ? 'rgba(37,99,255,.05)' : 'rgba(22,163,74,.03)',
                        transition: 'all var(--duration) var(--easing)'
                      }}
                      onClick={() => toggleFinalVideoSelection(video.id)}
                      onDoubleClick={() => setSelectedVideoDetail(video.id)}
                      title="더블클릭으로 상세 페이지 열기"
                    >
                      <div style={{ display: 'flex', alignItems: 'flex-start', gap: 'var(--space-3)' }}>
                        <input
                          type="checkbox"
                          checked={selectedFinalIds.includes(video.id)}
                          onChange={() => toggleFinalVideoSelection(video.id)}
                          style={{ marginTop: '2px' }}
                        />
                        
                        <div style={{ flex: 1, minWidth: 0 }}>
                          <h6 style={{ 
                            fontSize: '14px', 
                            fontWeight: 600, 
                            margin: '0 0 var(--space-2) 0', 
                            color: 'var(--text)',
                            overflow: 'hidden',
                            textOverflow: 'ellipsis',
                            whiteSpace: 'nowrap'
                          }}>
                            {video.title}
                          </h6>
                          
                          <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)', fontSize: '12px', flexWrap: 'wrap' }}>
                            <span className="toss-badge" style={{ fontSize: '10px', background: 'rgba(37,99,255,.1)', color: 'var(--primary)' }}>
                              {video.category}
                            </span>
                            
                            <span className="toss-badge toss-badge-success" style={{ fontSize: '10px' }}>
                              🎬 최종 완성
                            </span>
                            
                            {video.score && video.score > 0 && (
                              <span className="toss-badge" style={{ fontSize: '10px' }}>
                                ⬆️ {video.score.toLocaleString()}
                              </span>
                            )}
                            
                            <span className="toss-badge" style={{ fontSize: '10px' }}>
                              📁 {video.fileSizeMB.toFixed(1)}MB
                            </span>
                            
                            {video.videoDuration && (
                              <span className="toss-badge" style={{ fontSize: '10px' }}>
                                ⏱️ {formatDuration(video.videoDuration)}
                              </span>
                            )}

                            <span className="toss-badge" style={{ 
                              fontSize: '10px', 
                              background: video.source === 'database' ? 'rgba(22,163,74,.1)' : 'rgba(245,158,11,.1)',
                              color: video.source === 'database' ? 'var(--success)' : 'var(--warning)'
                            }}>
                              {video.source === 'database' ? '📊 DB연동' : '📁 파일시스템'}
                            </span>
                          </div>
                          
                          <div style={{ marginTop: 'var(--space-2)', fontSize: '11px', color: 'var(--muted)' }}>
                            {video.subreddit && (
                              <>r/{video.subreddit} • </>
                            )}
                            {video.date.slice(0,4)}.{video.date.slice(4,6)}.{video.date.slice(6,8)}
                            {video.hasOriginal && <> • 🎥 원본있음</>}
                            {video.hasTtsVersion && <> • 🎙️ TTS있음</>}
                            {video.hasSubtitles && <> • 📄 자막있음</>}
                          </div>
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            )
          ) : (
            <div className="toss-card" style={{ textAlign: 'center', padding: 'var(--space-10)' }}>
              <div style={{ fontSize: '48px', marginBottom: 'var(--space-3)' }}>⏳</div>
              <div>최종 비디오 라이브러리를 로드하고 있어요...</div>
            </div>
          )}
        </>
      )}

      {/* 비디오 상세 페이지 모달 */}
      {selectedVideoDetail && (
        <VideoDetailPage 
          videoId={selectedVideoDetail}
          onClose={() => setSelectedVideoDetail(null)}
        />
      )}

      <style jsx>{`
        @keyframes spin {
          from { transform: rotate(0deg); }
          to { transform: rotate(360deg); }
        }
      `}</style>
    </div>
  );
}