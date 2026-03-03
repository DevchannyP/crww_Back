"use client";
import { useState, useEffect } from "react";
import { useRouter } from "next/navigation";
import { api } from "@/lib/api/client";

export default function WorkflowManager() {
  const router = useRouter();
  const [bookmarks, setBookmarks] = useState<any[]>([]);
  const [sessions, setSessions] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [mounted, setMounted] = useState(false);
  const [activeTab, setActiveTab] = useState<"bookmarks" | "sessions">("bookmarks");
  const [selectedCategory, setSelectedCategory] = useState<string>("");
  const [categories, setCategories] = useState<string[]>([]);

  useEffect(() => {
    setMounted(true);
    if (process.env.NODE_ENV !== "production") {
      console.info("[hydration-debug]", {
        location: typeof window !== "undefined" ? window.location.href : "server",
        mounted: true
      });
    }
    loadData();
  }, [selectedCategory]);

  // 컴포넌트가 활성화될 때마다 데이터 새로고침
  useEffect(() => {
    const interval = setInterval(() => {
      loadData();
    }, 10000); // 10초마다 자동 새로고침

    return () => clearInterval(interval);
  }, [selectedCategory]);

  async function loadData() {
    try {
      setLoading(true);
      const [bookmarksResult, sessionsResult] = await Promise.all([
        api(`/api/bookmarks?userId=default${selectedCategory ? `&category=${selectedCategory}` : ''}`, { method: "GET" }) as any,
        api("/automation/workflow/sessions?userId=default", { method: "GET" }) as any
      ]);

      // 북마크 결과 로그 제거됨

      // API 응답이 data로 래핑되어 있는지 확인
      const bookmarksData = bookmarksResult?.data || bookmarksResult;
      const sessionsData = sessionsResult?.data || sessionsResult;

      if (bookmarksData && bookmarksData.success) {
        setBookmarks(bookmarksData.bookmarks || []);
        setCategories(bookmarksData.categories || []);
        // 북마크 설정 로그 제거됨
      } else {
        console.warn("북마크 로드 실패:", bookmarksData);
        setBookmarks([]);
        setCategories([]);
      }

      if (sessionsData && sessionsData.success) {
        setSessions(sessionsData.sessions || []);
        // 세션 설정 로그 제거됨
      } else {
        console.warn("세션 로드 실패:", sessionsData);
        setSessions([]);
      }
    } catch (error) {
      console.error("데이터 로드 실패:", error);
      setBookmarks([]);
      setSessions([]);
    } finally {
      setLoading(false);
    }
  }

  function startWorkflow(postId: number) {
    router.push(`/automation/workflow?postId=${postId}`);
  }

  function formatDate(dateStr: string): string {
    return new Date(dateStr).toLocaleString('ko-KR');
  }

  function getStatusColor(status: string): string {
    switch (status) {
      case "DRAFT": return "var(--muted)";
      case "SCRIPT_GENERATED": return "var(--info)";
      case "TTS_PROCESSING": return "var(--warning)";
      case "EDITING": return "var(--warning)";
      case "COMPLETED": return "var(--success)";
      case "FAILED": return "var(--danger)";
      default: return "var(--muted)";
    }
  }

  function getStatusText(status: string): string {
    switch (status) {
      case "DRAFT": return "초안";
      case "SCRIPT_GENERATED": return "대본 생성됨";
      case "TTS_PROCESSING": return "TTS 처리 중";
      case "EDITING": return "편집 중";
      case "COMPLETED": return "완료";
      case "FAILED": return "실패";
      default: return status;
    }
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

  if (!mounted) {
    return (
      <div style={{ textAlign: 'center', padding: 'var(--space-6)', color: 'var(--muted)' }} data-hydration-placeholder>
        Loading workflow manager...
      </div>
    );
  }

  if (loading) {
    return (
      <div style={{ textAlign: 'center', padding: 'var(--space-10)', color: 'var(--muted)' }}>
        <div style={{ marginBottom: 'var(--space-3)', fontSize: '24px' }}>⏳</div>
        <div>데이터를 불러오고 있습니다...</div>
      </div>
    );
  }

  return (
    <div>
      <div style={{ marginBottom: 'var(--space-5)' }}>
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 'var(--space-4)' }}>
          <h3 style={{ fontSize: '20px', fontWeight: 700, margin: 0, color: 'var(--text)' }}>
            🎯 통합 작업 관리 시스템
          </h3>
          <div style={{ display: 'flex', gap: 'var(--space-2)' }}>
            <button 
              className={`toss-btn ${activeTab === "bookmarks" ? "toss-btn-primary" : "toss-btn-ghost"}`}
              onClick={() => setActiveTab("bookmarks")}
            >
              ⭐ 찜한 콘텐츠 ({bookmarks.length})
            </button>
            <button 
              className={`toss-btn ${activeTab === "sessions" ? "toss-btn-primary" : "toss-btn-ghost"}`}
              onClick={() => setActiveTab("sessions")}
            >
              🎬 작업 세션 ({sessions.length})
            </button>
          </div>
        </div>

        <div style={{ 
          background: 'var(--info-light)', 
          border: '1px solid var(--info)',
          borderRadius: 'var(--radius-lg)',
          padding: 'var(--space-4)',
          marginBottom: 'var(--space-4)'
        }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-3)' }}>
            <div style={{ fontSize: '24px' }}>💡</div>
            <div>
              <div style={{ fontWeight: 600, color: 'var(--info)', marginBottom: 'var(--space-1)' }}>
                통합 작업 시스템 사용법
              </div>
              <div style={{ fontSize: '14px', color: 'var(--text-secondary)', lineHeight: 1.5 }}>
                <strong>1단계:</strong> 수집된 콘텐츠에서 원하는 영상을 찜하기 → 
                <strong>2단계:</strong> 찜한 콘텐츠에서 "작업 시작" 클릭 → 
                <strong>3단계:</strong> 대본 생성 → TTS & 편집 자동화 완료!
              </div>
            </div>
          </div>
        </div>

        {activeTab === "bookmarks" && (
          <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-3)', marginBottom: 'var(--space-4)' }}>
            <select 
              className="toss-select"
              style={{ width: 'auto', minWidth: '140px' }}
              value={selectedCategory}
              onChange={(e) => setSelectedCategory(e.target.value)}
            >
              <option value="">🔍 전체 카테고리</option>
              {categories.map(category => (
                <option key={category} value={category}>
                  {getCategoryColors(category).emoji} {category}
                </option>
              ))}
            </select>
            
            <button 
              className="toss-btn toss-btn-outline"
              onClick={loadData}
            >
              🔄 새로고침
            </button>
          </div>
        )}
      </div>

      {activeTab === "bookmarks" && (
        <div>
          {bookmarks.length === 0 ? (
            <div style={{ 
              textAlign: 'center', 
              padding: 'var(--space-10)', 
              color: 'var(--muted)',
              background: 'var(--surface)',
              border: '1px solid var(--border)',
              borderRadius: 'var(--radius-lg)'
            }}>
              <div style={{ marginBottom: 'var(--space-3)', fontSize: '48px', opacity: 0.3 }}>⭐</div>
              <div style={{ fontWeight: 600, marginBottom: 'var(--space-2)' }}>아직 찜한 콘텐츠가 없습니다</div>
              <div style={{ fontSize: '13px', marginBottom: 'var(--space-3)' }}>
                '수집된 콘텐츠' 탭에서 마음에 드는 영상을 찜해보세요!
              </div>
              <button 
                className="toss-btn toss-btn-primary"
                onClick={() => window.location.href = '/automation'}
                style={{ fontSize: '14px', padding: '10px 20px' }}
              >
                📱 수집된 콘텐츠로 이동
              </button>
            </div>
          ) : (
            <div style={{ display: 'grid', gap: 'var(--space-4)' }}>
              {bookmarks.map((bookmark: any) => {
                const post = bookmark.post;
                const categoryStyle = getCategoryColors(post.category);
                
                return (
                  <div 
                    key={bookmark.id} 
                    style={{
                      background: 'var(--surface)',
                      border: '1px solid var(--border)',
                      borderRadius: 'var(--radius-lg)',
                      padding: 'var(--space-4)',
                      transition: 'transform var(--duration) var(--easing), box-shadow var(--duration) var(--easing)'
                    }}
                    onMouseEnter={(e) => {
                      e.currentTarget.style.transform = 'translateY(-1px)';
                      e.currentTarget.style.boxShadow = '0 8px 24px rgba(0,0,0,.08)';
                    }}
                    onMouseLeave={(e) => {
                      e.currentTarget.style.transform = 'translateY(0)';
                      e.currentTarget.style.boxShadow = 'none';
                    }}
                  >
                    <div style={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between' }}>
                      <div style={{ flex: 1, minWidth: 0 }}>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)', marginBottom: 'var(--space-3)' }}>
                          <span 
                            className="toss-badge"
                            style={{
                              background: categoryStyle.bg,
                              color: categoryStyle.color,
                              fontSize: '12px'
                            }}
                          >
                            {categoryStyle.emoji} {post.category}
                          </span>
                          <span style={{ fontSize: '12px', color: 'var(--muted)', fontWeight: 600 }}>
                            r/{post.subreddit}
                          </span>
                          <span 
                            className="toss-badge"
                            style={{
                              background: 'rgba(245,158,11,.15)',
                              color: 'var(--warning)',
                              fontSize: '12px',
                              fontWeight: 600,
                              border: '1px solid rgba(245,158,11,.3)'
                            }}
                          >
                            ⭐ 찜됨
                          </span>
                          {bookmark.priority > 5 && (
                            <span 
                              className="toss-badge"
                              style={{
                                background: 'rgba(239,68,68,.12)',
                                color: 'var(--danger)',
                                fontSize: '11px'
                              }}
                            >
                              🔥 우선순위
                            </span>
                          )}
                        </div>
                        
                        <h4 style={{ 
                          fontSize: '15px', 
                          fontWeight: 600, 
                          color: 'var(--text)', 
                          margin: '0 0 var(--space-2) 0',
                          lineHeight: 1.4
                        }}>
                          {post.title}
                        </h4>
                        
                        {bookmark.notes && (
                          <p style={{ 
                            fontSize: '13px', 
                            color: 'var(--muted)', 
                            margin: '0 0 var(--space-3) 0',
                            fontStyle: 'italic'
                          }}>
                            📝 {bookmark.notes}
                          </p>
                        )}
                        
                        <div style={{ 
                          display: 'flex', 
                          alignItems: 'center', 
                          gap: 'var(--space-3)', 
                          fontSize: '12px', 
                          color: 'var(--muted)',
                          marginBottom: 'var(--space-2)'
                        }}>
                          <span style={{ color: 'var(--success)', fontWeight: 600 }}>
                            ⬆️ {post.score?.toLocaleString() || 0}점
                          </span>
                          <span style={{ color: 'var(--primary)', fontWeight: 600 }}>
                            💬 {post.numComments || 0}개 댓글
                          </span>
                          <span>🕒 {formatDate(bookmark.createdAt)}</span>
                        </div>
                      </div>
                      
                      <div style={{ marginLeft: 'var(--space-4)', flexShrink: 0, display: 'flex', flexDirection: 'column', gap: 'var(--space-2)' }}>
                        <button
                          className="toss-btn toss-btn-primary"
                          style={{ 
                            fontSize: '14px',
                            padding: '12px 20px',
                            fontWeight: 700,
                            background: 'linear-gradient(135deg, var(--primary), #4f46e5)',
                            border: 'none',
                            boxShadow: '0 4px 12px rgba(37, 99, 255, 0.3)',
                            transform: 'scale(1)',
                            transition: 'all 0.2s ease'
                          }}
                          onClick={() => startWorkflow(post.id)}
                          onMouseEnter={(e) => {
                            e.currentTarget.style.transform = 'scale(1.05)';
                            e.currentTarget.style.boxShadow = '0 6px 20px rgba(37, 99, 255, 0.4)';
                          }}
                          onMouseLeave={(e) => {
                            e.currentTarget.style.transform = 'scale(1)';
                            e.currentTarget.style.boxShadow = '0 4px 12px rgba(37, 99, 255, 0.3)';
                          }}
                        >
                          🎬 작업 시작하기
                        </button>
                        
                        <div style={{ fontSize: '11px', color: 'var(--muted)', textAlign: 'center' }}>
                          우선순위: {bookmark.priority}/10
                        </div>
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      )}

      {activeTab === "sessions" && (
        <div>
          {sessions.length === 0 ? (
            <div style={{ 
              textAlign: 'center', 
              padding: 'var(--space-10)', 
              color: 'var(--muted)',
              background: 'var(--surface)',
              border: '1px solid var(--border)',
              borderRadius: 'var(--radius-lg)'
            }}>
              <div style={{ marginBottom: 'var(--space-3)', fontSize: '48px', opacity: 0.3 }}>🎬</div>
              <div style={{ fontWeight: 600, marginBottom: 'var(--space-2)' }}>아직 진행된 작업 세션이 없습니다</div>
              <div style={{ fontSize: '13px' }}>
                찜한 콘텐츠에서 작업을 시작해보세요!
              </div>
            </div>
          ) : (
            <div style={{ display: 'grid', gap: 'var(--space-4)' }}>
              {sessions.map((session: any) => {
                const post = session.post;
                const categoryStyle = getCategoryColors(post.category);
                
                return (
                  <div 
                    key={session.id} 
                    style={{
                      background: 'var(--surface)',
                      border: '1px solid var(--border)',
                      borderRadius: 'var(--radius-lg)',
                      padding: 'var(--space-4)'
                    }}
                  >
                    <div style={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between' }}>
                      <div style={{ flex: 1, minWidth: 0 }}>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)', marginBottom: 'var(--space-3)' }}>
                          <span 
                            className="toss-badge"
                            style={{
                              background: categoryStyle.bg,
                              color: categoryStyle.color,
                              fontSize: '12px'
                            }}
                          >
                            {categoryStyle.emoji} {post.category}
                          </span>
                          <span 
                            className="toss-badge"
                            style={{
                              background: getStatusColor(session.status) + '20',
                              color: getStatusColor(session.status),
                              fontSize: '12px',
                              fontWeight: 600
                            }}
                          >
                            {getStatusText(session.status)}
                          </span>
                        </div>
                        
                        <h4 style={{ 
                          fontSize: '15px', 
                          fontWeight: 600, 
                          color: 'var(--text)', 
                          margin: '0 0 var(--space-2) 0',
                          lineHeight: 1.4
                        }}>
                          {post.title}
                        </h4>
                        
                        <div style={{ 
                          display: 'flex', 
                          alignItems: 'center', 
                          gap: 'var(--space-3)', 
                          fontSize: '12px', 
                          color: 'var(--muted)',
                          marginBottom: 'var(--space-2)'
                        }}>
                          <span>🕒 생성: {formatDate(session.createdAt)}</span>
                          {session.updatedAt && (
                            <span>🔄 수정: {formatDate(session.updatedAt)}</span>
                          )}
                          {session.completedAt && (
                            <span style={{ color: 'var(--success)', fontWeight: 600 }}>
                              ✅ 완료: {formatDate(session.completedAt)}
                            </span>
                          )}
                        </div>
                        
                        {session.errorMessage && (
                          <div style={{ 
                            background: 'var(--danger-light)',
                            border: '1px solid var(--danger)',
                            borderRadius: 'var(--radius-md)',
                            padding: 'var(--space-2)',
                            marginTop: 'var(--space-2)',
                            fontSize: '12px',
                            color: 'var(--danger)'
                          }}>
                            ❌ {session.errorMessage}
                          </div>
                        )}
                      </div>
                      
                      <div style={{ marginLeft: 'var(--space-4)', flexShrink: 0, display: 'flex', gap: 'var(--space-2)' }}>
                        <button
                          className="toss-btn toss-btn-primary"
                          style={{ 
                            fontSize: '12px',
                            padding: '8px 12px'
                          }}
                          onClick={() => startWorkflow(post.id)}
                        >
                          {session.status === "COMPLETED" ? "🔍 결과 보기" : "🔄 계속하기"}
                        </button>
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      )}

      {(activeTab === "bookmarks" ? bookmarks.length > 0 : sessions.length > 0) && (
        <div style={{ 
          marginTop: 'var(--space-4)', 
          padding: 'var(--space-3)', 
          background: 'rgba(37,99,255,.05)', 
          borderRadius: 'var(--radius-md)',
          border: '1px solid rgba(37,99,255,.1)',
          fontSize: '13px',
          color: 'var(--text)'
        }}>
          💡 <strong>통합 작업 시스템</strong>을 사용하면 Reddit 콘텐츠부터 완성된 영상까지 한 번에 처리할 수 있습니다!
        </div>
      )}
    </div>
  );
}
