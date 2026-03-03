'use client';

import { useState, useEffect } from 'react';

interface VideoJob {
  id: number;
  videoId: string;
  title: string;
  scriptText: string;
  scriptTemplateName?: string;
  ttsTemplateName?: string;
  videoTemplateName?: string;
  ttsWavPath?: string;
  subtitlesPath?: string;
  ttsStatus?: string;
  resolveScriptPath?: string;
  resolveProjectName?: string;
  resolveStatus?: string;
  status: 'PENDING' | 'PROCESSING' | 'TTS_COMPLETED' | 'VIDEO_COMPLETED' | 'FAILED';
  createdAt: string;
  updatedAt: string;
}

export default function VideoJobManager() {
  const [jobs, setJobs] = useState<VideoJob[]>([]);
  const [selectedJob, setSelectedJob] = useState<VideoJob | null>(null);
  const [isCreating, setIsCreating] = useState(false);
  const [scriptText, setScriptText] = useState('');
  
  const [formData, setFormData] = useState({
    videoId: '',
    title: '',
    scriptText: '',
    ttsTemplateName: 'ko_female_warm',
    videoTemplateName: 'YouTube_1080p',
    sourceVideoPath: ''
  });

  useEffect(() => {
    fetchJobs();
    const interval = setInterval(fetchJobs, 5000); // 5초마다 상태 업데이트
    return () => clearInterval(interval);
  }, []);

  const fetchJobs = async () => {
    try {
      const response = await fetch('http://localhost:8080/api/video-jobs');
      const data = await response.json();
      setJobs(data);
    } catch (error) {
      console.error('Failed to fetch jobs:', error);
    }
  };

  const createJob = async () => {
    try {
      const response = await fetch('http://localhost:8080/api/video-jobs', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(formData)
      });

      if (response.ok) {
        await fetchJobs();
        setIsCreating(false);
        setFormData({
          videoId: '',
          title: '',
          scriptText: '',
          ttsTemplateName: 'ko_female_warm',
          videoTemplateName: 'YouTube_1080p',
          sourceVideoPath: ''
        });
        alert('비디오 작업이 생성되었습니다.');
      } else {
        const error = await response.json();
        alert('생성 실패: ' + (error.error || 'Unknown error'));
      }
    } catch (error) {
      alert('생성 중 오류: ' + error);
    }
  };

  const processTts = async (videoId: string) => {
    try {
      const response = await fetch(`http://localhost:8080/api/video-jobs/${videoId}/process-tts`, {
        method: 'POST'
      });

      if (response.ok) {
        await fetchJobs();
        alert('TTS 처리가 시작되었습니다.');
      } else {
        const error = await response.json();
        alert('TTS 처리 실패: ' + (error.error || 'Unknown error'));
      }
    } catch (error) {
      alert('TTS 처리 중 오류: ' + error);
    }
  };

  const processVideo = async (videoId: string) => {
    try {
      const response = await fetch(`http://localhost:8080/api/video-jobs/${videoId}/process-video`, {
        method: 'POST'
      });

      if (response.ok) {
        await fetchJobs();
        alert('비디오 처리가 시작되었습니다.');
      } else {
        const error = await response.json();
        alert('비디오 처리 실패: ' + (error.error || 'Unknown error'));
      }
    } catch (error) {
      alert('비디오 처리 중 오류: ' + error);
    }
  };

  const processComplete = async (videoId: string) => {
    try {
      const response = await fetch(`http://localhost:8080/api/video-jobs/${videoId}/process-complete`, {
        method: 'POST'
      });

      if (response.ok) {
        const result = await response.json();
        await fetchJobs();
        alert(`전체 파이프라인 완료!\n상태: ${result.status}\nTTS: ${result.ttsPath}\n자막: ${result.subtitlesPath}\nResolve: ${result.resolveScript}`);
      } else {
        const error = await response.json();
        alert('전체 처리 실패: ' + (error.error || 'Unknown error'));
      }
    } catch (error) {
      alert('전체 처리 중 오류: ' + error);
    }
  };

  const deleteJob = async (videoId: string) => {
    if (!confirm('정말 삭제하시겠습니까?')) return;

    try {
      const response = await fetch(`http://localhost:8080/api/video-jobs/${videoId}`, {
        method: 'DELETE'
      });

      if (response.ok) {
        await fetchJobs();
        setSelectedJob(null);
        alert('작업이 삭제되었습니다.');
      }
    } catch (error) {
      alert('삭제 중 오류: ' + error);
    }
  };

  const createQuickJob = async () => {
    if (!scriptText.trim()) {
      alert('스크립트 텍스트를 입력해주세요.');
      return;
    }

    const videoId = 'quick_' + Date.now();
    const jobData = {
      videoId,
      title: scriptText.substring(0, 50) + '...',
      scriptText,
      ttsTemplateName: 'ko_female_warm',
      videoTemplateName: 'YouTube_1080p',
      sourceVideoPath: ''
    };

    try {
      // 1. 작업 생성
      const createResponse = await fetch('http://localhost:8080/api/video-jobs', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(jobData)
      });

      if (!createResponse.ok) {
        throw new Error('작업 생성 실패');
      }

      // 2. 전체 파이프라인 실행
      const processResponse = await fetch(`http://localhost:8080/api/video-jobs/${videoId}/process-complete`, {
        method: 'POST'
      });

      if (processResponse.ok) {
        const result = await processResponse.json();
        await fetchJobs();
        setScriptText('');
        alert(`빠른 처리 완료!\n상태: ${result.status}\n${result.ttsPath ? 'TTS: ' + result.ttsPath : ''}`);
      } else {
        alert('처리 실패');
      }
    } catch (error) {
      alert('빠른 처리 중 오류: ' + error);
    }
  };

  const getStatusColor = (status: string) => {
    switch (status) {
      case 'PENDING': return 'bg-yellow-100 text-yellow-800';
      case 'PROCESSING': return 'bg-blue-100 text-blue-800';
      case 'TTS_COMPLETED': return 'bg-green-100 text-green-800';
      case 'VIDEO_COMPLETED': return 'bg-purple-100 text-purple-800';
      case 'FAILED': return 'bg-red-100 text-red-800';
      default: return 'bg-gray-100 text-gray-800';
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex justify-between items-center">
        <h2 className="text-xl font-semibold">비디오 작업 관리</h2>
        <button
          onClick={() => setIsCreating(true)}
          className="px-4 py-2 bg-blue-600 text-white rounded hover:bg-blue-700"
        >
          새 작업
        </button>
      </div>

      {/* Quick Assembly */}
      <div className="bg-blue-50 border border-blue-200 rounded-lg p-4">
        <h3 className="font-medium text-blue-900 mb-2">빠른 조립</h3>
        <p className="text-blue-700 text-sm mb-3">ChatGPT에서 생성한 스크립트를 붙여넣어 즉시 TTS+비디오 조립을 실행합니다.</p>
        <div className="space-y-3">
          <textarea
            value={scriptText}
            onChange={(e) => setScriptText(e.target.value)}
            className="w-full h-32 border rounded px-3 py-2"
            placeholder="ChatGPT가 생성한 스크립트를 여기에 붙여넣으세요..."
          />
          <button
            onClick={createQuickJob}
            disabled={!scriptText.trim()}
            className="px-4 py-2 bg-red-600 text-white rounded hover:bg-red-700 disabled:opacity-50"
          >
            🚀 TTS+비디오 즉시 실행
          </button>
        </div>
      </div>

      {isCreating && (
        <div className="bg-white border rounded-lg p-6 space-y-4">
          <h3 className="text-lg font-medium">새 비디오 작업 생성</h3>
          
          <div className="grid md:grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">비디오 ID</label>
              <input
                type="text"
                value={formData.videoId}
                onChange={(e) => setFormData({...formData, videoId: e.target.value})}
                className="w-full border rounded px-3 py-2"
                placeholder="unique_video_id"
              />
            </div>
            
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">제목</label>
              <input
                type="text"
                value={formData.title}
                onChange={(e) => setFormData({...formData, title: e.target.value})}
                className="w-full border rounded px-3 py-2"
                placeholder="비디오 제목"
              />
            </div>
            
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">TTS 템플릿</label>
              <input
                type="text"
                value={formData.ttsTemplateName}
                onChange={(e) => setFormData({...formData, ttsTemplateName: e.target.value})}
                className="w-full border rounded px-3 py-2"
                placeholder="ko_female_warm"
              />
            </div>
            
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">비디오 템플릿</label>
              <input
                type="text"
                value={formData.videoTemplateName}
                onChange={(e) => setFormData({...formData, videoTemplateName: e.target.value})}
                className="w-full border rounded px-3 py-2"
                placeholder="YouTube_1080p"
              />
            </div>
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">스크립트</label>
            <textarea
              value={formData.scriptText}
              onChange={(e) => setFormData({...formData, scriptText: e.target.value})}
              className="w-full border rounded px-3 py-2 h-32"
              placeholder="ChatGPT 생성 스크립트"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">원본 비디오 경로 (선택사항)</label>
            <input
              type="text"
              value={formData.sourceVideoPath}
              onChange={(e) => setFormData({...formData, sourceVideoPath: e.target.value})}
              className="w-full border rounded px-3 py-2"
              placeholder="/path/to/source/video.mp4"
            />
          </div>

          <div className="flex space-x-2">
            <button
              onClick={createJob}
              className="px-4 py-2 bg-blue-600 text-white rounded hover:bg-blue-700"
            >
              생성
            </button>
            <button
              onClick={() => setIsCreating(false)}
              className="px-4 py-2 bg-gray-600 text-white rounded hover:bg-gray-700"
            >
              취소
            </button>
          </div>
        </div>
      )}

      {/* Jobs List */}
      <div className="space-y-4">
        {jobs.map((job) => (
          <div key={job.id} className="bg-white border rounded-lg p-4">
            <div className="flex justify-between items-start mb-3">
              <div>
                <h3 className="font-medium text-lg">{job.title}</h3>
                <p className="text-gray-600 text-sm">ID: {job.videoId}</p>
                <span className={`inline-block px-2 py-1 rounded text-xs font-medium ${getStatusColor(job.status)}`}>
                  {job.status}
                </span>
              </div>
              <div className="flex space-x-2">
                {job.status === 'PENDING' && (
                  <>
                    <button
                      onClick={() => processTts(job.videoId)}
                      className="px-3 py-1 bg-green-100 text-green-700 rounded text-sm hover:bg-green-200"
                    >
                      TTS 처리
                    </button>
                    <button
                      onClick={() => processComplete(job.videoId)}
                      className="px-3 py-1 bg-red-100 text-red-700 rounded text-sm hover:bg-red-200"
                    >
                      전체 실행
                    </button>
                  </>
                )}
                {job.status === 'TTS_COMPLETED' && (
                  <button
                    onClick={() => processVideo(job.videoId)}
                    className="px-3 py-1 bg-purple-100 text-purple-700 rounded text-sm hover:bg-purple-200"
                  >
                    비디오 처리
                  </button>
                )}
                <button
                  onClick={() => deleteJob(job.videoId)}
                  className="px-3 py-1 bg-red-100 text-red-700 rounded text-sm hover:bg-red-200"
                >
                  삭제
                </button>
              </div>
            </div>

            {/* Job Details */}
            <div className="grid md:grid-cols-2 gap-4 text-xs text-gray-600">
              <div>
                <p><span className="font-medium">TTS 템플릿:</span> {job.ttsTemplateName || 'N/A'}</p>
                <p><span className="font-medium">TTS 상태:</span> {job.ttsStatus || 'N/A'}</p>
                {job.ttsWavPath && <p><span className="font-medium">음성 파일:</span> {job.ttsWavPath}</p>}
                {job.subtitlesPath && <p><span className="font-medium">자막 파일:</span> {job.subtitlesPath}</p>}
              </div>
              <div>
                <p><span className="font-medium">비디오 템플릿:</span> {job.videoTemplateName || 'N/A'}</p>
                <p><span className="font-medium">Resolve 상태:</span> {job.resolveStatus || 'N/A'}</p>
                {job.resolveProjectName && <p><span className="font-medium">Resolve 프로젝트:</span> {job.resolveProjectName}</p>}
                {job.resolveScriptPath && <p><span className="font-medium">Resolve 스크립트:</span> {job.resolveScriptPath}</p>}
              </div>
            </div>

            {job.scriptText && (
              <details className="mt-3">
                <summary className="cursor-pointer text-sm font-medium text-gray-700">스크립트 보기</summary>
                <div className="mt-2 p-3 bg-gray-50 rounded text-sm">
                  {job.scriptText}
                </div>
              </details>
            )}
          </div>
        ))}
      </div>
    </div>
  );
}