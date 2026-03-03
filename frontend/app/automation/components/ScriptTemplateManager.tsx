'use client';

import { useState, useEffect } from 'react';
import JsonEditor from '@/components/JsonEditor';

interface ScriptTemplate {
  id?: number;
  name: string;
  guidance: string;
  samplePayloadJson: string;
  description: string;
  style: string;
  length: string;
  targetAudience: string;
}

const defaultSample = {
  meta: { videoId: "abc123", style: "comic", length: "short" },
  sources: { 
    title: "이 영상 제목", 
    summary: "요약 5~7줄", 
    topComments: [{ text: "댓글1", sentiment: "positive", score: 0.91 }] 
  },
  constraints: { forbidden: ["금칙어1"], targetAudience: "20-34 코미디 팬" }
};

export default function ScriptTemplateManager() {
  const [templates, setTemplates] = useState<ScriptTemplate[]>([]);
  const [selectedTemplate, setSelectedTemplate] = useState<ScriptTemplate | null>(null);
  const [isEditing, setIsEditing] = useState(false);
  const [payload, setPayload] = useState<any>(defaultSample);

  const [formData, setFormData] = useState<Partial<ScriptTemplate>>({
    name: '',
    guidance: '',
    samplePayloadJson: JSON.stringify(defaultSample, null, 2),
    description: '',
    style: 'comic',
    length: 'short',
    targetAudience: ''
  });

  useEffect(() => {
    fetchTemplates();
  }, []);

  const fetchTemplates = async () => {
    try {
      const response = await fetch('http://localhost:8080/api/automation-templates/script');
      const data = await response.json();
      setTemplates(data);
    } catch (error) {
      console.error('Failed to fetch templates:', error);
    }
  };

  const handleSave = async () => {
    try {
      const url = selectedTemplate 
        ? `http://localhost:8080/api/automation-templates/script/${selectedTemplate.id}`
        : 'http://localhost:8080/api/automation-templates/script';
      
      const method = selectedTemplate ? 'PUT' : 'POST';
      
      const response = await fetch(url, {
        method,
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          ...formData,
          samplePayloadJson: JSON.stringify(payload, null, 2)
        })
      });

      if (response.ok) {
        await fetchTemplates();
        setIsEditing(false);
        setSelectedTemplate(null);
        alert('템플릿이 저장되었습니다.');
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
      const response = await fetch(`http://localhost:8080/api/automation-templates/script/${id}`, {
        method: 'DELETE'
      });

      if (response.ok) {
        await fetchTemplates();
        setSelectedTemplate(null);
        alert('템플릿이 삭제되었습니다.');
      }
    } catch (error) {
      alert('삭제 중 오류: ' + error);
    }
  };

  const copyPayload = async () => {
    try {
      await navigator.clipboard.writeText(JSON.stringify(payload, null, 2));
      alert('JSON이 클립보드에 복사되었습니다. ChatGPT 웹 UI에 붙여넣으세요.');
    } catch (error) {
      alert('복사 실패: ' + error);
    }
  };

  const startEdit = (template?: ScriptTemplate) => {
    if (template) {
      setSelectedTemplate(template);
      setFormData(template);
      try {
        setPayload(JSON.parse(template.samplePayloadJson));
      } catch {
        setPayload(defaultSample);
      }
    } else {
      setSelectedTemplate(null);
      setFormData({
        name: '',
        guidance: '',
        samplePayloadJson: JSON.stringify(defaultSample, null, 2),
        description: '',
        style: 'comic',
        length: 'short',
        targetAudience: ''
      });
      setPayload(defaultSample);
    }
    setIsEditing(true);
  };

  return (
    <div className="space-y-6">
      <div className="flex justify-between items-center">
        <h2 className="text-xl font-semibold">스토리 대본 템플릿</h2>
        <button
          onClick={() => startEdit()}
          className="px-4 py-2 bg-blue-600 text-white rounded hover:bg-blue-700"
        >
          새 템플릿
        </button>
      </div>

      {isEditing ? (
        <div className="bg-white border rounded-lg p-6 space-y-4">
          <h3 className="text-lg font-medium">
            {selectedTemplate ? '템플릿 편집' : '새 템플릿 생성'}
          </h3>
          
          <div className="grid md:grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">이름</label>
              <input
                type="text"
                value={formData.name || ''}
                onChange={(e) => setFormData({...formData, name: e.target.value})}
                className="w-full border rounded px-3 py-2"
                placeholder="comic-short"
              />
            </div>
            
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">스타일</label>
              <select
                value={formData.style || 'comic'}
                onChange={(e) => setFormData({...formData, style: e.target.value})}
                className="w-full border rounded px-3 py-2"
              >
                <option value="comic">코믹</option>
                <option value="drama">드라마틱</option>
                <option value="news">뉴스</option>
                <option value="documentary">다큐멘터리</option>
              </select>
            </div>
            
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">길이</label>
              <select
                value={formData.length || 'short'}
                onChange={(e) => setFormData({...formData, length: e.target.value})}
                className="w-full border rounded px-3 py-2"
              >
                <option value="short">숏폼</option>
                <option value="long">롱폼</option>
              </select>
            </div>
            
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">타겟 시청자</label>
              <input
                type="text"
                value={formData.targetAudience || ''}
                onChange={(e) => setFormData({...formData, targetAudience: e.target.value})}
                className="w-full border rounded px-3 py-2"
                placeholder="20-34 코미디 팬"
              />
            </div>
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">설명</label>
            <textarea
              value={formData.description || ''}
              onChange={(e) => setFormData({...formData, description: e.target.value})}
              className="w-full border rounded px-3 py-2 h-20"
              placeholder="템플릿 설명"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">ChatGPT 지침</label>
            <textarea
              value={formData.guidance || ''}
              onChange={(e) => setFormData({...formData, guidance: e.target.value})}
              className="w-full border rounded px-3 py-2 h-40"
              placeholder="ChatGPT 프로젝트에 상주시킬 지침 텍스트"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">샘플 페이로드</label>
            <JsonEditor initial={payload} onChange={setPayload} />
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
            <button
              onClick={copyPayload}
              className="px-4 py-2 bg-blue-600 text-white rounded hover:bg-blue-700"
            >
              JSON 복사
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
                    <span>스타일: {template.style}</span>
                    <span>길이: {template.length}</span>
                    <span>타겟: {template.targetAudience}</span>
                  </div>
                </div>
                <div className="flex space-x-2">
                  <button
                    onClick={() => startEdit(template)}
                    className="px-3 py-1 bg-blue-100 text-blue-700 rounded text-sm hover:bg-blue-200"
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