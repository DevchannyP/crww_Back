'use client';

import { useState, useEffect } from 'react';
import YamlEditor from '@/components/YamlEditor';

interface TtsTemplate {
  id?: number;
  name: string;
  yamlConfig: string;
  description: string;
  voicePreset: string;
  language: string;
  gender: string;
  sampleRate: number;
  speed: number;
  pitch: number;
  normalizeLufs: number;
}

const defaultYaml = `voice_preset: "ko_female_warm"
sample_rate: 48000
normalize_lufs: -23
speed: 1.02
pitch: 0
split_by: "sentence"
crossfade_ms: 60
language: "ko"
gender: "female"
speaker: "KO"`;

export default function TtsTemplateManager() {
  const [templates, setTemplates] = useState<TtsTemplate[]>([]);
  const [selectedTemplate, setSelectedTemplate] = useState<TtsTemplate | null>(null);
  const [isEditing, setIsEditing] = useState(false);
  const [yaml, setYaml] = useState(defaultYaml);
  const [previewText, setPreviewText] = useState('안녕하세요, 자동 합성 테스트입니다.');
  const [isPreviewLoading, setIsPreviewLoading] = useState(false);

  const [formData, setFormData] = useState<Partial<TtsTemplate>>({
    name: '',
    yamlConfig: defaultYaml,
    description: '',
    voicePreset: 'ko_female_warm',
    language: 'ko',
    gender: 'female',
    sampleRate: 48000,
    speed: 1.02,
    pitch: 0,
    normalizeLufs: -23
  });

  useEffect(() => {
    fetchTemplates();
  }, []);

  const fetchTemplates = async () => {
    try {
      const response = await fetch('http://localhost:8080/api/automation-templates/tts');
      const data = await response.json();
      setTemplates(data);
    } catch (error) {
      console.error('Failed to fetch TTS templates:', error);
    }
  };

  const handleSave = async () => {
    try {
      const url = selectedTemplate 
        ? `http://localhost:8080/api/automation-templates/tts/${selectedTemplate.id}`
        : 'http://localhost:8080/api/automation-templates/tts';
      
      const method = selectedTemplate ? 'PUT' : 'POST';
      
      const response = await fetch(url, {
        method,
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          ...formData,
          yamlConfig: yaml
        })
      });

      if (response.ok) {
        await fetchTemplates();
        setIsEditing(false);
        setSelectedTemplate(null);
        alert('TTS 템플릿이 저장되었습니다.');
      } else {
        const error = await response.json();
        alert('저장 실패: ' + (error.error || 'Unknown error'));
      }
    } catch (error) {
      alert('저장 중 오류: ' + error);
    }
  };

  const handleDelete = async (id: number) => {
    if (!confirm('정말 삭제하시겠습니까?')) return;

    try {
      const response = await fetch(`http://localhost:8080/api/automation-templates/tts/${id}`, {
        method: 'DELETE'
      });

      if (response.ok) {
        await fetchTemplates();
        setSelectedTemplate(null);
        alert('TTS 템플릿이 삭제되었습니다.');
      }
    } catch (error) {
      alert('삭제 중 오류: ' + error);
    }
  };

  const handlePreview = async () => {
    if (!formData.name) {
      alert('템플릿 이름을 입력해주세요.');
      return;
    }

    setIsPreviewLoading(true);
    try {
      const response = await fetch('http://localhost:8080/api/video-jobs', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          videoId: 'preview_' + Date.now(),
          title: 'TTS 미리보기',
          scriptText: previewText,
          ttsTemplateName: formData.name,
          videoTemplateName: null
        })
      });

      if (response.ok) {
        const job = await response.json();
        
        // TTS 처리 요청
        const ttsResponse = await fetch(`http://localhost:8080/api/video-jobs/${job.videoId}/process-tts`, {
          method: 'POST'
        });

        if (ttsResponse.ok) {
          const result = await ttsResponse.json();
          alert(`TTS 미리보기 완료!\n경로: ${result.ttsWavPath}`);
        } else {
          alert('TTS 처리 실패');
        }
      }
    } catch (error) {
      alert('미리보기 실패: ' + error);
    } finally {
      setIsPreviewLoading(false);
    }
  };

  const startEdit = (template?: TtsTemplate) => {
    if (template) {
      setSelectedTemplate(template);
      setFormData(template);
      setYaml(template.yamlConfig);
    } else {
      setSelectedTemplate(null);
      setFormData({
        name: '',
        yamlConfig: defaultYaml,
        description: '',
        voicePreset: 'ko_female_warm',
        language: 'ko',
        gender: 'female',
        sampleRate: 48000,
        speed: 1.02,
        pitch: 0,
        normalizeLufs: -23
      });
      setYaml(defaultYaml);
    }
    setIsEditing(true);
  };

  return (
    <div className="space-y-6">
      <div className="flex justify-between items-center">
        <h2 className="text-xl font-semibold">TTS 음성 템플릿</h2>
        <button
          onClick={() => startEdit()}
          className="px-4 py-2 bg-green-600 text-white rounded hover:bg-green-700"
        >
          새 템플릿
        </button>
      </div>

      {isEditing ? (
        <div className="bg-white border rounded-lg p-6 space-y-4">
          <h3 className="text-lg font-medium">
            {selectedTemplate ? 'TTS 템플릿 편집' : '새 TTS 템플릿 생성'}
          </h3>
          
          <div className="grid md:grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">이름</label>
              <input
                type="text"
                value={formData.name || ''}
                onChange={(e) => setFormData({...formData, name: e.target.value})}
                className="w-full border rounded px-3 py-2"
                placeholder="ko_female_warm"
              />
            </div>
            
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">보이스 프리셋</label>
              <input
                type="text"
                value={formData.voicePreset || ''}
                onChange={(e) => setFormData({...formData, voicePreset: e.target.value})}
                className="w-full border rounded px-3 py-2"
                placeholder="ko_female_warm"
              />
            </div>
            
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">언어</label>
              <select
                value={formData.language || 'ko'}
                onChange={(e) => setFormData({...formData, language: e.target.value})}
                className="w-full border rounded px-3 py-2"
              >
                <option value="ko">한국어</option>
                <option value="en">영어</option>
                <option value="ja">일본어</option>
                <option value="zh">중국어</option>
              </select>
            </div>
            
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">성별</label>
              <select
                value={formData.gender || 'female'}
                onChange={(e) => setFormData({...formData, gender: e.target.value})}
                className="w-full border rounded px-3 py-2"
              >
                <option value="female">여성</option>
                <option value="male">남성</option>
                <option value="neutral">중성</option>
              </select>
            </div>
            
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">샘플 레이트</label>
              <select
                value={formData.sampleRate || 48000}
                onChange={(e) => setFormData({...formData, sampleRate: Number(e.target.value)})}
                className="w-full border rounded px-3 py-2"
              >
                <option value={22050}>22050 Hz</option>
                <option value={44100}>44100 Hz</option>
                <option value={48000}>48000 Hz</option>
              </select>
            </div>
            
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">속도</label>
              <input
                type="number"
                step="0.01"
                value={formData.speed || 1.0}
                onChange={(e) => setFormData({...formData, speed: Number(e.target.value)})}
                className="w-full border rounded px-3 py-2"
              />
            </div>
            
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">피치</label>
              <input
                type="number"
                step="0.1"
                value={formData.pitch || 0}
                onChange={(e) => setFormData({...formData, pitch: Number(e.target.value)})}
                className="w-full border rounded px-3 py-2"
              />
            </div>
            
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">라우드니스 (LUFS)</label>
              <input
                type="number"
                value={formData.normalizeLufs || -23}
                onChange={(e) => setFormData({...formData, normalizeLufs: Number(e.target.value)})}
                className="w-full border rounded px-3 py-2"
              />
            </div>
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">설명</label>
            <textarea
              value={formData.description || ''}
              onChange={(e) => setFormData({...formData, description: e.target.value})}
              className="w-full border rounded px-3 py-2 h-20"
              placeholder="TTS 템플릿 설명"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">YAML 설정</label>
            <YamlEditor initial={yaml} onChange={setYaml} />
          </div>

          {/* Preview Section */}
          <div className="border-t pt-4">
            <label className="block text-sm font-medium text-gray-700 mb-1">미리보기 텍스트</label>
            <div className="flex space-x-2">
              <input
                type="text"
                value={previewText}
                onChange={(e) => setPreviewText(e.target.value)}
                className="flex-1 border rounded px-3 py-2"
                placeholder="미리보기할 텍스트"
              />
              <button
                onClick={handlePreview}
                disabled={isPreviewLoading}
                className="px-4 py-2 bg-purple-600 text-white rounded hover:bg-purple-700 disabled:opacity-50"
              >
                {isPreviewLoading ? '처리중...' : '미리보기'}
              </button>
            </div>
          </div>

          <div className="flex space-x-2">
            <button
              onClick={handleSave}
              className="px-4 py-2 bg-green-600 text-white rounded hover:bg-green-700"
            >
              저장
            </button>
            <button
              onClick={() => setIsEditing(false)}
              className="px-4 py-2 bg-gray-600 text-white rounded hover:bg-gray-700"
            >
              취소
            </button>
          </div>
        </div>
      ) : (
        <div className="grid gap-4">
          {templates.map((template) => (
            <div key={template.id} className="bg-white border rounded-lg p-4">
              <div className="flex justify-between items-start">
                <div>
                  <h3 className="font-medium text-lg">{template.name}</h3>
                  <p className="text-gray-600 text-sm">{template.description}</p>
                  <div className="flex space-x-4 text-xs text-gray-500 mt-2">
                    <span>언어: {template.language}</span>
                    <span>성별: {template.gender}</span>
                    <span>샘플레이트: {template.sampleRate}Hz</span>
                    <span>속도: {template.speed}x</span>
                  </div>
                </div>
                <div className="flex space-x-2">
                  <button
                    onClick={() => startEdit(template)}
                    className="px-3 py-1 bg-green-100 text-green-700 rounded text-sm hover:bg-green-200"
                  >
                    편집
                  </button>
                  <button
                    onClick={() => handleDelete(template.id!)}
                    className="px-3 py-1 bg-red-100 text-red-700 rounded text-sm hover:bg-red-200"
                  >
                    삭제
                  </button>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}