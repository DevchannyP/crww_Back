"use client";
import { useState, useEffect } from "react";
import { api } from "@/lib/api/client";

export default function TaskMonitor(){
  const [tasks, setTasks] = useState<any[]>([]);
  const [filter, setFilter] = useState<string>("all");
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    fetchTasks();
    const interval = setInterval(fetchTasks, 3000); // 3초마다 새로고침
    return () => clearInterval(interval);
  }, [filter]);

  async function fetchTasks() {
    try {
      const url = filter === "all" ? "/automation/tasks" : `/automation/tasks?status=${filter}`;
      const result = await api(url, { method: "GET" });
      setTasks(Array.isArray(result) ? result : []);
    } catch (error) {
      console.error("작업 목록 조회 실패:", error);
      setTasks([]);
    } finally {
      setLoading(false);
    }
  }

  async function deleteTask(taskId: number) {
    if (!confirm("정말로 이 작업을 삭제하시겠습니까?")) return;
    
    try {
      const result = await api(`/automation/tasks/${taskId}`, { method: "DELETE" }) as any;
      const data = result?.data || result;
      
      if (data.success !== false) {
        alert("✅ " + (data.message || "작업 완료"));
        fetchTasks(); // 목록 새로고침
      } else {
        alert("❌ " + (data.message || "작업 실패"));
      }
    } catch (error: any) {
      alert("❌ 삭제 중 오류가 발생했습니다: " + error.message);
    }
  }

  async function cleanupTasks() {
    if (!confirm("완료되거나 실패한 모든 작업을 정리하시겠습니까?")) return;
    
    try {
      const result = await api("/automation/tasks/cleanup", { method: "DELETE" }) as any;
      const data = result?.data || result;
      
      if (data.success !== false) {
        alert("✅ " + (data.message || "작업 완료"));
        fetchTasks(); // 목록 새로고침
      } else {
        alert("❌ " + (data.message || "작업 실패"));
      }
    } catch (error: any) {
      alert("❌ 정리 중 오류가 발생했습니다: " + error.message);
    }
  }

  async function deleteAllTasks() {
    if (!confirm("⚠️ 경고: 모든 작업 기록을 삭제하시겠습니까?\n\n실행 중인 작업은 자동으로 중지됩니다.\n이 작업은 되돌릴 수 없습니다.")) return;
    
    try {
      const deleteResult = await api("/automation/tasks/cleanup-all", { method: "DELETE" }) as any;
      const deleteData = deleteResult?.data || deleteResult;
      
      if (deleteData.success) {
        alert("✅ " + deleteData.message);
        fetchTasks(); // 목록 새로고침
      } else {
        alert("❌ " + (deleteData.message || "전체 삭제에 실패했습니다"));
      }
    } catch (error: any) {
      alert("❌ 전체 삭제 중 오류가 발생했습니다: " + error.message);
    }
  }

  function getStatusBadge(status: string) {
    const styles = {
      PENDING: "premium-badge premium-badge-warning",
      RUNNING: "premium-badge premium-badge-info",
      COMPLETED: "premium-badge premium-badge-success", 
      FAILED: "premium-badge premium-badge-danger"
    };
    return styles[status as keyof typeof styles] || "premium-badge premium-badge-neutral";
  }

  function formatDate(dateString: string) {
    return new Date(dateString).toLocaleString('ko-KR');
  }

  return (
    <div>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 'var(--space-5)' }}>
        <h3 style={{ fontSize: '20px', fontWeight: 700, margin: 0, color: 'var(--text)' }}>
          📊 실시간 작업 현황
        </h3>
        <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)' }}>
          <select 
            className="toss-select"
            style={{ width: 'auto', minWidth: '120px' }}
            value={filter}
            onChange={(e) => setFilter(e.target.value)}
          >
            <option value="all">🔍 전체 보기</option>
            <option value="PENDING">⏳ 대기중</option>
            <option value="RUNNING">🚀 실행중</option>
            <option value="COMPLETED">✅ 완료</option>
            <option value="FAILED">❌ 실패</option>
          </select>
          <button 
            className="toss-btn toss-btn-outline"
            onClick={fetchTasks}
          >
            🔄 새로고침
          </button>
          <button 
            className="toss-btn toss-btn-danger"
            onClick={cleanupTasks}
            style={{ fontSize: '14px' }}
          >
            🗑️ 완료/실패 작업 정리
          </button>
          <button 
            className="toss-btn"
            onClick={deleteAllTasks}
            style={{ 
              fontSize: '14px',
              backgroundColor: 'var(--danger)',
              color: 'white',
              border: '2px solid var(--danger)'
            }}
          >
            💥 전체 기록 삭제
          </button>
        </div>
      </div>

      {loading ? (
        <div style={{ textAlign: 'center', padding: 'var(--space-10)', color: 'var(--muted)' }}>
          <div style={{ marginBottom: 'var(--space-3)', fontSize: '24px' }}>⏳</div>
          <div>작업 목록을 불러오고 있어요...</div>
        </div>
      ) : (
        <div style={{ borderRadius: 'var(--radius-lg)', overflow: 'hidden', border: '1px solid var(--border)' }}>
          <table className="toss-table">
            <thead>
              <tr>
                <th style={{ textAlign: 'center' }}>ID</th>
                <th>작업 유형</th>
                <th style={{ textAlign: 'center' }}>상태</th>
                <th>진행률</th>
                <th>현재 작업</th>
                <th>시작 시간</th>
                <th style={{ textAlign: 'center' }}>액션</th>
              </tr>
            </thead>
            <tbody>
              {tasks.length === 0 ? (
                <tr>
                  <td colSpan={7} style={{ textAlign: 'center', padding: 'var(--space-10)', color: 'var(--muted)' }}>
                    <div style={{ marginBottom: 'var(--space-3)', fontSize: '48px', opacity: 0.3 }}>📭</div>
                    <div>아직 실행된 작업이 없어요</div>
                    <div style={{ fontSize: '13px', marginTop: 'var(--space-2)' }}>
                      '자동 제작 시작하기' 버튼을 눌러보세요!
                    </div>
                  </td>
                </tr>
              ) : (
                tasks.map((task: any) => (
                  <tr key={task.id}>
                    <td style={{ textAlign: 'center', fontFamily: 'monospace', fontWeight: 600 }}>
                      #{task.id}
                    </td>
                    <td>
                      <div style={{ fontWeight: 500 }}>
                        {task.taskType === 'COMPLETE_AUTOMATION' ? '🎬 전체 자동화' : 
                         task.taskType === 'REDDIT_CRAWLING' ? '📱 Reddit 수집' :
                         task.taskType === 'VIDEO_PROCESSING' ? '🎥 영상 처리' :
                         task.taskType}
                      </div>
                    </td>
                    <td style={{ textAlign: 'center' }}>
                      <span 
                        className="toss-badge"
                        style={{
                          background: task.status === 'COMPLETED' ? 'rgba(22,163,74,.12)' :
                                     task.status === 'RUNNING' ? 'rgba(37,99,255,.12)' :
                                     task.status === 'FAILED' ? 'rgba(239,68,68,.12)' : 'rgba(245,158,11,.12)',
                          color: task.status === 'COMPLETED' ? 'var(--success)' :
                                task.status === 'RUNNING' ? 'var(--primary)' :
                                task.status === 'FAILED' ? 'var(--danger)' : 'var(--warning)'
                        }}
                      >
                        {task.status === 'COMPLETED' ? '✅ 완료' :
                         task.status === 'RUNNING' ? '🚀 실행중' :
                         task.status === 'FAILED' ? '❌ 실패' :
                         task.status === 'PENDING' ? '⏳ 대기' : task.status}
                      </span>
                    </td>
                    <td style={{ minWidth: '120px' }}>
                      <div className="toss-progress" style={{ marginBottom: '4px' }}>
                        <div 
                          className="toss-progress-bar"
                          style={{ width: `${task.progress || 0}%` }}
                        />
                      </div>
                      <div style={{ fontSize: '12px', color: 'var(--muted)', textAlign: 'center' }}>
                        {task.progress || 0}%
                      </div>
                    </td>
                    <td style={{ maxWidth: '200px' }}>
                      <div style={{ 
                        overflow: 'hidden', 
                        textOverflow: 'ellipsis', 
                        whiteSpace: 'nowrap',
                        color: task.errorMessage ? 'var(--danger)' : 'var(--text)'
                      }}>
                        {task.errorMessage ? `😅 ${task.errorMessage}` : 
                         task.inputData ? `${task.inputData}` : '⏳ 대기 중'}
                      </div>
                    </td>
                    <td style={{ color: 'var(--muted)', fontSize: '13px' }}>
                      {formatDate(task.createdAt)}
                    </td>
                    <td style={{ textAlign: 'center' }}>
                      {task.status !== 'RUNNING' ? (
                        <button
                          className="toss-btn toss-btn-danger toss-btn-sm"
                          onClick={() => deleteTask(task.id)}
                          style={{ 
                            fontSize: '12px',
                            padding: '4px 8px',
                            opacity: 0.8
                          }}
                          title="작업 삭제"
                        >
                          🗑️
                        </button>
                      ) : (
                        <span 
                          style={{ 
                            color: 'var(--muted)', 
                            fontSize: '12px' 
                          }}
                          title="실행 중인 작업은 삭제할 수 없습니다"
                        >
                          🚫
                        </span>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      )}

      {tasks.length > 0 && (
        <div style={{ 
          marginTop: 'var(--space-4)', 
          padding: 'var(--space-3)', 
          background: 'rgba(37,99,255,.05)', 
          borderRadius: 'var(--radius-md)',
          border: '1px solid rgba(37,99,255,.1)',
          fontSize: '13px',
          color: 'var(--primary)'
        }}>
          💡 <strong>실시간 업데이트:</strong> 작업 상태는 3초마다 자동으로 새로고침됩니다
        </div>
      )}
    </div>
  );
}