"use client";
import React from "react";

export interface TemplateFormData {
  name: string;
  description: string;
  guidance: string;
  style: string;
  length: string;
  targetAudience: string;
}

export function TemplateModal({
  mode,
  form,
  onChange,
  onClose,
  onSave,
}: {
  mode: "create" | "edit";
  form: TemplateFormData;
  onChange: (form: TemplateFormData) => void;
  onClose: () => void;
  onSave: () => void;
}) {
  return (
    <div style={{ position: "fixed", inset: 0, background: "rgba(0,0,0,.5)", display: "flex", alignItems: "center", justifyContent: "center", zIndex: 1000 }}>
      <div style={{ background: "var(--surface)", borderRadius: "var(--radius-lg)", padding: "var(--space-5)", width: "90%", maxWidth: 600, maxHeight: "80vh", overflow: "auto", border: "1px solid var(--border)" }}>
        <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", marginBottom: 16, borderBottom: "1px solid var(--border)", paddingBottom: 12 }}>
          <h3 style={{ fontSize: 20, fontWeight: 700, margin: 0, color: "var(--text)" }}>{mode === "create" ? "Create Template" : "Edit Template"}</h3>
          <button className="toss-btn toss-btn-ghost" onClick={onClose} style={{ fontSize: 18, padding: 8 }}>✕</button>
        </div>

        <div style={{ display: "grid", gap: 12 }}>
          <div>
            <label style={{ display: "block", fontSize: 14, fontWeight: 600, marginBottom: 8, color: "var(--text-secondary)" }}>Name *</label>
            <input className="toss-input" type="text" value={form.name} onChange={(e) => onChange({ ...form, name: e.target.value })} placeholder="e.g., Friendly, Narrative, Formal" />
          </div>
          <div>
            <label style={{ display: "block", fontSize: 14, fontWeight: 600, marginBottom: 8, color: "var(--text-secondary)" }}>Description</label>
            <input className="toss-input" type="text" value={form.description} onChange={(e) => onChange({ ...form, description: e.target.value })} placeholder="Short description" />
          </div>
          <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(150px, 1fr))", gap: 12 }}>
            <div>
              <label style={{ display: "block", fontSize: 14, fontWeight: 600, marginBottom: 8, color: "var(--text-secondary)" }}>Style</label>
              <select className="toss-select" value={form.style} onChange={(e) => onChange({ ...form, style: e.target.value })}>
                <option value="">Default</option>
                <option value="Narrative">Narrative</option>
                <option value="Informative">Informative</option>
                <option value="Conversational">Conversational</option>
                <option value="Humorous">Humorous</option>
              </select>
            </div>
            <div>
              <label style={{ display: "block", fontSize: 14, fontWeight: 600, marginBottom: 8, color: "var(--text-secondary)" }}>Length</label>
              <select className="toss-select" value={form.length} onChange={(e) => onChange({ ...form, length: e.target.value })}>
                <option value="Short">Short (≤ 300w)</option>
                <option value="Medium">Medium (1-3m)</option>
                <option value="Long">Long (3-5m)</option>
                <option value="Extended">Extended (5m+)</option>
              </select>
            </div>
            <div>
              <label style={{ display: "block", fontSize: 14, fontWeight: 600, marginBottom: 8, color: "var(--text-secondary)" }}>Audience</label>
              <select className="toss-select" value={form.targetAudience} onChange={(e) => onChange({ ...form, targetAudience: e.target.value })}>
                <option value="General">General</option>
                <option value="Beginner">Beginner</option>
                <option value="Advanced">Advanced</option>
                <option value="Expert">Expert</option>
              </select>
            </div>
          </div>
          <div>
            <label style={{ display: "block", fontSize: 14, fontWeight: 600, marginBottom: 8, color: "var(--text-secondary)" }}>Guidance *</label>
            <textarea className="toss-input" value={form.guidance} onChange={(e) => onChange({ ...form, guidance: e.target.value })} placeholder="System or prompt guidance." rows={6} />
          </div>
          <div style={{ display: "flex", gap: 12, marginTop: 12 }}>
            <button className="toss-btn toss-btn-outline" onClick={onClose} style={{ flex: 1 }}>Cancel</button>
            <button className="toss-btn toss-btn-primary" onClick={onSave} disabled={!form.name.trim() || !form.guidance.trim()} style={{ flex: 1 }}>{mode === "create" ? "Create" : "Update"}</button>
          </div>
        </div>
      </div>
    </div>
  );
}

