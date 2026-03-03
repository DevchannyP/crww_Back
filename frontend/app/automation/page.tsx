"use client";
import { useState } from "react";
import AutomationControl from "./components/AutomationControl";
import TaskMonitor from "./components/TaskMonitor";
import PostViewer from "./components/PostViewer";
import ConfigPanel from "./components/ConfigPanel";
import StatsPanel from "./components/StatsPanel";
import FolderTracker from "./components/FolderTracker";
import TtsStPipelineControl from "./components/TtsStPipelineControl";
import ScriptTemplateManager from "./components/ScriptTemplateManager";
import TtsTemplateManager from "./components/TtsTemplateManager";
import VideoJobManager from "./components/VideoJobManager";
import WorkflowManager from "./components/WorkflowManager";
import HelpButton from "@/components/HelpButton";

export default function AutomationPage(){
  const [activeTab, setActiveTab] = useState<string>("workflow"); // 기본 탭을 통합작업으로 변경

  const helpContent = {
    title: "스마트 동영상 다운로드",
    description: "Reddit에서 인기 영상을 찾아서 자동으로 다운로드하고, 자막을 뽑아내는 똑똑한 도구입니다. 복잡한 작업을 한 번의 클릭으로 처리해드려요!",
    steps: [
      "🎯 '동영상 다운로드 시작' 버튼을 한 번 클릭하세요",
      "📱 시스템이 Reddit에서 인기 영상을 자동으로 찾습니다",
      "📂 영상을 카테고리별로 정리해서 다운로드합니다",
      "🎤 음성을 텍스트로 변환해서 자막을 만들어 드립니다",
      "📊 '진행 상황'에서 실시간으로 작업을 확인하세요"
    ],
    tips: [
      "작업 중에는 브라우저를 닫지 마세요 (백그라운드에서 계속 실행됩니다)",
      "'수집된 콘텐츠'에서 어떤 영상이 다운로드됐는지 확인할 수 있어요",
      "'통계'에서 성공률과 전체 현황을 한눈에 볼 수 있습니다"
    ],
    warnings: [
      "yt-dlp, ffmpeg, python이 컴퓨터에 설치되어 있어야 합니다",
      "다운로드 폴더에 충분한 저장공간이 있는지 미리 확인하세요",
      "인터넷 연결이 불안정하면 다운로드가 실패할 수 있습니다"
    ]
  };

  const tabs = [
    { id: "workflow", label: "🎯 통합 작업 (메인)", icon: "✨" },
    { id: "posts", label: "📱 수집된 콘텐츠", icon: "📋" },
    { id: "control", label: "🎬 동영상 다운로드", icon: "📥" },
    { id: "tasks", label: "📊 진행 상황", icon: "⏳" },
    { id: "tts-stt", label: "🎙️ TTS/STT 파이프라인", icon: "🤖" },
    { id: "script-templates", label: "📝 대본 템플릿", icon: "📄" },
    { id: "tts-templates", label: "🎤 TTS 템플릿", icon: "🔊" },
    { id: "video-jobs", label: "🎬 비디오 작업", icon: "🎞️" },
    { id: "folders", label: "📂 폴더 관리", icon: "🗂️" },
    { id: "config", label: "⚙️ 설정", icon: "🔧" },
    { id: "stats", label: "📈 통계", icon: "📊" }
  ];

  return (
    <main className="space-y-8">
      <div className="premium-card premium-card-elevated">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
          <div>
            <h1 className="text-4xl font-bold mb-2 text-gradient">
              🎬 스마트 콘텐츠 제작소
            </h1>
            <p style={{ color: 'var(--text-secondary)' }} className="text-lg">
              AI 기반 Reddit 콘텐츠 자동화 → 영상 다운로드 → 자막 생성 → 완성! ✨
            </p>
          </div>
          <div className="flex flex-col sm:flex-row gap-3">
            <div className="premium-badge premium-badge-success">
              🤖 AI 자동화
            </div>
            <div className="premium-badge premium-badge-warning">
              🔥 48H 최신
            </div>
            <div className="premium-badge premium-badge-info">
              📊 200+ 영상
            </div>
          </div>
        </div>
      </div>

      <div className="premium-card">
        <nav className="flex flex-wrap gap-2 p-2 mb-8 rounded-xl" style={{ background: 'var(--bg-secondary)' }}>
          {tabs.map(tab => (
            <button
              key={tab.id}
              className={`premium-btn premium-btn-sm transition-all duration-300 ${
                activeTab === tab.id ? 'premium-btn-primary' : 'premium-btn-ghost'
              }`}
              style={{
                flex: '1 1 auto',
                minWidth: 'fit-content',
                transform: activeTab === tab.id ? 'translateY(-1px)' : 'none',
                boxShadow: activeTab === tab.id ? 'var(--shadow-md)' : 'none'
              }}
              onClick={() => setActiveTab(tab.id)}
            >
              {tab.label}
            </button>
          ))}
        </nav>

        <div>
          {activeTab === "workflow" && <WorkflowManager />}
          {activeTab === "posts" && <PostViewer />}
          {activeTab === "control" && <AutomationControl />}
          {activeTab === "tasks" && <TaskMonitor />}
          {activeTab === "tts-stt" && <TtsStPipelineControl />}
          {activeTab === "script-templates" && <ScriptTemplateManager />}
          {activeTab === "tts-templates" && <TtsTemplateManager />}
          {activeTab === "video-jobs" && <VideoJobManager />}
          {activeTab === "folders" && <FolderTracker />}
          {activeTab === "config" && <ConfigPanel />}
          {activeTab === "stats" && <StatsPanel />}
        </div>
      </div>

      <HelpButton content={helpContent} />
    </main>
  );
}