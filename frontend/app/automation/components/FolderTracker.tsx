"use client";
import { useState, useEffect } from "react";
import { useRouter } from "next/navigation";
import { api } from "@/lib/api/client";

export default function FolderTracker() {
  const [folderStructure, setFolderStructure] = useState<any>({});
  const [selectedDate, setSelectedDate] = useState<string>("");
  const [dailyStats, setDailyStats] = useState<any>(null);
  const [loading, setLoading] = useState(true);
  const [expandedFolders, setExpandedFolders] = useState<Set<string>>(new Set());
  const [folderVideos, setFolderVideos] = useState<any>({});
  const router = useRouter();

  useEffect(() => {
    fetchFolderStructure();
  }, []);

  useEffect(() => {
    if (selectedDate) {
      fetchDailyStats(selectedDate);
    }
  }, [selectedDate]);

  async function fetchFolderStructure() {
    try {
      const result = await api("/automation/folders", { method: "GET" });
      setFolderStructure(result || {});
      
      // 가장 최신 날짜를 선택
      const dates = Object.keys(result || {}).sort().reverse();
      if (dates.length > 0) {
        setSelectedDate(dates[0]);
      }
    } catch (error) {
      console.error("폴더 구조 조회 실패:", error);
    } finally {
      setLoading(false);
    }
  }

  async function fetchDailyStats(date: string) {
    try {
      const result = await api(`/automation/folders/${date}/stats`, { method: "GET" });
      setDailyStats(result);
    } catch (error) {
      console.error("일간 통계 조회 실패:", error);
      setDailyStats(null);
    }
  }

  async function toggleFolderExpansion(category: string) {
    const folderKey = `${selectedDate}_${category}`;
    
    if (expandedFolders.has(folderKey)) {
      // 폴더 접기
      const newExpanded = new Set(expandedFolders);
      newExpanded.delete(folderKey);
      setExpandedFolders(newExpanded);
    } else {
      // 폴더 펼치기 - 비디오 목록 로드
      if (!folderVideos[folderKey]) {
        await loadFolderVideos(selectedDate, category);
      }
      const newExpanded = new Set(expandedFolders);
      newExpanded.add(folderKey);
      setExpandedFolders(newExpanded);
    }
  }

  async function loadFolderVideos(date: string, category: string) {
    const folderKey = `${date}_${category}`;
    try {
      const result = await api(`/automation/folders/${date}/${category}/videos`, { method: "GET" });
      setFolderVideos((prev: any) => ({
        ...prev,
        [folderKey]: Array.isArray(result) ? result : []
      }));
    } catch (error) {
      console.error("폴더 비디오 조회 실패:", error);
      setFolderVideos((prev: any) => ({
        ...prev,
        [folderKey]: []
      }));
    }
  }

  function openVideoDetail(video: any) {
    router.push(`/automation/detail/${video.id}`);
  }

  function formatDate(dateStr: string) {
    return `${dateStr.slice(0,4)}년 ${dateStr.slice(4,6)}월 ${dateStr.slice(6,8)}일`;
  }

  function getCategoryColors(category: string) {
    const colors = {
      Comedy: { bg: 'rgba(245,158,11,.12)', color: 'var(--warning)', emoji: '😂' },
      Gaming: { bg: 'rgba(139,69,19,.12)', color: '#8b4513', emoji: '🎮' }, 
      Animals: { bg: 'rgba(22,163,74,.12)', color: 'var(--success)', emoji: '🐾' },
      Sports: { bg: 'rgba(37,99,255,.12)', color: 'var(--primary)', emoji: '⚽' },
      News: { bg: 'rgba(239,68,68,.12)', color: 'var(--danger)', emoji: '📰' },
      Others: { bg: 'rgba(107,114,128,.12)', color: 'var(--muted)', emoji: '📝' }
    };
    return colors[category as keyof typeof colors] || colors.Others;
  }

  const dates = Object.keys(folderStructure).sort().reverse();

  return (
    <div>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 'var(--space-5)' }}>
        <h3 style={{ fontSize: '20px', fontWeight: 700, margin: 0, color: 'var(--text)' }}>
          📂 날짜별 폴더 관리 (완전 가시성)
        </h3>
        <button 
          className="toss-btn toss-btn-outline"
          onClick={fetchFolderStructure}
        >
          🔄 새로고침
        </button>
      </div>

      {loading ? (
        <div style={{ textAlign: 'center', padding: 'var(--space-10)', color: 'var(--muted)' }}>
          <div style={{ marginBottom: 'var(--space-3)', fontSize: '24px' }}>⏳</div>
          <div>폴더 구조를 분석하고 있어요...</div>
        </div>
      ) : dates.length === 0 ? (
        <div className="toss-card" style={{ textAlign: 'center', padding: 'var(--space-10)' }}>
          <div style={{ fontSize: '48px', marginBottom: 'var(--space-3)' }}>📁</div>
          <div style={{ fontSize: '18px', fontWeight: 600, marginBottom: 'var(--space-2)' }}>
            아직 생성된 폴더가 없어요
          </div>
          <div style={{ color: 'var(--muted)' }}>
            자동화를 실행하면 날짜별로 정리된 폴더가 생성됩니다
          </div>
        </div>
      ) : (
        <div style={{ display: 'grid', gap: 'var(--space-4)' }}>
          {/* 날짜 선택 */}
          <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-3)', flexWrap: 'wrap' }}>
            <span style={{ fontSize: '14px', fontWeight: 600, color: 'var(--text)' }}>📅 날짜 선택:</span>
            {dates.map(date => (
              <button
                key={date}
                className={`toss-btn ${selectedDate === date ? 'toss-btn-primary' : 'toss-btn-ghost'}`}
                style={{ fontSize: '12px', padding: '8px 12px' }}
                onClick={() => setSelectedDate(date)}
              >
                {formatDate(date)}
              </button>
            ))}
          </div>

          {/* 선택된 날짜의 통계 */}
          {selectedDate && dailyStats && (
            <div className="toss-card">
              <h4 style={{ fontSize: '18px', fontWeight: 600, margin: '0 0 var(--space-4) 0' }}>
                📊 {formatDate(selectedDate)} 통계
              </h4>
              
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: 'var(--space-4)' }}>
                <div style={{ 
                  background: 'rgba(254,229,0,.1)', 
                  padding: 'var(--space-3)', 
                  borderRadius: 'var(--radius-md)',
                  textAlign: 'center'
                }}>
                  <div style={{ fontSize: '24px', fontWeight: 700, color: 'var(--primary)' }}>
                    {dailyStats.total_videos || 0}
                  </div>
                  <div style={{ fontSize: '13px', color: 'var(--text)' }}>총 비디오</div>
                </div>
                
                <div style={{ 
                  background: 'rgba(0,199,60,.1)', 
                  padding: 'var(--space-3)', 
                  borderRadius: 'var(--radius-md)',
                  textAlign: 'center'
                }}>
                  <div style={{ fontSize: '24px', fontWeight: 700, color: 'var(--success)' }}>
                    {Object.keys(dailyStats.categories || {}).length}
                  </div>
                  <div style={{ fontSize: '13px', color: 'var(--text)' }}>카테고리</div>
                </div>
              </div>
            </div>
          )}

          {/* 폴더 구조 */}
          {selectedDate && folderStructure[selectedDate] && (
            <div className="toss-card">
              <h4 style={{ fontSize: '18px', fontWeight: 600, margin: '0 0 var(--space-4) 0' }}>
                🗂️ {formatDate(selectedDate)} 폴더 구조
              </h4>
              
              <div style={{ display: 'grid', gap: 'var(--space-3)' }}>
                {Object.entries(folderStructure[selectedDate]).map(([category, data]: [string, any]) => {
                  const folderKey = `${selectedDate}_${category}`;
                  const isExpanded = expandedFolders.has(folderKey);
                  const videos = folderVideos[folderKey] || [];
                  const categoryStyle = getCategoryColors(category);
                  
                  return (
                    <div key={category} style={{
                      background: 'rgba(0,0,0,.02)',
                      border: '1px solid var(--border)',
                      borderRadius: 'var(--radius-md)',
                      padding: 'var(--space-4)'
                    }}>
                      <div 
                        style={{ 
                          display: 'flex', 
                          alignItems: 'center', 
                          justifyContent: 'space-between', 
                          marginBottom: 'var(--space-3)',
                          cursor: data.videos > 0 ? 'pointer' : 'default'
                        }}
                        onClick={data.videos > 0 ? () => toggleFolderExpansion(category) : undefined}
                      >
                        <h5 style={{ fontSize: '16px', fontWeight: 600, margin: 0, color: 'var(--text)', display: 'flex', alignItems: 'center', gap: 'var(--space-2)' }}>
                          <span>{categoryStyle.emoji}</span>
                          <span>{category}</span>
                          {data.videos > 0 && (
                            <span style={{ fontSize: '14px', color: 'var(--muted)' }}>
                              {isExpanded ? '▼' : '▶'}
                            </span>
                          )}
                        </h5>
                        <span 
                          className={`toss-badge ${data.videos > 0 ? 'toss-btn toss-btn-ghost' : ''}`}
                          style={{ 
                            backgroundColor: data.videos > 0 ? categoryStyle.bg : 'var(--muted)', 
                            color: data.videos > 0 ? categoryStyle.color : 'white',
                            cursor: data.videos > 0 ? 'pointer' : 'default'
                          }}
                        >
                          {data.videos || 0}개 비디오
                        </span>
                      </div>
                    
                    <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: 'var(--space-3)' }}>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)' }}>
                        <span style={{ fontSize: '16px' }}>🎥</span>
                        <div>
                          <div style={{ fontSize: '14px', fontWeight: 600 }}>{data.videos || 0}</div>
                          <div style={{ fontSize: '12px', color: 'var(--muted)' }}>다운로드</div>
                        </div>
                      </div>
                      
                      <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)' }}>
                        <span style={{ fontSize: '16px' }}>📄</span>
                        <div>
                          <div style={{ fontSize: '14px', fontWeight: 600 }}>{data.transcripts || 0}</div>
                          <div style={{ fontSize: '12px', color: 'var(--muted)' }}>Transcript</div>
                        </div>
                      </div>
                      
                      <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)' }}>
                        <span style={{ fontSize: '16px' }}>🤖</span>
                        <div>
                          <div style={{ fontSize: '14px', fontWeight: 600 }}>{data.gpt_scripts || 0}</div>
                          <div style={{ fontSize: '12px', color: 'var(--muted)' }}>GPT 스크립트</div>
                        </div>
                      </div>
                      
                      <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)' }}>
                        <span style={{ fontSize: '16px' }}>🎬</span>
                        <div>
                          <div style={{ fontSize: '14px', fontWeight: 600 }}>{data.davinci_projects || 0}</div>
                          <div style={{ fontSize: '12px', color: 'var(--muted)' }}>DaVinci 프로젝트</div>
                        </div>
                      </div>
                    </div>

                      {/* 비디오 목록 (확장 시에만 표시) */}
                      {isExpanded && (
                        <div style={{ 
                          marginTop: 'var(--space-4)', 
                          borderTop: '1px solid var(--border)', 
                          paddingTop: 'var(--space-4)' 
                        }}>
                          <h6 style={{ fontSize: '14px', fontWeight: 600, margin: '0 0 var(--space-3) 0', color: 'var(--text)' }}>
                            📹 비디오 목록 ({videos.length}개)
                          </h6>
                          
                          {videos.length === 0 ? (
                            <div style={{ textAlign: 'center', padding: 'var(--space-4)', color: 'var(--muted)' }}>
                              이 폴더에는 비디오가 없습니다
                            </div>
                          ) : (
                            <div style={{ display: 'grid', gap: 'var(--space-2)' }}>
                              {videos.map((video: any) => (
                                <div 
                                  key={video.id}
                                  style={{
                                    background: 'var(--surface)',
                                    border: '1px solid var(--border)',
                                    borderRadius: 'var(--radius-md)',
                                    padding: 'var(--space-3)',
                                    cursor: 'pointer',
                                    transition: 'all var(--duration) var(--easing)'
                                  }}
                                  onClick={() => openVideoDetail(video)}
                                  onMouseEnter={(e) => {
                                    e.currentTarget.style.transform = 'translateY(-1px)';
                                    e.currentTarget.style.boxShadow = '0 4px 12px rgba(0,0,0,.1)';
                                  }}
                                  onMouseLeave={(e) => {
                                    e.currentTarget.style.transform = 'translateY(0)';
                                    e.currentTarget.style.boxShadow = 'none';
                                  }}
                                >
                                  <div style={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between' }}>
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
                                        {video.score && video.score > 0 ? (
                                          <span className="toss-badge toss-badge-success" style={{ fontSize: '10px' }}>
                                            ⬆️ {video.score.toLocaleString()}
                                          </span>
                                        ) : (
                                          <span className="toss-badge" style={{ fontSize: '10px' }}>
                                            📁 로컬파일
                                          </span>
                                        )}
                                        {video.numComments && video.numComments > 0 && (
                                          <span className="toss-badge" style={{ fontSize: '10px' }}>
                                            💬 {video.numComments}
                                          </span>
                                        )}
                                        {video.videoDuration && video.videoDuration > 0 ? (
                                          <span className="toss-badge" style={{ fontSize: '10px' }}>
                                            ⏱️ {Math.floor(video.videoDuration / 60)}:{(video.videoDuration % 60).toString().padStart(2, '0')}
                                          </span>
                                        ) : video.fileSize && (
                                          <span className="toss-badge" style={{ fontSize: '10px' }}>
                                            💾 {(video.fileSize / (1024*1024)).toFixed(1)}MB
                                          </span>
                                        )}
                                      </div>
                                      
                                      <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)', marginTop: 'var(--space-2)', fontSize: '11px' }}>
                                        <span style={{ color: 'var(--muted)' }}>r/{video.subreddit}</span>
                                        {video.hasTranscript && <span style={{ color: 'var(--success)' }}>📄</span>}
                                        {video.hasGptScript && <span style={{ color: 'var(--warning)' }}>🤖</span>}
                                      </div>
                                    </div>
                                    
                                    <button 
                                      className="toss-btn toss-btn-outline"
                                      style={{ fontSize: '11px', padding: '6px 10px', marginLeft: 'var(--space-2)' }}
                                      onClick={(e) => {
                                        e.stopPropagation();
                                        openVideoDetail(video);
                                      }}
                                    >
                                      상세보기
                                    </button>
                                  </div>
                                </div>
                              ))}
                            </div>
                          )}
                        </div>
                      )}

                      <div style={{ 
                        marginTop: 'var(--space-3)', 
                        padding: 'var(--space-2)', 
                        background: 'rgba(254,229,0,.05)', 
                        borderRadius: 'var(--radius-sm)',
                        fontSize: '12px',
                        color: 'var(--muted)'
                      }}>
                        💡 완전 자동화: {data.videos}개 비디오 → {data.transcripts}개 스크립트 → {data.gpt_scripts}개 GPT 대본 → {data.davinci_projects}개 편집 프로젝트
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
          )}

          {/* 전체 요약 */}
          {dates.length > 0 && (
            <div className="toss-card" style={{ background: 'rgba(254,229,0,.05)' }}>
              <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-3) 0' }}>
                📈 전체 폴더 요약
              </h4>
              
              <div style={{ fontSize: '14px', lineHeight: 1.6, color: 'var(--text)' }}>
                <div style={{ marginBottom: 'var(--space-2)' }}>
                  🗓️ <strong>{dates.length}개 날짜</strong>에 걸쳐 콘텐츠가 수집되었어요
                </div>
                <div style={{ marginBottom: 'var(--space-2)' }}>
                  📂 각 날짜별로 <strong>완전히 분리된 폴더 구조</strong>로 관리되고 있습니다
                </div>
                <div style={{ fontSize: '12px', color: 'var(--muted)' }}>
                  💾 모든 파일은 카테고리별 → 타입별로 정확히 분류되어 저장됩니다
                </div>
              </div>
            </div>
          )}

        </div>
      )}
    </div>
  );
}