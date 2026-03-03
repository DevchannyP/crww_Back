"use client";
import { useState, useEffect } from "react";
import { api } from "@/lib/api/client";

export default function AutomationControl(){
  const [isRunning, setIsRunning] = useState(false);
  const [message, setMessage] = useState<string>("");
  const [actuallyRunning, setActuallyRunning] = useState(false);

  // 실제 자동화 상태를 주기적으로 확인
  useEffect(() => {
    const checkStatus = async () => {
      try {
        const result = await api("/automation/tasks?status=RUNNING", { method: "GET" }) as any;
        // API 응답을 직접 배열로 받거나 data 속성에 있을 수 있음
        const tasks = Array.isArray(result) ? result : (result?.data || result);
        const hasRunningTasks = Array.isArray(tasks) && tasks.length > 0;
        setActuallyRunning(hasRunningTasks);
        // 실행중 작업 확인 로그 제거됨
      } catch (error) {
        console.warn("⚠️ 상태 체크 오류:", error);
        // 오류가 있어도 상태 체크는 계속 진행
      }
    };

    checkStatus(); // 초기 확인
    const interval = setInterval(checkStatus, 3000); // 3초마다 확인

    return () => clearInterval(interval);
  }, []);

  async function runAutomation(){
    if(isRunning || actuallyRunning) return;
    
    setIsRunning(true);
    setMessage("🎬 동영상 다운로드를 시작합니다...");
    
    try {
      const result = await api("/automation/run", { method: "POST" });
      const responseData = (result as any)?.data || result;
      
      if (responseData?.success !== false) {
        setMessage("✨ " + (responseData?.message || "동영상 다운로드가 시작되었어요! '📊 진행 상황'에서 실시간으로 확인하세요."));
        
        // 시작 즉시 중지 버튼 활성화 (더 빠른 응답성)
        setActuallyRunning(true);
      } else {
        setMessage("😅 " + (responseData?.message || responseData?.error || "작업 시작에 실패했습니다"));
      }
    } catch (error: any) {
      setMessage("😅 앗, 뭔가 문제가 생겼어요: " + (error.message || "다시 시도해주세요"));
    } finally {
      setIsRunning(false);
    }
  }

  async function stopAutomation(){
    if (!actuallyRunning) return;
    
    setMessage("⛔ 자동화 작업을 중지하고 있습니다...");
    
    try {
      const result = await api("/automation/stop", { method: "POST" });
      const responseData = (result as any)?.data || result;
      
      if (responseData?.success !== false) {
        setMessage("🛑 " + (responseData?.message || "자동화 작업이 중지되었습니다."));
        // 중지 후 상태 즉시 업데이트
        setActuallyRunning(false);
      } else {
        setMessage("😅 " + (responseData?.message || responseData?.error || "중지 요청에 실패했습니다"));
      }
    } catch (error: any) {
      setMessage("😅 중지 요청 중 문제가 생겼어요: " + (error.message || "다시 시도해주세요"));
    }
  }

  return (
    <div className="text-center">
      <div className="mb-8">
        <h2 className="text-3xl font-bold mb-4 text-gradient">
          🎬 한 번의 클릭으로 완성하는 스마트 다운로드
        </h2>
        <p style={{ color: 'var(--text-secondary)' }} className="text-lg max-w-2xl mx-auto leading-relaxed">
          48시간 이내 최신 인기 동영상을 AI가 엄선하여 자동 다운로드하고,<br />
          자막까지 완벽하게 생성해주는 프리미엄 자동화 시스템 ✨
        </p>
      </div>

      <div className="premium-card mb-8">
        <div className="grid grid-cols-1 md:grid-cols-3 lg:grid-cols-5 gap-4">
          <div className="premium-card text-center" style={{ background: 'var(--danger-light)', borderColor: 'var(--danger)' }}>
            <div className="font-bold text-lg mb-2" style={{ color: 'var(--danger)' }}>🔐 1단계</div>
            <div style={{ color: 'var(--text-secondary)' }} className="text-sm">안전한 로그인</div>
          </div>
          <div className="premium-card text-center" style={{ background: 'var(--warning-light)', borderColor: 'var(--warning)' }}>
            <div className="font-bold text-lg mb-2" style={{ color: 'var(--warning)' }}>🎯 2단계</div>
            <div style={{ color: 'var(--text-secondary)' }} className="text-sm">AI 콘텐츠 선별</div>
          </div>
          <div className="premium-card text-center" style={{ background: 'var(--info-light)', borderColor: 'var(--info)' }}>
            <div className="font-bold text-lg mb-2" style={{ color: 'var(--info)' }}>📊 3단계</div>
            <div style={{ color: 'var(--text-secondary)' }} className="text-sm">인기도 분석</div>
          </div>
          <div className="premium-card text-center" style={{ background: 'var(--success-light)', borderColor: 'var(--success)' }}>
            <div className="font-bold text-lg mb-2" style={{ color: 'var(--success)' }}>💾 4단계</div>
            <div style={{ color: 'var(--text-secondary)' }} className="text-sm">자동 다운로드</div>
          </div>
          <div className="premium-card text-center" style={{ background: 'var(--selected)', borderColor: 'var(--primary)' }}>
            <div className="font-bold text-lg mb-2" style={{ color: 'var(--primary-foreground)' }}>🎤 5단계</div>
            <div style={{ color: 'var(--text-secondary)' }} className="text-sm">자막 생성</div>
          </div>
        </div>
      </div>

      <div className="flex flex-col sm:flex-row gap-4 justify-center items-center mb-8">
        <button
          className={`premium-btn premium-btn-lg ${(isRunning || actuallyRunning) ? '' : 'premium-btn-primary'}`}
          style={{
            background: (isRunning || actuallyRunning) ? 'var(--bg-secondary)' : undefined,
            color: (isRunning || actuallyRunning) ? 'var(--text-disabled)' : undefined,
            cursor: (isRunning || actuallyRunning) ? 'not-allowed' : 'pointer',
            minWidth: '280px'
          }}
          onClick={runAutomation}
          disabled={isRunning || actuallyRunning}
        >
          {(isRunning || actuallyRunning) ? (
            <div className="flex items-center gap-3">
              <div className="premium-skeleton w-5 h-5 rounded-full animate-pulse"></div>
              <span>{isRunning ? "AI가 작업을 시작하고 있어요..." : "AI가 작업 중이에요..."}</span>
            </div>
          ) : (
            <div className="flex items-center gap-2">
              <span>🚀</span>
              <span>스마트 다운로드 시작</span>
            </div>
          )}
        </button>
        
        <button 
          className="premium-btn premium-btn-danger premium-btn-sm"
          style={{
            opacity: actuallyRunning ? 1 : 0.5,
            cursor: actuallyRunning ? 'pointer' : 'not-allowed'
          }}
          onClick={stopAutomation}
          disabled={!actuallyRunning}
        >
          <span>⛔</span>
          <span>중지</span>
        </button>
      </div>

      {message && (
        <div className={`premium-card mb-6 text-center ${
          message.startsWith("✨") ? 'premium-badge-success' :
          message.startsWith("😅") ? 'premium-badge-danger' : 'premium-badge-info'
        }`} style={{
          background: message.startsWith("✨") ? 'var(--success-light)' :
                     message.startsWith("😅") ? 'var(--danger-light)' : 'var(--info-light)',
          borderColor: message.startsWith("✨") ? 'var(--success)' :
                      message.startsWith("😅") ? 'var(--danger)' : 'var(--info)',
          color: message.startsWith("✨") ? 'var(--success)' :
                 message.startsWith("😅") ? 'var(--danger)' : 'var(--info)'
        }}>
          <div className="text-lg font-semibold">
            {message}
          </div>
        </div>
      )}

      <div className="premium-card glass-effect text-left">
        <div className="flex items-start gap-3">
          <div style={{ color: 'var(--warning)' }} className="text-2xl">💡</div>
          <div>
            <h3 className="font-bold mb-3" style={{ color: 'var(--warning)' }}>
              프리미엄 기능 안내
            </h3>
            <div className="space-y-2 text-sm" style={{ color: 'var(--text-secondary)' }}>
              <div className="flex items-center gap-2">
                <span className="premium-badge premium-badge-success">NEW</span>
                <span>48시간 이내 최신 콘텐츠만 선별 다운로드</span>
              </div>
              <div className="flex items-center gap-2">
                <span className="premium-badge premium-badge-info">AI</span>
                <span>댓글 반응까지 분석한 종합 인기도 알고리즘</span>
              </div>
              <div className="flex items-center gap-2">
                <span className="premium-badge premium-badge-warning">LIMIT</span>
                <span>상위 200개 동영상으로 최적화된 선별</span>
              </div>
              <div className="flex items-center gap-2">
                <span className="premium-badge premium-badge-neutral">REQ</span>
                <span>yt-dlp, ffmpeg, python 설치 필요</span>
              </div>
            </div>
          </div>
        </div>
      </div>

      <style jsx>{`
        @keyframes spin {
          from { transform: rotate(0deg); }
          to { transform: rotate(360deg); }
        }
      `}</style>
    </div>
  );
}