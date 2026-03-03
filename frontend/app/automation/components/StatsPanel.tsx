"use client";
import { useState, useEffect } from "react";
import { api } from "@/lib/api/client";

export default function StatsPanel(){
  const [stats, setStats] = useState<any>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    fetchStats();
    const interval = setInterval(fetchStats, 10000); // 10초마다 새로고침
    return () => clearInterval(interval);
  }, []);

  async function fetchStats() {
    try {
      const result = await api("/automation/stats", { method: "GET" });
      setStats(result);
    } catch (error) {
      console.error("통계 조회 실패:", error);
    } finally {
      setLoading(false);
    }
  }

  if (loading) {
    return (
      <div style={{ textAlign: 'center', padding: 'var(--space-10)', color: 'var(--muted)' }}>
        <div style={{ marginBottom: 'var(--space-3)', fontSize: '24px' }}>⏳</div>
        <div>통계를 계산하고 있어요...</div>
      </div>
    );
  }

  if (!stats) {
    return (
      <div style={{ 
        textAlign: 'center', 
        padding: 'var(--space-10)', 
        color: 'var(--muted)',
        background: 'var(--surface)',
        border: '1px solid var(--border)',
        borderRadius: 'var(--radius-lg)'
      }}>
        <div style={{ marginBottom: 'var(--space-3)', fontSize: '48px', opacity: 0.3 }}>📊</div>
        <div style={{ fontWeight: 600, marginBottom: 'var(--space-2)' }}>통계 데이터를 불러올 수 없어요</div>
        <div style={{ fontSize: '13px' }}>잠시 후 다시 시도해주세요</div>
      </div>
    );
  }

  return (
    <div>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 'var(--space-6)' }}>
        <h3 style={{ fontSize: '20px', fontWeight: 700, margin: 0, color: 'var(--text)' }}>
          📈 성과 대시보드
        </h3>
        <button 
          className="toss-btn toss-btn-outline"
          onClick={fetchStats}
        >
          🔄 실시간 새로고침
        </button>
      </div>

      {/* 주요 지표 카드 */}
      <div style={{ 
        display: 'grid', 
        gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', 
        gap: 'var(--space-4)',
        marginBottom: 'var(--space-6)'
      }}>
        <div style={{
          background: 'var(--surface)',
          border: '1px solid var(--border)',
          borderRadius: 'var(--radius-lg)',
          padding: 'var(--space-4)'
        }}>
          <div style={{ display: 'flex', alignItems: 'center' }}>
            <div style={{ 
              padding: 'var(--space-3)', 
              background: 'rgba(37,99,255,.12)', 
              borderRadius: 'var(--radius-md)',
              fontSize: '24px'
            }}>
              📊
            </div>
            <div style={{ marginLeft: 'var(--space-3)' }}>
              <div style={{ fontSize: '28px', fontWeight: 700, color: 'var(--text)' }}>{stats.totalTasks}</div>
              <div style={{ fontSize: '13px', color: 'var(--muted)' }}>총 실행한 작업</div>
            </div>
          </div>
        </div>

        <div style={{
          background: 'var(--surface)',
          border: '1px solid var(--border)',
          borderRadius: 'var(--radius-lg)',
          padding: 'var(--space-4)'
        }}>
          <div style={{ display: 'flex', alignItems: 'center' }}>
            <div style={{ 
              padding: 'var(--space-3)', 
              background: 'rgba(22,163,74,.12)', 
              borderRadius: 'var(--radius-md)',
              fontSize: '24px'
            }}>
              ✅
            </div>
            <div style={{ marginLeft: 'var(--space-3)' }}>
              <div style={{ fontSize: '28px', fontWeight: 700, color: 'var(--success)' }}>{stats.completedTasks}</div>
              <div style={{ fontSize: '13px', color: 'var(--muted)' }}>성공적으로 완료</div>
            </div>
          </div>
        </div>

        <div style={{
          background: 'var(--surface)',
          border: '1px solid var(--border)',
          borderRadius: 'var(--radius-lg)',
          padding: 'var(--space-4)'
        }}>
          <div style={{ display: 'flex', alignItems: 'center' }}>
            <div style={{ 
              padding: 'var(--space-3)', 
              background: 'rgba(239,68,68,.12)', 
              borderRadius: 'var(--radius-md)',
              fontSize: '24px'
            }}>
              ❌
            </div>
            <div style={{ marginLeft: 'var(--space-3)' }}>
              <div style={{ fontSize: '28px', fontWeight: 700, color: 'var(--danger)' }}>{stats.failedTasks}</div>
              <div style={{ fontSize: '13px', color: 'var(--muted)' }}>실패한 작업</div>
            </div>
          </div>
        </div>

        <div style={{
          background: 'var(--surface)',
          border: '1px solid var(--border)',
          borderRadius: 'var(--radius-lg)',
          padding: 'var(--space-4)'
        }}>
          <div style={{ display: 'flex', alignItems: 'center' }}>
            <div style={{ 
              padding: 'var(--space-3)', 
              background: 'rgba(139,69,19,.12)', 
              borderRadius: 'var(--radius-md)',
              fontSize: '24px'
            }}>
              🎬
            </div>
            <div style={{ marginLeft: 'var(--space-3)' }}>
              <div style={{ fontSize: '28px', fontWeight: 700, color: '#8b4513' }}>{stats.totalPosts}</div>
              <div style={{ fontSize: '13px', color: 'var(--muted)' }}>수집한 콘텐츠</div>
            </div>
          </div>
        </div>
      </div>

      {/* 성공률 표시 */}
      <div style={{
        background: 'var(--surface)',
        border: '1px solid var(--border)',
        borderRadius: 'var(--radius-lg)',
        padding: 'var(--space-6)',
        marginBottom: 'var(--space-6)'
      }}>
        <h4 style={{ fontWeight: 700, margin: '0 0 var(--space-4) 0', fontSize: '18px', color: 'var(--text)' }}>
          🎯 작업 성공률
        </h4>
        <div style={{ display: 'flex', alignItems: 'center' }}>
          <div style={{ flex: 1 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '14px', marginBottom: 'var(--space-2)' }}>
              <span style={{ color: 'var(--text)', fontWeight: 600 }}>전체 성공률</span>
              <span style={{ color: 'var(--success)', fontWeight: 700 }}>{stats.successRate.toFixed(1)}%</span>
            </div>
            <div className="toss-progress">
              <div 
                className="toss-progress-bar"
                style={{ 
                  width: `${stats.successRate}%`,
                  background: stats.successRate >= 80 ? 'var(--success)' : 
                             stats.successRate >= 50 ? 'var(--warning)' : 'var(--danger)'
                }}
              />
            </div>
          </div>
          <div style={{ marginLeft: 'var(--space-6)', textAlign: 'right' }}>
            <div style={{ 
              fontSize: '32px', 
              fontWeight: 700, 
              color: stats.successRate >= 80 ? 'var(--success)' : 
                     stats.successRate >= 50 ? 'var(--warning)' : 'var(--danger)'
            }}>
              {stats.successRate.toFixed(1)}%
            </div>
            <div style={{ fontSize: '12px', color: 'var(--muted)' }}>
              {stats.successRate >= 80 ? '🎉 훌륭해요!' : 
               stats.successRate >= 50 ? '👍 괜찮아요' : '🔧 개선 필요'}
            </div>
          </div>
        </div>
      </div>

      {/* 시스템 정보 */}
      <div style={{ 
        background: 'linear-gradient(135deg, rgba(37,99,255,.05), rgba(37,99,255,.08))', 
        border: '1px solid rgba(37,99,255,.2)', 
        borderRadius: 'var(--radius-lg)', 
        padding: 'var(--space-5)'
      }}>
        <h4 style={{ 
          fontWeight: 700, 
          margin: '0 0 var(--space-3) 0', 
          color: 'var(--primary)',
          fontSize: '16px'
        }}>
          💡 스마트 자동화 시스템 현황
        </h4>
        <div style={{ 
          display: 'grid', 
          gridTemplateColumns: 'repeat(auto-fit, minmax(250px, 1fr))', 
          gap: 'var(--space-4)', 
          fontSize: '14px' 
        }}>
          <div>
            <div style={{ color: 'var(--primary)', fontWeight: 600, marginBottom: 'var(--space-1)' }}>
              🔄 자동화 플로우
            </div>
            <div style={{ color: 'var(--text)', lineHeight: 1.4 }}>
              Reddit 수집 → 카테고리 분류 → 영상 다운로드 → 음성 변환 → 자막 생성
            </div>
          </div>
          <div>
            <div style={{ color: 'var(--primary)', fontWeight: 600, marginBottom: 'var(--space-1)' }}>
              📂 지원 카테고리
            </div>
            <div style={{ color: 'var(--text)', lineHeight: 1.4 }}>
              😂 웃긴콘텐츠, 🎮 게임, 🐾 동물, ⚽ 스포츠, 📰 뉴스 등
            </div>
          </div>
        </div>
      </div>

      {/* 실시간 업데이트 안내 */}
      <div style={{ 
        marginTop: 'var(--space-4)', 
        padding: 'var(--space-3)', 
        background: 'rgba(22,163,74,.05)', 
        borderRadius: 'var(--radius-md)',
        border: '1px solid rgba(22,163,74,.1)',
        fontSize: '13px',
        color: 'var(--success)'
      }}>
        ⚡ <strong>실시간 업데이트:</strong> 통계는 10초마다 자동으로 갱신됩니다
      </div>
    </div>
  );
}