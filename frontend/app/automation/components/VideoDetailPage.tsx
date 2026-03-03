"use client";
import { useState, useEffect } from "react";
import { api } from "@/lib/api/client";

interface VideoDetail {
  video: {
    id: number;
    title: string;
    category: string;
    subreddit: string;
    author: string;
    score: number;
    numComments: number;
    upvoteRatio: number;
    videoDuration: number;
    folderDate: string;
    postUrl: string;
    selfText: string;
    downloadPath: string;
    ttsEnhancedPath: string;
    subtitlePath: string;
    ttsProcessed: boolean;
    editingCompleted: boolean;
    createdAt: string;
  };
  comments: Array<{
    id?: string;
    author: string;
    body: string;
    score: number;
    created_utc: number;
    depth?: number;
    is_submitter?: boolean;
    distinguished?: string;
    stickied?: boolean;
    awards?: Array<{
      name: string;
      count: number;
      icon_url: string;
    }>;
    ups?: number;
    downs?: number;
  }>;
  transcript: string;
  koreanInterpretation: string;
  hasOriginalVideo: boolean;
  hasTtsEnhanced: boolean;
  hasSubtitles: boolean;
}

interface VideoDetailPageProps {
  videoId: number;
  onClose: () => void;
}

export default function VideoDetailPage({ videoId, onClose }: VideoDetailPageProps) {
  const [detail, setDetail] = useState<VideoDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string>("");
  const [activeSection, setActiveSection] = useState<"original" | "comments" | "korean" | "script">("original");
  const [selectedPrompt, setSelectedPrompt] = useState<string>("");

  useEffect(() => {
    loadVideoDetail();
  }, [videoId]);

  async function loadVideoDetail() {
    try {
      setLoading(true);
      const result = await api(`/automation/videos/${videoId}/detail`, { method: "GET" });
      
      if ((result as any).error) {
        setError((result as any).error);
      } else {
        setDetail(result as VideoDetail);
      }
    } catch (error: any) {
      setError("비디오 상세 정보 로드 실패: " + (error.message || "다시 시도해주세요"));
    } finally {
      setLoading(false);
    }
  }

  function formatDuration(seconds: number): string {
    if (!seconds || seconds <= 0) return "알 수 없음";
    const minutes = Math.floor(seconds / 60);
    const remainingSeconds = seconds % 60;
    return `${minutes}:${remainingSeconds.toString().padStart(2, '0')}`;
  }

  function formatDate(dateStr: string): string {
    if (dateStr && dateStr.length === 8) {
      return `${dateStr.slice(0,4)}년 ${dateStr.slice(4,6)}월 ${dateStr.slice(6,8)}일`;
    }
    return dateStr;
  }

  function formatTimestamp(timestamp: number): string {
    return new Date(timestamp * 1000).toLocaleString('ko-KR');
  }

  // 프롬프트 템플릿 정의
  const scriptPrompts = [
    {
      id: "youtube-shorts",
      name: "🎬 유튜브 쇼츠 대본",
      description: "30-60초 분량의 매력적인 쇼츠 대본 작성",
      template: `다음 Reddit 게시글을 바탕으로 30-60초 분량의 유튜브 쇼츠 대본을 작성해주세요.

게시글 제목: {title}
게시글 내용: {content}
댓글 요약: {comments}

요구사항:
1. 첫 3초 안에 시청자의 관심을 끌 수 있는 강력한 훅(Hook) 만들기
2. 핵심 스토리를 명확하고 간결하게 전달
3. 감정적 몰입을 유도하는 스토리텔링
4. 마지막에 구독/좋아요를 자연스럽게 유도
5. 자막용으로 적합한 짧은 문장 구조

형식: [시간] 내레이션 내용`
    },
    {
      id: "educational-content",
      name: "📚 교육용 콘텐츠 대본",
      description: "정보 전달 중심의 교육적 콘텐츠 대본",
      template: `다음 Reddit 게시글의 내용을 교육적 가치가 높은 콘텐츠로 재구성해주세요.

게시글 제목: {title}
게시글 내용: {content}
댓글의 추가 정보: {comments}

요구사항:
1. 명확한 학습 목표 제시
2. 단계별 설명과 예시 포함
3. 시청자의 이해를 돕는 질문과 답변 형식
4. 핵심 포인트 정리
5. 실생활 적용 방법 제시

구조:
- 인트로 (문제 제기)
- 본론 (해결 과정)
- 결론 (핵심 요약 및 적용)`
    },
    {
      id: "entertainment-viral",
      name: "🔥 엔터테인먼트 바이럴 대본",
      description: "재미와 화제성 중심의 바이럴 콘텐츠 대본",
      template: `다음 Reddit 게시글을 바탕으로 바이럴 가능성이 높은 엔터테인먼트 콘텐츠 대본을 작성해주세요.

게시글 제목: {title}
게시글 내용: {content}
재미있는 댓글들: {comments}

요구사항:
1. 강력한 임팩트로 시작 ("믿을 수 없는 일이...", "이건 진짜..." 등)
2. 스토리의 반전과 클라이맥스 연출
3. 시청자 참여 유도 (댓글 질문, 투표 등)
4. 트렌디한 용어와 밈 활용
5. 공감대 형성과 감정적 연결

톤앤매너: 친근하고 재미있게, 과장법 적절히 활용`
    },
    {
      id: "story-narrative",
      name: "📖 스토리텔링 대본",
      description: "몰입감 있는 내러티브 중심 대본",
      template: `다음 Reddit 게시글을 몰입감 있는 스토리로 재구성해주세요.

게시글 제목: {title}
게시글 내용: {content}
댓글 속 추가 맥락: {comments}

요구사항:
1. 영화적 구성 (발단-전개-위기-절정-결말)
2. 생생한 묘사와 감정 표현
3. 등장인물의 심리 상태 묘사
4. 긴장감과 호기심 유발
5. 교훈이나 메시지 전달

스타일: 소설적 문체, 감성적 어조, 몰입형 서술`
    },
    {
      id: "reaction-commentary",
      name: "💭 리액션 코멘터리 대본",
      description: "진행자의 반응과 코멘트 중심 대본",
      template: `다음 Reddit 게시글에 대한 리액션 코멘터리 대본을 작성해주세요.

게시글 제목: {title}
게시글 내용: {content}
댓글 반응들: {comments}

요구사항:
1. 자연스러운 첫 반응과 감정 표현
2. 내용에 대한 분석과 해석
3. 개인적 경험이나 의견 추가
4. 시청자와의 소통 ("여러분은 어떻게 생각하세요?", "댓글로 알려주세요" 등)
5. 유머러스한 코멘트와 적절한 농담

톤: 친구와 대화하는 듯한 편안하고 자연스러운 말투`
    }
  ];

  function generatePromptContent(template: string): string {
    if (!detail) return template;
    
    // 댓글 요약 생성 (상위 3개 댓글)
    const topComments = detail.comments
      .sort((a, b) => (b.score || 0) - (a.score || 0))
      .slice(0, 3)
      .map(comment => `- ${comment.author}: ${comment.body.slice(0, 100)}${comment.body.length > 100 ? '...' : ''}`)
      .join('\n');
    
    return template
      .replace('{title}', detail.video.title)
      .replace('{content}', detail.video.selfText || detail.transcript || '내용 없음')
      .replace('{comments}', topComments || '댓글 없음');
  }

  function openChatGPT(promptContent: string) {
    const encodedPrompt = encodeURIComponent(promptContent);
    const chatGPTUrl = `https://chat.openai.com/?q=${encodedPrompt}`;
    window.open(chatGPTUrl, '_blank');
  }

  if (loading) {
    return (
      <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
        <div className="premium-card max-w-md w-full mx-4">
          <div className="text-center">
            <div className="animate-spin w-8 h-8 border-4 border-blue-500 border-t-transparent rounded-full mx-auto mb-4"></div>
            <div style={{ color: 'var(--text)' }}>비디오 상세 정보를 로드하고 있습니다...</div>
          </div>
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
        <div className="premium-card max-w-md w-full mx-4">
          <div className="text-center">
            <div className="text-red-500 text-4xl mb-4">❌</div>
            <div style={{ color: 'var(--danger)' }} className="mb-4">{error}</div>
            <button 
              className="premium-btn premium-btn-secondary"
              onClick={onClose}
            >
              닫기
            </button>
          </div>
        </div>
      </div>
    );
  }

  if (!detail) return null;

  return (
    <div className="premium-modal-overlay">
      <div className="premium-modal-content max-w-7xl h-full max-h-[90vh]">
        {/* 헤더 */}
        <div className="premium-modal-header" style={{ background: 'var(--bg-secondary)' }}>
          <div className="flex-1 min-w-0">
            <h2 className="text-xl font-bold truncate" style={{ color: 'var(--text)' }}>
              {detail.video.title}
            </h2>
            <div className="flex flex-wrap items-center gap-3 mt-3">
              <span className="premium-badge premium-badge-info">
                {detail.video.category}
              </span>
              <span className="premium-badge premium-badge-neutral">r/{detail.video.subreddit}</span>
              <span style={{ color: 'var(--text-secondary)' }}>👤 {detail.video.author}</span>
              <span style={{ color: 'var(--text-secondary)' }}>📅 {formatDate(detail.video.folderDate)}</span>
              <span className="premium-badge premium-badge-success">
                ⬆️ {detail.video.score.toLocaleString()}
              </span>
              <span className="premium-badge premium-badge-warning">
                💬 {detail.video.numComments}
              </span>
            </div>
          </div>
          
          <div className="flex items-center gap-3 ml-4">
            {/* 상태 표시 */}
            <div className="flex gap-2">
              {detail.hasOriginalVideo && (
                <span className="premium-badge premium-badge-neutral">🎥 원본</span>
              )}
              {detail.hasTtsEnhanced && (
                <span className="premium-badge premium-badge-success">🎙️ TTS</span>
              )}
              {detail.hasSubtitles && (
                <span className="premium-badge premium-badge-info">📄 자막</span>
              )}
            </div>
            
            <button 
              className="premium-btn premium-btn-secondary premium-btn-sm"
              onClick={onClose}
            >
              <span>✕</span>
              <span>닫기</span>
            </button>
          </div>
        </div>

        {/* 컨텐츠 영역 */}
        <div className="flex-1 overflow-hidden flex">
          {/* 사이드바 네비게이션 */}
          <div className="w-48 flex flex-col" style={{ background: 'var(--bg-secondary)', borderRight: '1px solid var(--border)' }}>
            <div className="p-4">
              <div className="text-sm font-medium mb-3" style={{ color: 'var(--text-secondary)' }}>섹션</div>
              <div className="space-y-1">
                <button
                  className="w-full text-left px-3 py-2 text-sm rounded-lg transition-all duration-200"
                  style={{
                    background: activeSection === "original" ? 'var(--selected)' : 'transparent',
                    color: activeSection === "original" ? 'var(--info)' : 'var(--text-secondary)',
                    fontWeight: activeSection === "original" ? '600' : '400'
                  }}
                  onMouseEnter={(e) => {
                    if (activeSection !== "original") {
                      e.currentTarget.style.background = 'var(--hover)';
                    }
                  }}
                  onMouseLeave={(e) => {
                    if (activeSection !== "original") {
                      e.currentTarget.style.background = 'transparent';
                    }
                  }}
                  onClick={() => setActiveSection("original")}
                >
                  📹 원본 콘텐츠
                </button>
                
                <button
                  className="w-full text-left px-3 py-2 text-sm rounded-lg transition-all duration-200"
                  style={{
                    background: activeSection === "comments" ? 'var(--selected)' : 'transparent',
                    color: activeSection === "comments" ? 'var(--info)' : 'var(--text-secondary)',
                    fontWeight: activeSection === "comments" ? '600' : '400'
                  }}
                  onMouseEnter={(e) => {
                    if (activeSection !== "comments") {
                      e.currentTarget.style.background = 'var(--hover)';
                    }
                  }}
                  onMouseLeave={(e) => {
                    if (activeSection !== "comments") {
                      e.currentTarget.style.background = 'transparent';
                    }
                  }}
                  onClick={() => setActiveSection("comments")}
                >
                  💬 댓글 ({detail.comments.length})
                </button>
                
                <button
                  className="w-full text-left px-3 py-2 text-sm rounded-lg transition-all duration-200"
                  style={{
                    background: activeSection === "korean" ? 'var(--selected)' : 'transparent',
                    color: activeSection === "korean" ? 'var(--info)' : 'var(--text-secondary)',
                    fontWeight: activeSection === "korean" ? '600' : '400'
                  }}
                  onMouseEnter={(e) => {
                    if (activeSection !== "korean") {
                      e.currentTarget.style.background = 'var(--hover)';
                    }
                  }}
                  onMouseLeave={(e) => {
                    if (activeSection !== "korean") {
                      e.currentTarget.style.background = 'transparent';
                    }
                  }}
                  onClick={() => setActiveSection("korean")}
                >
                  🇰🇷 한국어 해석
                </button>
                
                <button
                  className="w-full text-left px-3 py-2 text-sm rounded-lg transition-all duration-200"
                  style={{
                    background: activeSection === "script" ? 'var(--selected)' : 'transparent',
                    color: activeSection === "script" ? 'var(--info)' : 'var(--text-secondary)',
                    fontWeight: activeSection === "script" ? '600' : '400'
                  }}
                  onMouseEnter={(e) => {
                    if (activeSection !== "script") {
                      e.currentTarget.style.background = 'var(--hover)';
                    }
                  }}
                  onMouseLeave={(e) => {
                    if (activeSection !== "script") {
                      e.currentTarget.style.background = 'transparent';
                    }
                  }}
                  onClick={() => setActiveSection("script")}
                >
                  📝 대본 작성
                </button>
              </div>
            </div>
          </div>

          {/* 메인 컨텐츠 */}
          <div className="flex-1 overflow-auto">
            {/* 원본 콘텐츠 섹션 */}
            {activeSection === "original" && (
              <div className="p-6">
                <div className="max-w-4xl">
                  <h3 className="text-lg font-semibold mb-4" style={{ color: 'var(--text)' }}>📹 원본 콘텐츠</h3>
                  
                  {/* 메타데이터 */}
                  <div className="rounded-lg p-4 mb-6" style={{ background: 'var(--bg-secondary)' }}>
                    <div className="grid grid-cols-2 md:grid-cols-4 gap-4 text-sm">
                      <div>
                        <div style={{ color: 'var(--text-secondary)' }}>지속시간</div>
                        <div className="font-medium" style={{ color: 'var(--text)' }}>{formatDuration(detail.video.videoDuration)}</div>
                      </div>
                      <div>
                        <div style={{ color: 'var(--text-secondary)' }}>추천율</div>
                        <div className="font-medium" style={{ color: 'var(--text)' }}>{(detail.video.upvoteRatio * 100).toFixed(1)}%</div>
                      </div>
                      <div>
                        <div style={{ color: 'var(--text-secondary)' }}>TTS 처리</div>
                        <div className="font-medium" style={{ color: detail.video.ttsProcessed ? 'var(--success)' : 'var(--text-muted)' }}>
                          {detail.video.ttsProcessed ? '✅ 완료' : '❌ 미완료'}
                        </div>
                      </div>
                      <div>
                        <div style={{ color: 'var(--text-secondary)' }}>편집 완료</div>
                        <div className="font-medium" style={{ color: detail.video.editingCompleted ? 'var(--success)' : 'var(--text-muted)' }}>
                          {detail.video.editingCompleted ? '✅ 완료' : '❌ 미완료'}
                        </div>
                      </div>
                    </div>
                  </div>

                  {/* 원본 텍스트 */}
                  {detail.video.selfText && detail.video.selfText.trim() && (
                    <div className="mb-6">
                      <h4 className="font-semibold mb-3" style={{ color: 'var(--text)' }}>원본 텍스트</h4>
                      <div className="premium-card">
                        <div className="whitespace-pre-wrap leading-relaxed" style={{ color: 'var(--text-secondary)' }}>
                          {detail.video.selfText}
                        </div>
                      </div>
                    </div>
                  )}

                  {/* Transcript */}
                  {detail.transcript && (
                    <div className="mb-6">
                      <h4 className="font-semibold mb-3" style={{ color: 'var(--text)' }}>English Transcript</h4>
                      <div className="premium-card" style={{ background: 'var(--bg-secondary)' }}>
                        <div className="whitespace-pre-wrap leading-relaxed text-sm font-mono" style={{ color: 'var(--text-secondary)' }}>
                          {detail.transcript}
                        </div>
                      </div>
                    </div>
                  )}

                  {/* 링크 */}
                  <div className="flex gap-3">
                    {detail.video.postUrl ? (
                      <a 
                        href={detail.video.postUrl} 
                        target="_blank" 
                        rel="noopener noreferrer"
                        className="premium-btn premium-btn-secondary text-sm"
                      >
                        🔗 원본 Reddit 포스트 보기
                      </a>
                    ) : (
                      <div className="premium-btn premium-btn-secondary text-sm" style={{ opacity: 0.5, cursor: 'not-allowed' }}>
                        🔗 원본 URL 없음
                      </div>
                    )}
                  </div>
                </div>
              </div>
            )}

            {/* 댓글 섹션 */}
            {activeSection === "comments" && (
              <div className="p-6">
                <div className="max-w-4xl">
                  <h3 className="text-lg font-semibold mb-4" style={{ color: 'var(--text)' }}>
                    💬 댓글 ({detail.comments.length}개)
                  </h3>
                  
                  {detail.comments.length === 0 ? (
                    <div className="text-center py-8" style={{ color: 'var(--text-secondary)' }}>
                      댓글이 없습니다.
                    </div>
                  ) : (
                    <div className="space-y-4">
                      {detail.comments
                        .sort((a, b) => (b.score || 0) - (a.score || 0)) // 점수 순으로 정렬
                        .map((comment, index) => (
                        <div 
                          key={comment.id || index} 
                          className={`premium-card ${
                            comment.depth ? `ml-${Math.min(comment.depth * 4, 16)}` : ''
                          }`}
                          style={{
                            background: comment.stickied ? 'var(--success-light)' : 'var(--surface)',
                            borderColor: comment.stickied ? 'var(--success)' : 'var(--border)'
                          }}
                        >
                          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 mb-4">
                            <div className="flex flex-wrap items-center gap-2">
                              <span className="font-semibold" style={{ 
                                color: comment.is_submitter ? 'var(--info)' : 'var(--text)' 
                              }}>
                                {comment.author}
                              </span>
                              
                              <div className="flex items-center gap-2">
                                {comment.is_submitter && (
                                  <span className="premium-badge premium-badge-info">OP</span>
                                )}
                                {comment.distinguished && (
                                  <span className="premium-badge premium-badge-danger">
                                    {comment.distinguished === 'moderator' ? 'MOD' : 'ADMIN'}
                                  </span>
                                )}
                                {comment.stickied && (
                                  <span className="premium-badge premium-badge-success">📌 고정</span>
                                )}
                              </div>
                              
                              <div className="flex items-center gap-2">
                                <span className="premium-badge premium-badge-success">
                                  ⬆️ {comment.score?.toLocaleString() || 0}
                                </span>
                                {comment.ups !== undefined && comment.downs !== undefined && (
                                  <span className="text-xs" style={{ color: 'var(--text-muted)' }}>
                                    (+{comment.ups} / -{comment.downs})
                                  </span>
                                )}
                              </div>
                              
                              {/* 어워드 표시 */}
                              {comment.awards && comment.awards.length > 0 && (
                                <div className="flex items-center gap-1">
                                  {comment.awards.slice(0, 3).map((award, awardIndex) => (
                                    <div key={awardIndex} className="flex items-center">
                                      {award.icon_url ? (
                                        <img 
                                          src={award.icon_url} 
                                          alt={award.name}
                                          className="w-4 h-4"
                                          title={`${award.name} x${award.count}`}
                                        />
                                      ) : (
                                        <span className="text-yellow-500 text-sm" title={`${award.name} x${award.count}`}>
                                          🏆
                                        </span>
                                      )}
                                      {award.count > 1 && (
                                        <span className="text-xs ml-1" style={{ color: 'var(--text-muted)' }}>{award.count}</span>
                                      )}
                                    </div>
                                  ))}
                                  {comment.awards.length > 3 && (
                                    <span className="text-xs" style={{ color: 'var(--text-muted)' }}>+{comment.awards.length - 3}</span>
                                  )}
                                </div>
                              )}
                            </div>
                            
                            <div className="text-xs" style={{ color: 'var(--text-muted)' }}>
                              {comment.created_utc ? formatTimestamp(comment.created_utc) : ''}
                              {comment.depth !== undefined && (
                                <span className="ml-2 px-1.5 py-0.5 rounded text-xs" style={{ background: 'var(--bg-secondary)', color: 'var(--text-muted)' }}>
                                  Level {comment.depth}
                                </span>
                              )}
                            </div>
                          </div>
                          
                          <div className="whitespace-pre-wrap leading-relaxed" style={{ color: 'var(--text-secondary)' }}>
                            {comment.body}
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            )}

            {/* 한국어 해석 섹션 */}
            {activeSection === "korean" && (
              <div className="p-6">
                <div className="max-w-4xl">
                  <h3 className="text-lg font-semibold mb-4" style={{ color: 'var(--text)' }}>🇰🇷 한국어 해석본</h3>
                  
                  {detail.koreanInterpretation ? (
                    <div className="premium-card" style={{ background: 'var(--info-light)', borderColor: 'var(--info)' }}>
                      <div className="whitespace-pre-wrap leading-relaxed" style={{ color: 'var(--text)' }}>
                        {detail.koreanInterpretation}
                      </div>
                    </div>
                  ) : (
                    <div className="text-center py-8" style={{ color: 'var(--text-secondary)' }}>
                      <div className="text-4xl mb-4">📝</div>
                      <div>한국어 해석본이 생성되지 않았습니다.</div>
                      <div className="text-sm mt-2">TTS/STT 파이프라인을 실행하면 자동으로 생성됩니다.</div>
                    </div>
                  )}
                </div>
              </div>
            )}

            {/* 대본 작성 섹션 */}
            {activeSection === "script" && (
              <div className="p-6">
                <div className="max-w-4xl">
                  <h3 className="text-lg font-semibold mb-4" style={{ color: 'var(--text)' }}>📝 대본 작성 도구</h3>
                  
                  <div className="mb-6">
                    <label className="block text-sm font-medium mb-3" style={{ color: 'var(--text-secondary)' }}>
                      프롬프트 템플릿 선택
                    </label>
                    <select 
                      className="premium-select"
                      value={selectedPrompt}
                      onChange={(e) => setSelectedPrompt(e.target.value)}
                    >
                      <option value="">프롬프트를 선택하세요...</option>
                      {scriptPrompts.map(prompt => (
                        <option key={prompt.id} value={prompt.id}>
                          {prompt.name}
                        </option>
                      ))}
                    </select>
                  </div>

                  {selectedPrompt && (
                    <div className="space-y-6">
                      {/* 선택된 프롬프트 정보 */}
                      <div className="premium-card" style={{ background: 'var(--info-light)', borderColor: 'var(--info)' }}>
                        <div className="flex items-start gap-3">
                          <div className="text-2xl">🎯</div>
                          <div>
                            <h4 className="font-semibold mb-2" style={{ color: 'var(--info)' }}>
                              {scriptPrompts.find(p => p.id === selectedPrompt)?.name}
                            </h4>
                            <p className="text-sm" style={{ color: 'var(--text-secondary)' }}>
                              {scriptPrompts.find(p => p.id === selectedPrompt)?.description}
                            </p>
                          </div>
                        </div>
                      </div>

                      {/* 생성된 프롬프트 미리보기 */}
                      <div>
                        <label className="block text-sm font-medium mb-3" style={{ color: 'var(--text-secondary)' }}>
                          생성된 프롬프트 (ChatGPT에 전송될 내용)
                        </label>
                        <div className="premium-card" style={{ background: 'var(--bg-secondary)' }}>
                          <div className="whitespace-pre-wrap leading-relaxed text-sm font-mono" style={{ color: 'var(--text-secondary)' }}>
                            {generatePromptContent(scriptPrompts.find(p => p.id === selectedPrompt)?.template || '')}
                          </div>
                        </div>
                      </div>

                      {/* 액션 버튼들 */}
                      <div className="flex flex-col sm:flex-row gap-4">
                        <button
                          className="premium-btn premium-btn-primary premium-btn-lg flex-1"
                          onClick={() => {
                            const selectedTemplate = scriptPrompts.find(p => p.id === selectedPrompt);
                            if (selectedTemplate) {
                              openChatGPT(generatePromptContent(selectedTemplate.template));
                            }
                          }}
                        >
                          <span>🚀</span>
                          <span>ChatGPT에서 대본 작성하기</span>
                        </button>
                        
                        <button
                          className="premium-btn premium-btn-secondary"
                          onClick={() => {
                            const selectedTemplate = scriptPrompts.find(p => p.id === selectedPrompt);
                            if (selectedTemplate) {
                              navigator.clipboard.writeText(generatePromptContent(selectedTemplate.template));
                              alert('프롬프트가 클립보드에 복사되었습니다! 🎉');
                            }
                          }}
                        >
                          <span>📋</span>
                          <span>프롬프트 복사</span>
                        </button>
                      </div>

                      {/* 도움말 */}
                      <div className="premium-card glass-effect">
                        <div className="flex items-start gap-3">
                          <div className="text-2xl">💡</div>
                          <div>
                            <h4 className="font-semibold mb-3" style={{ color: 'var(--warning)' }}>
                              사용 방법
                            </h4>
                            <div className="space-y-2 text-sm" style={{ color: 'var(--text-secondary)' }}>
                              <div className="flex items-center gap-2">
                                <span className="premium-badge premium-badge-info">1</span>
                                <span>원하는 프롬프트 템플릿을 선택하세요</span>
                              </div>
                              <div className="flex items-center gap-2">
                                <span className="premium-badge premium-badge-info">2</span>
                                <span>'ChatGPT에서 대본 작성하기' 버튼을 클릭하면 새 탭에서 ChatGPT가 열립니다</span>
                              </div>
                              <div className="flex items-center gap-2">
                                <span className="premium-badge premium-badge-info">3</span>
                                <span>프롬프트가 자동으로 입력되어 바로 대본 작성을 시작할 수 있습니다</span>
                              </div>
                              <div className="flex items-center gap-2">
                                <span className="premium-badge premium-badge-warning">TIP</span>
                                <span>프롬프트를 복사해서 다른 AI 도구에서도 사용할 수 있습니다</span>
                              </div>
                            </div>
                          </div>
                        </div>
                      </div>
                    </div>
                  )}

                  {!selectedPrompt && (
                    <div className="text-center py-8" style={{ color: 'var(--text-secondary)' }}>
                      <div className="text-4xl mb-4">🎬</div>
                      <div className="font-medium mb-2">대본 작성을 시작해보세요!</div>
                      <div className="text-sm">
                        위에서 프롬프트 템플릿을 선택하면 
                        <br />
                        이 콘텐츠에 맞는 맞춤형 대본 작성 프롬프트가 생성됩니다.
                      </div>
                    </div>
                  )}
                </div>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}