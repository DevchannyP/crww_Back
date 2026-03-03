"use client";
import { useState, useEffect } from "react";
import { useRouter } from "next/navigation";
import { api } from "@/lib/api/client";

export default function PostViewer(){
  const router = useRouter();
  const [posts, setPosts] = useState<any[]>([]);
  const [category, setCategory] = useState<string>("all");
  const [folderDate, setFolderDate] = useState<string>("");
  const [folderDates, setFolderDates] = useState<string[]>([]);
  const [loading, setLoading] = useState(true);
  const [bookmarkedPosts, setBookmarkedPosts] = useState<Set<number>>(new Set());

  useEffect(() => {
    fetchFolderDates();
  }, []);

  useEffect(() => {
    fetchPosts();
    fetchBookmarks();
  }, [category, folderDate]);

  async function fetchFolderDates() {
    try {
      const result = await api("/automation/folders", { method: "GET" });
      if (result && typeof result === 'object') {
        const dates = Object.keys(result).sort().reverse(); // 최신 날짜부터
        setFolderDates(dates);
        if (dates.length > 0) {
          setFolderDate(dates[0]); // 가장 최신 날짜를 기본값으로
        }
      }
    } catch (error) {
      console.error("폴더 날짜 조회 실패:", error);
    }
  }

  async function fetchPosts() {
    try {
      let url = "/automation/posts";
      const params = new URLSearchParams();
      
      // 날짜가 선택되면 해당 날짜의 모든 비디오를 표시 (카테고리 필터 무시)
      if (folderDate) {
        params.append("folderDate", folderDate);
        // 날짜 기반 조회시에는 카테고리 필터 적용하지 않음
      } else if (category !== "all") {
        params.append("category", category);
      }
      
      if (params.toString()) {
        url += "?" + params.toString();
      }
      
      const result = await api(url, { method: "GET" });
      setPosts(Array.isArray(result) ? result : []);
    } catch (error) {
      console.error("게시물 조회 실패:", error);
      setPosts([]);
    } finally {
      setLoading(false);
    }
  }

  async function fetchBookmarks() {
    try {
      const result = await api("/api/bookmarks?userId=default", { method: "GET" }) as any;
      
      // 북마크 API 응답 로그 제거됨
      
      // ApiResponse 구조 파싱
      let responseData = result?.data || result;
      
      if (responseData && responseData.success && Array.isArray(responseData.bookmarks)) {
        const bookmarkSet = new Set<number>(
          responseData.bookmarks
            .filter((bookmark: any) => bookmark && bookmark.postId)
            .map((bookmark: any) => Number(bookmark.postId))
        );
        setBookmarkedPosts(bookmarkSet);
        // 북마크 조회 성공 로그 제거됨
      } else {
        // 북마크 빈 응답 로그 제거됨
        setBookmarkedPosts(new Set());
      }
    } catch (error: any) {
      console.error("❌ 북마크 조회 실패:", error);
      setBookmarkedPosts(new Set());
    }
  }

  async function toggleBookmark(post: any, event: React.MouseEvent) {
    event.stopPropagation();
    
    const isCurrentlyBookmarked = bookmarkedPosts.has(post.id);
    const previousBookmarkState = new Set(bookmarkedPosts);
    
    // Optimistic update
    if (isCurrentlyBookmarked) {
      setBookmarkedPosts(prev => {
        const newSet = new Set(prev);
        newSet.delete(post.id);
        return newSet;
      });
    } else {
      setBookmarkedPosts(prev => {
        const newSet = new Set(prev);
        newSet.add(post.id);
        return newSet;
      });
    }
    
    try {
      let result: any;
      
      if (isCurrentlyBookmarked) {
        // 찜하기 해제
        result = await api(`/api/bookmarks/${post.id}?userId=default`, { 
          method: "DELETE"
        });
      } else {
        // 찜하기 추가
        result = await api("/api/bookmarks", {
          method: "POST",
          body: JSON.stringify({
            userId: "default",
            postId: post.id,
            notes: `Bookmarked: ${post.title.substring(0, 50)}`,
            category: post.category || "Others",
            priority: 5
          })
        });
      }
      
      const responseData = result?.data || result;
      
      if (responseData?.success === true) {
        // 성공 알림
        const notification = document.createElement('div');
        notification.style.cssText = `
          position: fixed; top: 20px; right: 20px; z-index: 9999;
          background: ${isCurrentlyBookmarked ? 'var(--danger)' : 'var(--success)'}; 
          color: white; padding: 12px 20px;
          border-radius: 8px; font-size: 14px; font-weight: 600;
          box-shadow: 0 4px 12px rgba(0,0,0,0.15);
        `;
        notification.textContent = isCurrentlyBookmarked ? '📤 찜하기 해제됨' : '⭐ 찜하기 완료!';
        document.body.appendChild(notification);
        setTimeout(() => {
          if (document.body.contains(notification)) {
            document.body.removeChild(notification);
          }
        }, 2000);
        
        // 찜하기 성공 로그 제거됨
      } else {
        throw new Error(responseData?.message || "찜하기 처리에 실패했습니다");
      }
      
    } catch (error: any) {
      // 롤백
      setBookmarkedPosts(previousBookmarkState);
      
      console.error("❌ 찜하기 오류:", error);
      
      // 에러 알림
      const errorNotification = document.createElement('div');
      errorNotification.style.cssText = `
        position: fixed; top: 20px; right: 20px; z-index: 9999;
        background: var(--danger); color: white; padding: 12px 20px;
        border-radius: 8px; font-size: 14px; font-weight: 600;
        box-shadow: 0 4px 12px rgba(0,0,0,0.15);
      `;
      errorNotification.textContent = `❌ ${error.message || '찜하기 처리 실패'} (상태 복원됨)`;
      document.body.appendChild(errorNotification);
      setTimeout(() => {
        if (document.body.contains(errorNotification)) {
          document.body.removeChild(errorNotification);
        }
      }, 3000);
      
      // 백그라운드 동기화
      setTimeout(fetchBookmarks, 1000);
    }
  }

  function openPostDetail(post: any) {
    router.push(`/automation/detail/${post.id}`);
  }

  async function openWorkflow(post: any, event: React.MouseEvent) {
    event.stopPropagation();
    
    // 찜하지 않은 경우 먼저 찜하기
    if (!bookmarkedPosts.has(post.id)) {
      const confirmAdd = confirm(
        "통합 작업을 시작하려면 먼저 이 콘텐츠를 찜해야 합니다.\n\n지금 찜하고 작업을 시작하시겠습니까?"
      );
      
      if (confirmAdd) {
        try {
          const result = await api("/api/bookmarks", {
            method: "POST",
            body: JSON.stringify({
              userId: "default",
              postId: post.id,
              notes: `Workflow: ${post.title.substring(0, 50)}`, // 한글 제거 및 길이 제한
              category: post.category || "Others",
              priority: 8 // 통합작업용은 높은 우선순위
            })
          }) as any;
          
          // API 응답이 data로 래핑되어 있는지 확인
          const responseData = result?.data || result;
          
          if (responseData && responseData.success === true) {
            setBookmarkedPosts(prev => new Set(prev).add(post.id));
            
            // 성공 알림
            const notification = document.createElement('div');
            notification.style.cssText = `
              position: fixed; top: 20px; right: 20px; z-index: 9999;
              background: var(--success); color: white; padding: 12px 20px;
              border-radius: 8px; font-size: 14px; font-weight: 600;
              box-shadow: 0 4px 12px rgba(0,0,0,0.15);
            `;
            notification.textContent = '⭐ 찜하기 완료! 통합작업으로 이동합니다';
            document.body.appendChild(notification);
            setTimeout(() => document.body.removeChild(notification), 2000);
            
            // 잠시 후 작업 페이지로 이동
            setTimeout(() => {
              router.push(`/automation/workflow?postId=${post.id}`);
            }, 500);
          } else {
            console.error("통합작업용 찜하기 실패:", responseData);
            alert("찜하기 실패: " + (responseData?.message || "서버 오류가 발생했습니다"));
          }
        } catch (error: any) {
          console.error("찜하기 실패:", error);
          if (error.status) {
            alert(`찜하기 실패 (${error.status}): ${error.message || "서버 오류가 발생했습니다"}`);
          } else {
            alert("찜하기 중 네트워크 오류가 발생했습니다. 다시 시도해주세요.");
          }
        }
      }
    } else {
      // 이미 찜한 경우 바로 작업 페이지로 이동
      router.push(`/automation/workflow?postId=${post.id}`);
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

  function truncateText(text: string, maxLength: number = 100) {
    if (!text) return "-";
    return text.length > maxLength ? text.substring(0, maxLength) + "..." : text;
  }

  return (
    <div>
      <div style={{ marginBottom: 'var(--space-5)' }}>
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 'var(--space-4)' }}>
          <h3 style={{ fontSize: '20px', fontWeight: 700, margin: 0, color: 'var(--text)' }}>
            📱 수집된 인기 콘텐츠 (3배 향상)
          </h3>
          <button 
            className="toss-btn toss-btn-outline"
            onClick={fetchPosts}
          >
            🔄 새로고침
          </button>
        </div>
        
        <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-3)', flexWrap: 'wrap' }}>
          <select 
            className="toss-select"
            style={{ 
              width: 'auto', 
              minWidth: '140px',
              opacity: folderDate ? 0.5 : 1,
              pointerEvents: folderDate ? 'none' : 'auto'
            }}
            value={category}
            onChange={(e) => setCategory(e.target.value)}
            disabled={!!folderDate}
          >
            <option value="all">🔍 전체 카테고리</option>
            <option value="Comedy">😂 웃긴 콘텐츠</option>
            <option value="Gaming">🎮 게임</option>
            <option value="Animals">🐾 동물</option>
            <option value="Sports">⚽ 스포츠</option>
            <option value="News">📰 뉴스</option>
            <option value="Others">📝 기타</option>
          </select>
          
          {folderDate && (
            <div className="toss-badge" style={{ backgroundColor: 'rgba(0,199,60,.15)', color: 'var(--success)' }}>
              📅 {folderDate.slice(0,4)}/{folderDate.slice(4,6)}/{folderDate.slice(6,8)} 모든 비디오 표시
            </div>
          )}
          
          <select 
            className="toss-select"
            style={{ width: 'auto', minWidth: '140px' }}
            value={folderDate}
            onChange={(e) => setFolderDate(e.target.value)}
          >
            <option value="">📅 전체 날짜</option>
            {folderDates.map(date => (
              <option key={date} value={date}>
                📆 {date.slice(0,4)}/{date.slice(4,6)}/{date.slice(6,8)}
              </option>
            ))}
          </select>
          
          <div className="toss-badge" style={{ backgroundColor: 'rgba(254,229,0,.15)', color: 'var(--text)' }}>
            📊 총 {posts.length}개 콘텐츠
          </div>
        </div>
      </div>

      {loading ? (
        <div style={{ textAlign: 'center', padding: 'var(--space-10)', color: 'var(--muted)' }}>
          <div style={{ marginBottom: 'var(--space-3)', fontSize: '24px' }}>⏳</div>
          <div>콘텐츠 목록을 불러오고 있어요...</div>
        </div>
      ) : (
        <div style={{ display: 'grid', gap: 'var(--space-4)' }}>
          {posts.length === 0 ? (
            <div style={{ 
              textAlign: 'center', 
              padding: 'var(--space-10)', 
              color: 'var(--muted)',
              background: 'var(--surface)',
              border: '1px solid var(--border)',
              borderRadius: 'var(--radius-lg)'
            }}>
              <div style={{ marginBottom: 'var(--space-3)', fontSize: '48px', opacity: 0.3 }}>📭</div>
              <div style={{ fontWeight: 600, marginBottom: 'var(--space-2)' }}>아직 수집된 콘텐츠가 없어요</div>
              <div style={{ fontSize: '13px' }}>
                '자동 제작 시작하기'를 눌러 Reddit에서 인기 콘텐츠를 찾아보세요!
              </div>
            </div>
          ) : (
            posts.map((post: any) => {
              const categoryStyle = getCategoryColors(post.category);
              return (
                <div 
                  key={post.id} 
                  style={{
                    background: 'var(--surface)',
                    border: '1px solid var(--border)',
                    borderRadius: 'var(--radius-lg)',
                    padding: 'var(--space-4)',
                    transition: 'transform var(--duration) var(--easing), box-shadow var(--duration) var(--easing)',
                    cursor: 'pointer'
                  }}
                  onClick={() => openPostDetail(post)}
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
                        {post.hasVideo && (
                          <span 
                            className="toss-badge"
                            style={{
                              background: 'rgba(37,99,255,.12)',
                              color: 'var(--primary)',
                              fontSize: '12px'
                            }}
                          >
                            🎥 영상 포함
                          </span>
                        )}
                        <span style={{ fontSize: '12px', color: 'var(--muted)', fontWeight: 600 }}>
                          r/{post.subreddit}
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
                      
                      {post.selfText && (
                        <p style={{ 
                          fontSize: '13px', 
                          color: 'var(--muted)', 
                          margin: '0 0 var(--space-3) 0',
                          lineHeight: 1.5
                        }}>
                          {truncateText(post.selfText, 200)}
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
                        {post.score && (
                          <span style={{ color: 'var(--success)', fontWeight: 600 }}>
                            ⬆️ {post.score.toLocaleString()}점
                          </span>
                        )}
                        {post.numComments && (
                          <span style={{ color: 'var(--primary)', fontWeight: 600 }}>
                            💬 {post.numComments}개 댓글
                          </span>
                        )}
                        {post.upvoteRatio && (
                          <span style={{ color: 'var(--warning)', fontWeight: 600 }}>
                            👍 {Math.round(post.upvoteRatio * 100)}%
                          </span>
                        )}
                        {post.videoDuration && (
                          <span>⏱️ {Math.floor(post.videoDuration / 60)}:{(post.videoDuration % 60).toString().padStart(2, '0')}</span>
                        )}
                      </div>
                      
                      <div style={{ 
                        display: 'flex', 
                        alignItems: 'center', 
                        gap: 'var(--space-3)', 
                        fontSize: '11px', 
                        color: 'var(--muted)'
                      }}>
                        <span>🕒 {new Date(post.createdAt).toLocaleString('ko-KR')}</span>
                        {post.folderDate && (
                          <span>📂 {post.folderDate.slice(0,4)}/{post.folderDate.slice(4,6)}/{post.folderDate.slice(6,8)}</span>
                        )}
                        {(post.downloadPath || post.fileName) && (
                          <span style={{ color: 'var(--success)', fontWeight: 600 }}>
                            ✅ 다운로드됨
                          </span>
                        )}
                        {post.source === 'filesystem' && (
                          <span style={{ color: 'var(--warning)', fontWeight: 600 }}>
                            📁 폴더파일
                          </span>
                        )}
                        {post.transcriptPath && (
                          <span style={{ color: 'var(--primary)', fontWeight: 600 }}>
                            📄 Transcript
                          </span>
                        )}
                        {post.gptGeneratedScript && (
                          <span style={{ color: 'var(--warning)', fontWeight: 600 }}>
                            🤖 GPT 스크립트
                          </span>
                        )}
                      </div>
                    </div>
                    
                    <div style={{ marginLeft: 'var(--space-4)', flexShrink: 0, display: 'flex', gap: 'var(--space-2)' }}>
                      {/* 북마크 버튼 */}
                      <button
                        className={`toss-btn ${bookmarkedPosts.has(post.id) ? 'toss-btn-warning' : 'toss-btn-ghost'}`}
                        style={{ 
                          fontSize: '12px',
                          padding: '8px 16px',
                          fontWeight: 600,
                          border: bookmarkedPosts.has(post.id) ? '2px solid var(--warning)' : '1px solid var(--border)',
                          backgroundColor: bookmarkedPosts.has(post.id) ? 'rgba(245,158,11,.15)' : 'var(--surface)',
                          color: bookmarkedPosts.has(post.id) ? 'var(--warning)' : 'var(--text-secondary)',
                          transition: 'all 0.2s ease'
                        }}
                        onClick={(e) => toggleBookmark(post, e)}
                        title={bookmarkedPosts.has(post.id) ? "찜 해제하기" : "이 콘텐츠를 찜하고 통합작업에서 사용하기"}
                        onMouseEnter={(e) => {
                          if (!bookmarkedPosts.has(post.id)) {
                            e.currentTarget.style.backgroundColor = 'rgba(245,158,11,.08)';
                            e.currentTarget.style.color = 'var(--warning)';
                            e.currentTarget.style.borderColor = 'var(--warning)';
                          }
                        }}
                        onMouseLeave={(e) => {
                          if (!bookmarkedPosts.has(post.id)) {
                            e.currentTarget.style.backgroundColor = 'var(--surface)';
                            e.currentTarget.style.color = 'var(--text-secondary)';
                            e.currentTarget.style.borderColor = 'var(--border)';
                          }
                        }}
                      >
                        {bookmarkedPosts.has(post.id) ? '⭐ 찜됨' : '☆ 찜하기'}
                      </button>

                      {/* 통합 작업 버튼 */}
                      <button
                        className={`toss-btn ${bookmarkedPosts.has(post.id) ? 'toss-btn-primary' : 'toss-btn-outline'}`}
                        style={{ 
                          fontSize: '12px',
                          padding: '8px 16px',
                          fontWeight: 600,
                          opacity: bookmarkedPosts.has(post.id) ? 1 : 0.8
                        }}
                        onClick={(e) => openWorkflow(post, e)}
                        title={bookmarkedPosts.has(post.id) ? "통합 작업 시작하기" : "먼저 찜하고 통합 작업 시작하기"}
                      >
                        {bookmarkedPosts.has(post.id) ? '🎬 작업 시작' : '🎯 작업 준비'}
                      </button>

                      {/* 원본 보기 버튼 */}
                      {post.postUrl ? (
                        <a 
                          href={post.postUrl} 
                          target="_blank" 
                          rel="noopener noreferrer"
                          className="toss-btn toss-btn-ghost"
                          style={{ 
                            fontSize: '12px',
                            padding: '8px 12px',
                            textDecoration: 'none'
                          }}
                          onClick={(e) => e.stopPropagation()}
                        >
                          🔗 원본 보기
                        </a>
                      ) : (
                        <button 
                          className="toss-btn toss-btn-ghost"
                          style={{ 
                            fontSize: '12px',
                            padding: '8px 12px',
                            opacity: 0.5,
                            cursor: 'not-allowed'
                          }}
                          disabled
                          title="원본 URL이 없습니다"
                        >
                          🔗 원본 없음
                        </button>
                      )}
                    </div>
                  </div>
                </div>
              );
            })
          )}
        </div>
      )}

      {posts.length > 0 && (
        <div style={{ 
          marginTop: 'var(--space-4)', 
          padding: 'var(--space-4)', 
          background: 'linear-gradient(135deg, rgba(37,99,255,.08), rgba(245,158,11,.08))', 
          borderRadius: 'var(--radius-lg)',
          border: '1px solid rgba(37,99,255,.15)',
          fontSize: '14px',
          color: 'var(--text)'
        }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-3)', marginBottom: 'var(--space-2)' }}>
            <div style={{ fontSize: '24px' }}>🎯</div>
            <div>
              <div style={{ fontWeight: 700, marginBottom: 'var(--space-1)' }}>
                통합 작업 시스템 사용법
              </div>
              <div style={{ fontSize: '13px', color: 'var(--text-secondary)', lineHeight: 1.4 }}>
                <strong>1단계:</strong> 마음에 드는 콘텐츠를 <strong style={{ color: 'var(--warning)' }}>☆ 찜하기</strong> → 
                <strong>2단계:</strong> <strong style={{ color: 'var(--primary)' }}>🎬 작업 시작</strong> 또는 
                <strong style={{ color: 'var(--primary)' }}>'통합 작업'</strong> 탭에서 확인
              </div>
            </div>
          </div>
          <div style={{ fontSize: '12px', color: 'var(--text-secondary)', textAlign: 'center' }}>
            💡 총 <strong>{posts.length}개</strong>의 고품질 콘텐츠 · 
            찜한 콘텐츠 <strong>{bookmarkedPosts.size}개</strong> · 
            클릭하면 상세 정보 확인 가능
          </div>
        </div>
      )}
    </div>
  );
}