"use client";
import { useState, useEffect } from "react";
import { api } from "@/lib/api/client";

export default function ConfigPanel(){
  const [configs, setConfigs] = useState<any[]>([]);
  const [editingConfig, setEditingConfig] = useState<any>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    fetchConfigs();
  }, []);

  async function fetchConfigs() {
    try {
      const result = await api("/automation/config", { method: "GET" });
      setConfigs(Array.isArray(result) ? result : []);
    } catch (error) {
      console.error("설정 조회 실패:", error);
    } finally {
      setLoading(false);
    }
  }

  async function updateConfig(key: string, value: string) {
    try {
      await api("/automation/config", { 
        method: "POST", 
        body: JSON.stringify({ key, value })
      });
      await fetchConfigs();
      setEditingConfig(null);
    } catch (error) {
      console.error("설정 업데이트 실패:", error);
    }
  }

  function startEdit(config: any) {
    setEditingConfig({ ...config, newValue: config.value === "***" ? "" : config.value });
  }

  function handleSave() {
    if (editingConfig) {
      updateConfig(editingConfig.key, editingConfig.newValue);
    }
  }

  function getConfigIcon(key: string) {
    if (key.includes('reddit')) return '📱';
    if (key.includes('ytdlp') || key.includes('download')) return '📁';
    if (key.includes('google') || key.includes('tts')) return '🎤';
    if (key.includes('api')) return '🔑';
    return '⚙️';
  }

  function getConfigFriendlyName(key: string) {
    const friendlyNames: Record<string, string> = {
      'reddit.client_id': 'Reddit 앱 ID',
      'reddit.client_secret': 'Reddit 비밀키',
      'reddit.user_agent': 'Reddit 사용자 에이전트',
      'ytdlp.path': 'yt-dlp 프로그램 위치',
      'download.base_path': '다운로드 저장 폴더',
      'google.tts.api_key': 'Google TTS API 키'
    };
    return friendlyNames[key] || key;
  }

  return (
    <div>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 'var(--space-5)' }}>
        <h3 style={{ fontSize: '20px', fontWeight: 700, margin: 0, color: 'var(--text)' }}>
          ⚙️ 시스템 설정
        </h3>
        <button 
          className="toss-btn toss-btn-outline"
          onClick={fetchConfigs}
        >
          🔄 설정 새로고침
        </button>
      </div>

      {loading ? (
        <div style={{ textAlign: 'center', padding: 'var(--space-10)', color: 'var(--muted)' }}>
          <div style={{ marginBottom: 'var(--space-3)', fontSize: '24px' }}>⏳</div>
          <div>설정을 불러오고 있어요...</div>
        </div>
      ) : (
        <div style={{ display: 'grid', gap: 'var(--space-4)' }}>
          {configs.map((config: any) => (
            <div 
              key={config.id} 
              style={{
                background: 'var(--surface)',
                border: '1px solid var(--border)',
                borderRadius: 'var(--radius-lg)',
                padding: 'var(--space-5)'
              }}
            >
              <div style={{ 
                display: 'grid', 
                gridTemplateColumns: '1fr 2fr auto', 
                gap: 'var(--space-4)', 
                alignItems: 'start' 
              }}>
                <div>
                  <div style={{ 
                    fontSize: '15px', 
                    fontWeight: 600, 
                    color: 'var(--text)', 
                    marginBottom: 'var(--space-1)',
                    display: 'flex',
                    alignItems: 'center',
                    gap: 'var(--space-2)'
                  }}>
                    <span>{getConfigIcon(config.key)}</span>
                    {getConfigFriendlyName(config.key)}
                  </div>
                  <div style={{ fontSize: '13px', color: 'var(--muted)' }}>
                    {config.description}
                  </div>
                </div>
                
                <div style={{ 
                  fontFamily: 'monospace', 
                  fontSize: '13px', 
                  background: 'rgba(0,0,0,.03)', 
                  padding: 'var(--space-3)', 
                  borderRadius: 'var(--radius-md)',
                  border: '1px solid var(--border)'
                }}>
                  {editingConfig?.id === config.id ? (
                    <input
                      type={config.isEncrypted ? "password" : "text"}
                      className="toss-input"
                      style={{ 
                        width: '100%', 
                        fontFamily: 'monospace', 
                        fontSize: '13px',
                        padding: '8px 12px'
                      }}
                      value={editingConfig.newValue}
                      onChange={(e) => setEditingConfig({...editingConfig, newValue: e.target.value})}
                      placeholder={config.isEncrypted ? "새 값을 입력하세요" : config.value}
                    />
                  ) : (
                    <span style={{ 
                      color: config.isEncrypted ? 'var(--muted)' : 'var(--text)',
                      wordBreak: 'break-all'
                    }}>
                      {config.value}
                    </span>
                  )}
                </div>
                
                <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)' }}>
                  {editingConfig?.id === config.id ? (
                    <>
                      <button 
                        className="toss-btn"
                        style={{ 
                          background: 'var(--success)',
                          color: 'white',
                          fontSize: '12px',
                          padding: '8px 12px'
                        }}
                        onClick={handleSave}
                      >
                        ✅ 저장
                      </button>
                      <button 
                        className="toss-btn toss-btn-outline"
                        style={{ fontSize: '12px', padding: '8px 12px' }}
                        onClick={() => setEditingConfig(null)}
                      >
                        ✖️ 취소
                      </button>
                    </>
                  ) : (
                    <button 
                      className="toss-btn toss-btn-ghost"
                      style={{ fontSize: '12px', padding: '8px 12px' }}
                      onClick={() => startEdit(config)}
                    >
                      ✏️ 편집
                    </button>
                  )}
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      <div style={{ 
        background: 'rgba(245,158,11,.05)', 
        border: '1px solid rgba(245,158,11,.2)', 
        borderRadius: 'var(--radius-lg)', 
        padding: 'var(--space-5)',
        marginTop: 'var(--space-5)'
      }}>
        <h4 style={{ 
          fontSize: '16px', 
          fontWeight: 700, 
          color: 'var(--warning)', 
          margin: '0 0 var(--space-3) 0' 
        }}>
          💡 필수 설정 가이드
        </h4>
        <div style={{ fontSize: '13px', color: 'var(--warning)', lineHeight: 1.6 }}>
          <div style={{ marginBottom: 'var(--space-2)' }}>
            <strong>📱 Reddit API:</strong> Reddit 개발자 페이지에서 앱을 등록하고 ID와 비밀키를 받으세요
          </div>
          <div style={{ marginBottom: 'var(--space-2)' }}>
            <strong>📁 yt-dlp:</strong> 유튜브 다운로드 도구를 설치하고 실행 파일 경로를 입력하세요
          </div>
          <div style={{ marginBottom: 'var(--space-2)' }}>
            <strong>💾 저장 폴더:</strong> 다운로드한 파일들을 저장할 폴더 경로를 지정하세요
          </div>
          <div>
            <strong>🎤 Google TTS:</strong> 음성 변환을 위한 Google Cloud API 키를 설정하세요
          </div>
        </div>
      </div>
    </div>
  );
}