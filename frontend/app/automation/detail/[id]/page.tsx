"use client";
import { useState, useEffect } from "react";
import { useRouter, useParams } from "next/navigation";
import { api } from "@/lib/api/client";

export default function PostDetailPage() {
  const router = useRouter();
  const params = useParams();
  const postId = params.id as string;
  
  const [postDetail, setPostDetail] = useState<any>(null);
  const [loading, setLoading] = useState(true);
  const [translatedComments, setTranslatedComments] = useState<any[]>([]);
  const [translatingComments, setTranslatingComments] = useState(false);
  const [showTranslated, setShowTranslated] = useState(false);

  useEffect(() => {
    if (postId) {
      fetchPostDetail(postId);
    }
  }, [postId]);

  async function fetchPostDetail(id: string) {
    setLoading(true);
    
    try {
      const result = await api(`/automation/posts/${id}`, { method: "GET" });
      
      if (result && !(result as any).error) {
        setPostDetail(result);
        // 상세 정보 로드 성공 로그 제거됨
      } else {
        console.error("❌ API 오류:", (result as any)?.error || "Unknown error");
        setPostDetail({ error: (result as any)?.error || "상세 정보를 불러올 수 없습니다." });
      }
    } catch (error) {
      console.error("❌ 게시물 상세 조회 실패:", error);
      setPostDetail({ error: "네트워크 오류가 발생했습니다. 잠시 후 다시 시도해주세요." });
    } finally {
      setLoading(false);
    }
  }

  async function translateComments() {
    if (translatingComments || !postId) return;
    
    setTranslatingComments(true);
    
    try {
      const result = await api(`/automation/posts/${postId}/translate-comments`, { method: "POST" }) as any;
      const data = result?.data || result;
      
      if (data.success) {
        setTranslatedComments(data.translatedComments || []);
        setShowTranslated(true);
        // 댓글 번역 성공 로그 제거됨
        
        // 성공 알림
        const notification = document.createElement('div');
        notification.style.cssText = `
          position: fixed; top: 20px; right: 20px; z-index: 9999;
          background: var(--success); color: white; padding: 12px 20px;
          border-radius: 8px; font-size: 14px; font-weight: 600;
          box-shadow: 0 4px 12px rgba(0,0,0,0.15);
        `;
        notification.textContent = `🌐 ${data.translatedComments?.length || 0}개 댓글 번역 완료`;
        document.body.appendChild(notification);
        setTimeout(() => document.body.removeChild(notification), 3000);
      } else {
        alert("❌ " + data.message);
      }
    } catch (error: any) {
      console.error("❌ 댓글 번역 실패:", error);
      alert("❌ 댓글 번역 중 오류가 발생했습니다: " + error.message);
    } finally {
      setTranslatingComments(false);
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

  if (loading) {
    return (
      <div style={{ 
        padding: 'var(--space-6)',
        maxWidth: '1200px',
        margin: '0 auto'
      }}>
        <div style={{ 
          display: 'flex', 
          alignItems: 'center', 
          gap: 'var(--space-3)', 
          marginBottom: 'var(--space-6)' 
        }}>
          <button 
            onClick={() => router.back()}
            className="toss-btn toss-btn-ghost"
            style={{ fontSize: '20px', padding: '8px' }}
          >
            ←
          </button>
          <h1 style={{ fontSize: '24px', fontWeight: 700, margin: 0 }}>
            콘텐츠 상세 정보
          </h1>
        </div>
        
        <div style={{ textAlign: 'center', padding: 'var(--space-10)' }}>
          <div style={{ 
            fontSize: '36px', 
            marginBottom: 'var(--space-3)',
            animation: 'spin 1s linear infinite'
          }}>⏳</div>
          <div style={{ fontSize: '16px', fontWeight: 600, marginBottom: 'var(--space-2)' }}>
            상세 정보를 불러오고 있어요...
          </div>
          <div style={{ fontSize: '14px', color: 'var(--muted)' }}>
            게시물 ID: {postId}
          </div>
        </div>
      </div>
    );
  }

  if (postDetail?.error) {
    return (
      <div style={{ 
        padding: 'var(--space-6)',
        maxWidth: '1200px',
        margin: '0 auto'
      }}>
        <div style={{ 
          display: 'flex', 
          alignItems: 'center', 
          gap: 'var(--space-3)', 
          marginBottom: 'var(--space-6)' 
        }}>
          <button 
            onClick={() => router.back()}
            className="toss-btn toss-btn-ghost"
            style={{ fontSize: '20px', padding: '8px' }}
          >
            ←
          </button>
          <h1 style={{ fontSize: '24px', fontWeight: 700, margin: 0 }}>
            콘텐츠 상세 정보
          </h1>
        </div>
        
        <div style={{ textAlign: 'center', padding: 'var(--space-10)' }}>
          <div style={{ fontSize: '48px', marginBottom: 'var(--space-3)', color: 'var(--danger)' }}>❌</div>
          <div style={{ fontSize: '18px', fontWeight: 600, marginBottom: 'var(--space-3)' }}>
            오류가 발생했습니다
          </div>
          <div style={{ fontSize: '14px', color: 'var(--muted)', marginBottom: 'var(--space-4)' }}>
            {postDetail.error}
          </div>
          <div style={{ display: 'flex', gap: 'var(--space-3)', justifyContent: 'center' }}>
            <button 
              className="toss-btn toss-btn-primary"
              onClick={() => fetchPostDetail(postId)}
            >
              🔄 다시 시도
            </button>
            <button 
              className="toss-btn toss-btn-ghost"
              onClick={() => router.back()}
            >
              ← 돌아가기
            </button>
          </div>
        </div>
      </div>
    );
  }

  if (!postDetail) {
    return (
      <div style={{ 
        padding: 'var(--space-6)',
        maxWidth: '1200px',
        margin: '0 auto'
      }}>
        <div style={{ 
          display: 'flex', 
          alignItems: 'center', 
          gap: 'var(--space-3)', 
          marginBottom: 'var(--space-6)' 
        }}>
          <button 
            onClick={() => router.back()}
            className="toss-btn toss-btn-ghost"
            style={{ fontSize: '20px', padding: '8px' }}
          >
            ←
          </button>
          <h1 style={{ fontSize: '24px', fontWeight: 700, margin: 0 }}>
            콘텐츠 상세 정보
          </h1>
        </div>
        
        <div style={{ textAlign: 'center', padding: 'var(--space-10)' }}>
          <div style={{ fontSize: '48px', marginBottom: 'var(--space-2)' }}>😕</div>
          <div>상세 정보를 불러올 수 없어요</div>
        </div>
      </div>
    );
  }

  return (
    <div style={{ 
      padding: 'var(--space-6)',
      maxWidth: '1200px',
      margin: '0 auto'
    }}>
      {/* 헤더 */}
      <div style={{ 
        display: 'flex', 
        alignItems: 'center', 
        gap: 'var(--space-3)', 
        marginBottom: 'var(--space-6)' 
      }}>
        <button 
          onClick={() => router.back()}
          className="toss-btn toss-btn-ghost"
          style={{ fontSize: '20px', padding: '8px' }}
        >
          ←
        </button>
        <h1 style={{ fontSize: '24px', fontWeight: 700, margin: 0 }}>
          📱 콘텐츠 상세 정보
        </h1>
      </div>

      <div style={{ display: 'grid', gap: 'var(--space-4)' }}>
        {/* 기본 정보 */}
        <div className="toss-card">
          <h3 style={{ fontSize: '18px', fontWeight: 600, margin: '0 0 var(--space-3) 0' }}>
            {postDetail.post?.title || postDetail.title || '제목 없음'}
          </h3>
          
          <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-3)', marginBottom: 'var(--space-3)', flexWrap: 'wrap' }}>
            <span className="toss-badge">{getCategoryColors(postDetail.post?.category || postDetail.category || 'Others').emoji} {postDetail.post?.category || postDetail.category || 'Others'}</span>
            {(postDetail.post?.score || postDetail.score) && (
              <span className="toss-badge toss-badge-success">⬆️ {(postDetail.post?.score || postDetail.score)?.toLocaleString()}점</span>
            )}
            {(postDetail.post?.numComments || postDetail.numComments) && (
              <span className="toss-badge toss-badge-warning">💬 {postDetail.post?.numComments || postDetail.numComments}개 댓글</span>
            )}
            {(postDetail.post?.upvoteRatio || postDetail.upvoteRatio) && (
              <span className="toss-badge">👍 {Math.round((postDetail.post?.upvoteRatio || postDetail.upvoteRatio) * 100)}%</span>
            )}
            {(postDetail.post?.ups || postDetail.ups) && (
              <span className="toss-badge toss-badge-success">⬆️ {(postDetail.post?.ups || postDetail.ups).toLocaleString()}</span>
            )}
            {(postDetail.post?.downs || postDetail.downs) && (
              <span className="toss-badge toss-badge-danger">⬇️ {(postDetail.post?.downs || postDetail.downs).toLocaleString()}</span>
            )}
          </div>

          {(postDetail.post?.selfText || postDetail.selfText) && (
            <p style={{ color: 'var(--muted)', lineHeight: 1.6, margin: '0 0 var(--space-3) 0' }}>
              {postDetail.post?.selfText || postDetail.selfText}
            </p>
          )}

          <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-4)', fontSize: '13px' }}>
            <span>r/{postDetail.post?.subreddit || postDetail.subreddit || 'unknown'}</span>
            <span>by {postDetail.post?.author || postDetail.author || 'unknown'}</span>
            {(postDetail.post?.postUrl || postDetail.postUrl) && (
              <a href={postDetail.post?.postUrl || postDetail.postUrl} target="_blank" rel="noopener noreferrer" 
                 className="toss-btn toss-btn-ghost" style={{ fontSize: '12px', padding: '6px 12px' }}>
                🔗 Reddit에서 보기
              </a>
            )}
          </div>
        </div>


        {/* 어워드 정보 */}
        {postDetail.awards && postDetail.awards.length > 0 && (
          <div className="toss-card">
            <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-3) 0' }}>
              🏆 받은 어워드 ({postDetail.awards.length}개)
            </h4>
            <div style={{ display: 'flex', gap: 'var(--space-2)', flexWrap: 'wrap' }}>
              {postDetail.awards.map((award: any, index: number) => (
                <div key={index} className="toss-badge" style={{ 
                  backgroundColor: 'rgba(255,215,0,.15)', 
                  color: '#DAA520',
                  fontSize: '12px',
                  padding: '6px 10px'
                }}>
                  {award.icon_url && (
                    <img src={award.icon_url} alt={award.name} style={{ width: '16px', height: '16px', marginRight: '4px' }} />
                  )}
                  {award.name} x{award.count}
                </div>
              ))}
            </div>
          </div>
        )}

        {/* 파일 정보 (로컬 파일의 경우) */}
        {postDetail.fileName && (
          <div className="toss-card">
            <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-3) 0' }}>
              📁 파일 정보
            </h4>
            <div style={{ display: 'grid', gap: 'var(--space-2)', fontSize: '14px' }}>
              <div><strong>파일명:</strong> {postDetail.fileName}</div>
              {postDetail.fileSize && (
                <div><strong>파일크기:</strong> {(postDetail.fileSize / (1024*1024)).toFixed(1)}MB</div>
              )}
              {postDetail.filePath && (
                <div style={{ fontSize: '12px', color: 'var(--muted)', wordBreak: 'break-all' }}>
                  <strong>경로:</strong> {postDetail.filePath}
                </div>
              )}
            </div>
          </div>
        )}

        {/* 댓글 요약 박스 */}
        {postDetail.commentAnalysis?.summary && (
          <div className="toss-card">
            <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-3) 0' }}>
              🟨 댓글 요약 박스
            </h4>
            <div style={{
              background: 'rgba(254,229,0,.08)',
              padding: 'var(--space-4)',
              borderRadius: 'var(--radius-md)',
              fontSize: '14px',
              lineHeight: 1.7,
              whiteSpace: 'pre-wrap',
              border: '1px solid rgba(254,229,0,.2)'
            }}>
              {postDetail.commentAnalysis.summary}
            </div>
          </div>
        )}

        {/* 상위 15개 댓글 리스트 (별점 + 정렬) */}
        {postDetail.commentAnalysis?.topComments && postDetail.commentAnalysis.topComments.length > 0 && (
          <div className="toss-card">
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 'var(--space-3)' }}>
              <h4 style={{ fontSize: '16px', fontWeight: 600, margin: 0 }}>
                🟩 상위 15개 댓글 리스트 (별점 + 정렬)
              </h4>
              <div style={{ display: 'flex', gap: 'var(--space-2)' }}>
                <button
                  className="toss-btn toss-btn-primary"
                  onClick={translateComments}
                  disabled={translatingComments}
                  style={{ fontSize: '12px', padding: '6px 12px' }}
                >
                  {translatingComments ? '🔄 번역 중...' : '🌐 한국어 번역'}
                </button>
                {translatedComments.length > 0 && (
                  <button
                    className="toss-btn toss-btn-ghost"
                    onClick={() => setShowTranslated(!showTranslated)}
                    style={{ fontSize: '12px', padding: '6px 12px' }}
                  >
                    {showTranslated ? '원문 보기' : '번역 보기'}
                  </button>
                )}
              </div>
            </div>
            <div style={{ maxHeight: '400px', overflow: 'auto' }}>
              <div style={{ display: 'grid', gridTemplateColumns: '60px 1fr 60px 80px 120px', gap: 'var(--space-2)', padding: 'var(--space-2)', background: 'rgba(0,0,0,.05)', borderRadius: 'var(--radius-sm)', marginBottom: 'var(--space-3)', fontSize: '12px', fontWeight: 600 }}>
                <div>별점</div>
                <div>댓글 내용</div>
                <div>감정</div>
                <div>좋아요 수</div>
                <div>작성자</div>
              </div>
              {(showTranslated && translatedComments.length > 0 ? translatedComments : postDetail.commentAnalysis.topComments).map((comment: any, index: number) => {
                const isTranslated = showTranslated && translatedComments.length > 0;
                const displayText = isTranslated ? comment.korean_translation || comment.body : comment.body;
                
                return (
                  <div key={index} style={{ 
                    display: 'grid',
                    gridTemplateColumns: '60px 1fr 60px 80px 120px',
                    gap: 'var(--space-2)',
                    padding: 'var(--space-3)',
                    marginBottom: 'var(--space-2)',
                    background: isTranslated ? 'rgba(0,199,60,.08)' : 'rgba(0,0,0,.02)',
                    borderRadius: 'var(--radius-md)',
                    fontSize: '13px',
                    alignItems: 'center',
                    border: isTranslated ? '1px solid rgba(0,199,60,.2)' : 'none'
                  }}>
                    <div style={{ fontSize: '16px', color: '#FFD700' }}>
                      {comment.stars || '★★★☆☆'}
                    </div>
                    <div style={{ lineHeight: 1.4 }}>
                      {isTranslated && (
                        <div style={{ 
                          fontSize: '10px', 
                          color: 'var(--success)', 
                          marginBottom: '4px',
                          fontWeight: 600
                        }}>
                          🌐 한국어 번역 (신뢰도: {Math.round((comment.translation_confidence || 0.95) * 100)}%)
                        </div>
                      )}
                      <div style={{ 
                        color: isTranslated ? 'var(--success)' : 'inherit',
                        fontWeight: isTranslated ? 500 : 'normal'
                      }}>
                        {displayText?.length > 80 ? displayText.substring(0, 77) + '...' : displayText}
                      </div>
                      {isTranslated && comment.original_text && (
                        <div style={{ 
                          fontSize: '11px', 
                          color: 'var(--muted)', 
                          marginTop: '4px',
                          fontStyle: 'italic'
                        }}>
                          원문: {comment.original_text.length > 60 ? comment.original_text.substring(0, 57) + '...' : comment.original_text}
                        </div>
                      )}
                    </div>
                    <div style={{ fontSize: '18px', textAlign: 'center' }}>
                      {comment.sentimentEmoji || '😐'}
                    </div>
                    <div style={{ fontWeight: 600, color: 'var(--primary)' }}>
                      👍 {comment.score || 0}
                    </div>
                    <div style={{ fontSize: '12px', color: 'var(--muted)' }}>
                      u/{comment.author || 'unknown'}
                      {comment.is_submitter && (
                        <span style={{ 
                          background: 'var(--success)', 
                          color: 'white', 
                          padding: '2px 4px', 
                          borderRadius: '2px', 
                          fontSize: '10px',
                          marginLeft: '4px'
                        }}>OP</span>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        )}

        {/* 감정 분석 그래프 */}
        {postDetail.commentAnalysis?.sentimentAnalysis && (
          <div className="toss-card">
            <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-3) 0' }}>
              🟦 감정 분석
            </h4>
            <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-4)' }}>
              <div style={{ flex: 1 }}>
                <div style={{ marginBottom: 'var(--space-2)' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '4px' }}>
                    <span style={{ fontSize: '14px' }}>😊 긍정 ({postDetail.commentAnalysis.sentimentAnalysis.positive}개)</span>
                    <span style={{ fontSize: '14px', color: 'var(--success)' }}>
                      {Math.round((postDetail.commentAnalysis.sentimentAnalysis.positive / (postDetail.commentAnalysis.sentimentAnalysis.positive + postDetail.commentAnalysis.sentimentAnalysis.neutral + postDetail.commentAnalysis.sentimentAnalysis.negative)) * 100)}%
                    </span>
                  </div>
                  <div style={{ height: '12px', background: 'rgba(0,0,0,.1)', borderRadius: '6px', overflow: 'hidden' }}>
                    <div style={{ 
                      height: '100%', 
                      background: 'var(--success)', 
                      width: `${(postDetail.commentAnalysis.sentimentAnalysis.positive / (postDetail.commentAnalysis.sentimentAnalysis.positive + postDetail.commentAnalysis.sentimentAnalysis.neutral + postDetail.commentAnalysis.sentimentAnalysis.negative)) * 100}%`,
                      transition: 'width 0.5s ease'
                    }}></div>
                  </div>
                </div>
                
                <div style={{ marginBottom: 'var(--space-2)' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '4px' }}>
                    <span style={{ fontSize: '14px' }}>😐 중립 ({postDetail.commentAnalysis.sentimentAnalysis.neutral}개)</span>
                    <span style={{ fontSize: '14px', color: 'var(--muted)' }}>
                      {Math.round((postDetail.commentAnalysis.sentimentAnalysis.neutral / (postDetail.commentAnalysis.sentimentAnalysis.positive + postDetail.commentAnalysis.sentimentAnalysis.neutral + postDetail.commentAnalysis.sentimentAnalysis.negative)) * 100)}%
                    </span>
                  </div>
                  <div style={{ height: '12px', background: 'rgba(0,0,0,.1)', borderRadius: '6px', overflow: 'hidden' }}>
                    <div style={{ 
                      height: '100%', 
                      background: 'var(--muted)', 
                      width: `${(postDetail.commentAnalysis.sentimentAnalysis.neutral / (postDetail.commentAnalysis.sentimentAnalysis.positive + postDetail.commentAnalysis.sentimentAnalysis.neutral + postDetail.commentAnalysis.sentimentAnalysis.negative)) * 100}%`,
                      transition: 'width 0.5s ease'
                    }}></div>
                  </div>
                </div>
                
                <div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '4px' }}>
                    <span style={{ fontSize: '14px' }}>😡 부정 ({postDetail.commentAnalysis.sentimentAnalysis.negative}개)</span>
                    <span style={{ fontSize: '14px', color: 'var(--danger)' }}>
                      {Math.round((postDetail.commentAnalysis.sentimentAnalysis.negative / (postDetail.commentAnalysis.sentimentAnalysis.positive + postDetail.commentAnalysis.sentimentAnalysis.neutral + postDetail.commentAnalysis.sentimentAnalysis.negative)) * 100)}%
                    </span>
                  </div>
                  <div style={{ height: '12px', background: 'rgba(0,0,0,.1)', borderRadius: '6px', overflow: 'hidden' }}>
                    <div style={{ 
                      height: '100%', 
                      background: 'var(--danger)', 
                      width: `${(postDetail.commentAnalysis.sentimentAnalysis.negative / (postDetail.commentAnalysis.sentimentAnalysis.positive + postDetail.commentAnalysis.sentimentAnalysis.neutral + postDetail.commentAnalysis.sentimentAnalysis.negative)) * 100}%`,
                      transition: 'width 0.5s ease'
                    }}></div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        )}

        {/* 키워드 클라우드/해시태그 */}
        {postDetail.commentAnalysis?.keywords && postDetail.commentAnalysis.keywords.length > 0 && (
          <div className="toss-card">
            <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-3) 0' }}>
              🟪 키워드 클라우드 & 해시태그
            </h4>
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: 'var(--space-2)' }}>
              {postDetail.commentAnalysis.keywords.map((keyword: any, index: number) => (
                <div key={index} style={{
                  background: `hsl(${(index * 30) % 360}, 70%, 95%)`,
                  color: `hsl(${(index * 30) % 360}, 80%, 40%)`,
                  padding: '8px 12px',
                  borderRadius: 'var(--radius-md)',
                  fontSize: Math.max(12, Math.min(18, 12 + keyword.count * 2)) + 'px',
                  fontWeight: 600,
                  border: `1px solid hsl(${(index * 30) % 360}, 70%, 85%)`
                }}>
                  {keyword.hashtag} ({keyword.count})
                </div>
              ))}
            </div>
          </div>
        )}

        {/* 타임코드 기반 반응 */}
        {postDetail.commentAnalysis?.timecodes && postDetail.commentAnalysis.timecodes.length > 0 && (
          <div className="toss-card">
            <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-3) 0' }}>
              🟥 타임코드 기반 반응 정리
            </h4>
            <div style={{ display: 'grid', gap: 'var(--space-3)' }}>
              {postDetail.commentAnalysis.timecodes.map((timecode: any, index: number) => (
                <div key={index} style={{
                  display: 'flex',
                  alignItems: 'flex-start',
                  gap: 'var(--space-3)',
                  padding: 'var(--space-3)',
                  background: 'rgba(37,99,255,.05)',
                  borderRadius: 'var(--radius-md)',
                  border: '1px solid rgba(37,99,255,.15)'
                }}>
                  <div style={{
                    background: 'var(--primary)',
                    color: 'white',
                    padding: '6px 10px',
                    borderRadius: 'var(--radius-sm)',
                    fontSize: '14px',
                    fontWeight: 600,
                    minWidth: '60px',
                    textAlign: 'center'
                  }}>
                    ▶️ {timecode.timestamp}
                  </div>
                  <div style={{ flex: 1 }}>
                    <div style={{ fontSize: '14px', lineHeight: 1.5, marginBottom: 'var(--space-1)' }}>
                      "{timecode.comment}"
                    </div>
                    <div style={{ fontSize: '12px', color: 'var(--muted)' }}>
                      by u/{timecode.author} • {timecode.score}점
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}

        {/* GPT 요약 */}
        {postDetail.overallSummary && (
          <div className="toss-card">
            <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-3) 0' }}>
              ⚪ GPT 요약: 전체 반응을 한 줄로 요약
            </h4>
            <div style={{
              background: 'rgba(0,199,60,.08)',
              padding: 'var(--space-4)',
              borderRadius: 'var(--radius-md)',
              fontSize: '15px',
              lineHeight: 1.6,
              border: '1px solid rgba(0,199,60,.2)',
              fontWeight: 500
            }}>
              {postDetail.overallSummary}
            </div>
          </div>
        )}

        {/* Transcript */}
        {postDetail.transcript && (
          <div className="toss-card">
            <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-3) 0' }}>
              📄 비디오 Transcript (완전 추출)
            </h4>
            <div style={{
              background: 'rgba(0,0,0,.03)',
              padding: 'var(--space-3)',
              borderRadius: 'var(--radius-md)',
              fontSize: '14px',
              lineHeight: 1.6,
              maxHeight: '200px',
              overflow: 'auto',
              whiteSpace: 'pre-wrap',
              fontFamily: 'monospace'
            }}>
              {postDetail.transcript}
            </div>
          </div>
        )}

        {/* GPT 스크립트 */}
        {(postDetail.post?.gptGeneratedScript || postDetail.gptGeneratedScript) && (
          <div className="toss-card">
            <h4 style={{ fontSize: '16px', fontWeight: 600, margin: '0 0 var(--space-3) 0' }}>
              🤖 GPT 자동 생성 스크립트
            </h4>
            <div style={{
              background: 'rgba(254,229,0,.05)',
              padding: 'var(--space-3)',
              borderRadius: 'var(--radius-md)',
              fontSize: '14px',
              lineHeight: 1.6,
              maxHeight: '300px',
              overflow: 'auto',
              whiteSpace: 'pre-wrap'
            }}>
              {postDetail.post?.gptGeneratedScript || postDetail.gptGeneratedScript}
            </div>
          </div>
        )}

        {/* 기존 댓글 목록 (접히는 형태로 변경) */}
        {postDetail.comments && postDetail.comments.length > 0 && (
          <details className="toss-card" style={{ cursor: 'pointer' }}>
            <summary style={{ fontSize: '16px', fontWeight: 600, padding: 'var(--space-2)', listStyle: 'none' }}>
              📜 전체 댓글 원문 보기 ({postDetail.comments.length}개) ▼
            </summary>
            <div style={{ maxHeight: '300px', overflow: 'auto', marginTop: 'var(--space-3)' }}>
              {postDetail.comments.slice(0, 20).map((comment: any, index: number) => (
                <div key={index} style={{ 
                  padding: 'var(--space-3)', 
                  marginBottom: 'var(--space-2)',
                  background: 'rgba(0,0,0,.02)',
                  borderRadius: 'var(--radius-md)',
                  borderLeft: `3px solid ${comment.depth === '0' ? 'var(--primary)' : 'var(--muted)'}`
                }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)', marginBottom: 'var(--space-2)', fontSize: '12px' }}>
                    <span style={{ fontWeight: 600 }}>u/{comment.author}</span>
                    <span className="toss-badge" style={{ fontSize: '10px' }}>⬆️ {comment.score}점</span>
                    {comment.is_submitter === 'true' && (
                      <span className="toss-badge toss-badge-success" style={{ fontSize: '10px' }}>OP</span>
                    )}
                    <a href={`https://www.reddit.com${comment.permalink || ''}`} target="_blank" rel="noopener noreferrer" style={{ fontSize: '10px', color: 'var(--primary)' }}>
                      🔗 Reddit에서 보기
                    </a>
                  </div>
                  <div style={{ fontSize: '14px', lineHeight: 1.5 }}>
                    {comment.body}
                  </div>
                </div>
              ))}
              {postDetail.comments.length > 20 && (
                <div style={{ textAlign: 'center', color: 'var(--muted)', fontSize: '13px' }}>
                  ... 외 {postDetail.comments.length - 20}개 댓글
                </div>
              )}
            </div>
          </details>
        )}
      </div>
    </div>
  );
}