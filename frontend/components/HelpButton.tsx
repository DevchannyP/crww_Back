"use client";
import { useState } from "react";

interface HelpContent {
  title: string;
  description: string;
  steps: string[];
  tips?: string[];
  warnings?: string[];
}

interface HelpButtonProps {
  content: HelpContent;
}

export default function HelpButton({ content }: HelpButtonProps) {
  const [isOpen, setIsOpen] = useState(false);

  const toggleModal = () => {
    setIsOpen(!isOpen);
  };

  const closeModal = () => {
    setIsOpen(false);
  };

  return (
    <>
      <button
        className="toss-help-btn"
        onClick={toggleModal}
        title="사용법 보기"
      >
        ?
      </button>

      <div className={`toss-help-modal ${isOpen ? 'active' : ''}`} onClick={closeModal}>
        <div className="toss-help-content" onClick={(e) => e.stopPropagation()}>
          <div className="toss-help-header">
            <h3 style={{ margin: 0, fontSize: '20px', fontWeight: 700 }}>
              📖 {content.title} 사용법
            </h3>
            <button className="toss-help-close" onClick={closeModal}>
              ×
            </button>
          </div>

          <div style={{ marginBottom: 'var(--space-4)' }}>
            <p style={{ color: 'var(--muted)', margin: '0 0 var(--space-4) 0' }}>
              {content.description}
            </p>
          </div>

          <div style={{ marginBottom: 'var(--space-4)' }}>
            <h4 style={{ margin: '0 0 var(--space-3) 0', fontSize: '16px', fontWeight: 600 }}>
              🚀 사용 단계
            </h4>
            <ol style={{ margin: 0, paddingLeft: 'var(--space-5)', color: 'var(--text)' }}>
              {content.steps.map((step, index) => (
                <li key={index} style={{ marginBottom: 'var(--space-2)' }}>
                  {step}
                </li>
              ))}
            </ol>
          </div>

          {content.tips && content.tips.length > 0 && (
            <div style={{ marginBottom: 'var(--space-4)' }}>
              <h4 style={{ margin: '0 0 var(--space-3) 0', fontSize: '16px', fontWeight: 600 }}>
                💡 팁
              </h4>
              <ul style={{ margin: 0, paddingLeft: 'var(--space-5)', color: 'var(--text)' }}>
                {content.tips.map((tip, index) => (
                  <li key={index} style={{ marginBottom: 'var(--space-2)' }}>
                    {tip}
                  </li>
                ))}
              </ul>
            </div>
          )}

          {content.warnings && content.warnings.length > 0 && (
            <div style={{ 
              background: 'rgba(239,68,68,.06)', 
              border: '1px solid rgba(239,68,68,.2)', 
              borderRadius: 'var(--radius-md)', 
              padding: 'var(--space-4)',
              marginBottom: 'var(--space-4)'
            }}>
              <h4 style={{ 
                margin: '0 0 var(--space-2) 0', 
                fontSize: '14px', 
                fontWeight: 600, 
                color: 'var(--danger)' 
              }}>
                ⚠️ 주의사항
              </h4>
              <ul style={{ margin: 0, paddingLeft: 'var(--space-4)', color: 'var(--danger)' }}>
                {content.warnings.map((warning, index) => (
                  <li key={index} style={{ marginBottom: 'var(--space-1)', fontSize: '13px' }}>
                    {warning}
                  </li>
                ))}
              </ul>
            </div>
          )}

          <div style={{ textAlign: 'right' }}>
            <button className="toss-btn toss-btn-primary" onClick={closeModal}>
              확인
            </button>
          </div>
        </div>
      </div>
    </>
  );
}