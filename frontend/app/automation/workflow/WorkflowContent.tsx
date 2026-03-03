"use client";
import React, { useEffect, useMemo, useState } from "react";
import { useSearchParams, useRouter } from "next/navigation";
import { api } from "@/lib/api/client";
import { extractTopComments, TopCommentsList, type RedditPost } from "./components/TopComments";
import { TemplateModal, type TemplateFormData } from "./components/TemplateModal";

interface WorkflowSession {
  id: number;
  postId: number;
  status: string;
  originalContent: string;
  scriptPrompt: string;
  generatedScript: string;
  scriptTemplateId: string;
  ttsTemplateId: string;
  videoTemplateId: string;
  processingLog: string;
  errorMessage: string;
  createdAt: string;
  updatedAt: string;
}

export default function WorkflowContent() {
  const searchParams = useSearchParams();
  const router = useRouter();
  const postIdParam = searchParams.get("postId");

  const [session, setSession] = useState<WorkflowSession | null>(null);
  const [post, setPost] = useState<RedditPost | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string>("");

  const [bookmarkedPosts, setBookmarkedPosts] = useState<any[]>([]);
  const [selectedPostId, setSelectedPostId] = useState<number | null>(null);

  const [scriptTemplates, setScriptTemplates] = useState<any[]>([]);
  const [ttsTemplates, setTtsTemplates] = useState<any[]>([]);
  const [videoTemplates, setVideoTemplates] = useState<any[]>([]);

  const [selectedScriptTemplate, setSelectedScriptTemplate] = useState<string>("");
  const [scriptPrompt, setScriptPrompt] = useState<string>("");
  const [editableScript, setEditableScript] = useState<string>("");
  const [savedScript, setSavedScript] = useState<string>("");
  const [selectedTtsTemplate, setSelectedTtsTemplate] = useState<string>("");
  const [selectedVideoTemplate, setSelectedVideoTemplate] = useState<string>("");

  const [processing, setProcessing] = useState(false);
  const [progress, setProgress] = useState<number>(0);
  const [progressMessage, setProgressMessage] = useState<string>("");

  const [showTemplateModal, setShowTemplateModal] = useState(false);
  const [templateModalMode, setTemplateModalMode] = useState<"create" | "edit">("create");
  const [editingTemplate, setEditingTemplate] = useState<any>(null);
  const [templateForm, setTemplateForm] = useState<TemplateFormData>({
    name: "",
    description: "",
    guidance: "",
    style: "",
    length: "",
    targetAudience: "",
  });

  useEffect(() => {
    loadBookmarkedPosts();
    loadTemplates();
    if (postIdParam && !isNaN(Number(postIdParam))) {
      const id = Number(postIdParam);
      setSelectedPostId(id);
      initializeWorkflowForPost(id);
    }
  }, [postIdParam]);

  useEffect(() => {
    if (selectedPostId && (!postIdParam || Number(postIdParam) !== selectedPostId)) {
      initializeWorkflowForPost(selectedPostId);
    }
  }, [selectedPostId]);

  async function loadBookmarkedPosts() {
    try {
      const result = (await api("/api/bookmarks?userId=default", { method: "GET" })) as any;
      const responseData = result?.data || result;
      if (responseData?.success) {
        setBookmarkedPosts(responseData.bookmarks || []);
        if (!postIdParam && responseData.bookmarks?.length) {
          setSelectedPostId(responseData.bookmarks[0].post.id);
        }
      }
    } catch (e) {
      console.error("Failed to load bookmarks", e);
    }
  }

  async function initializeWorkflowForPost(postIdVal: number) {
    try {
      setLoading(true);
      setError("");
      const result = (await api("/automation/workflow/sessions", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ userId: "default", postId: postIdVal }),
      })) as any;
      const responseData = result?.data || result;
      if (responseData?.success) {
        setSession(responseData.session);
        setPost(responseData.post);
        const mergedContent = createTextContentForIntegration(responseData.post);
        if (responseData.session.scriptPrompt) setScriptPrompt(responseData.session.scriptPrompt);
        if (responseData.session.generatedScript) {
          setSavedScript(responseData.session.generatedScript);
          setEditableScript(responseData.session.generatedScript);
        } else {
          setEditableScript(mergedContent);
        }
        if (responseData.session.scriptTemplateId) setSelectedScriptTemplate(responseData.session.scriptTemplateId);
        if (responseData.session.ttsTemplateId) setSelectedTtsTemplate(responseData.session.ttsTemplateId);
        if (responseData.session.videoTemplateId) setSelectedVideoTemplate(responseData.session.videoTemplateId);
      } else {
        setError(responseData?.message || "Session init failed");
      }
    } catch (err: any) {
      setError("Initialization error: " + err?.message);
      console.error("Workflow init failed", err);
    } finally {
      setLoading(false);
    }
  }

  async function fetchProgressStatus() {
    try {
      if (!session) return;
      const res = (await api(`/api/automation/progress/${session.id}/status`, { method: "GET" })) as any;
      const data = res?.data || res;
      if (typeof data?.progress === "number") setProgress(data.progress);
      if (typeof data?.progressMessage === "string") setProgressMessage(data.progressMessage);
    } catch {
      // ignore
    }
  }

  function createTextContentForIntegration(postData: RedditPost): string {
    const { comments, status, message } = extractTopComments(postData);
    let content = `${postData.title}\n\n`;
    if (status === "success" && comments.length) {
      content += `Top ${comments.length} comments (of ${postData.numComments || 0}):\n\n`;
      comments.forEach((c, idx) => {
        content += `[${idx + 1}] ${c.author} (score: ${c.score})\n`;
        content += `${c.body}\n\n`;
      });
    } else {
      content += `${message}\n`;
    }
    return content;
  }

  async function loadTemplates() {
    try {
      const [scriptResult, ttsResult, videoResult] = await Promise.all([
        api("/automation/workflow/templates/script", { method: "GET" }) as any,
        api("/automation/workflow/templates/tts", { method: "GET" }) as any,
        api("/automation/workflow/templates/video", { method: "GET" }) as any,
      ]);
      const scriptData = scriptResult?.data || scriptResult;
      const ttsData = ttsResult?.data || ttsResult;
      const videoData = videoResult?.data || videoResult;
      if (scriptData?.success) setScriptTemplates(scriptData.templates || []);
      if (ttsData?.success) setTtsTemplates(ttsData.templates || []);
      if (videoData?.success) setVideoTemplates(videoData.templates || []);
    } catch (err) {
      console.error("Load templates failed", err);
    }
  }

  async function loadScriptTemplate(templateId: string) {
    if (!templateId || !selectedPostId) return;
    try {
      const result = (await api(
        `/automation/workflow/templates/script/${templateId}/prompt?postId=${selectedPostId}`,
        { method: "GET" }
      )) as any;
      const responseData = result?.data || result;
      if (responseData?.success) setScriptPrompt(responseData.prompt || "");
    } catch (err) {
      console.error("Load script template failed", err);
    }
  }

  async function saveScript() {
    if (!session || !editableScript.trim()) {
      alert("Please write content before saving.");
      return;
    }
    try {
      const result = (await api(`/automation/workflow/sessions/${session.id}/script`, {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ userId: "default", scriptPrompt, generatedScript: editableScript.trim(), scriptTemplateId: selectedScriptTemplate }),
      })) as any;
      const responseData = result?.data || result;
      if (responseData?.success) {
        setSession(responseData.session);
        setSavedScript(editableScript.trim());
        alert("Saved.");
      } else {
        alert("Save failed: " + (responseData?.message || "Unknown error"));
      }
    } catch (err: any) {
      alert("Save error: " + err?.message);
    }
  }

  async function processAutomation() {
    if (!session || !selectedTtsTemplate || !selectedVideoTemplate) {
      alert("Choose TTS and Video templates.");
      return;
    }
    if (!savedScript.trim()) {
      alert("Save content first.");
      return;
    }
    try {
      setProcessing(true);
      const result = (await api(`/automation/workflow/sessions/${session.id}/process`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ userId: "default", ttsTemplateId: selectedTtsTemplate, videoTemplateId: selectedVideoTemplate }),
      })) as any;
      const responseData = result?.data || result;
      if (responseData?.success) {
        checkProcessingStatus();
      } else {
        alert("Process start failed: " + (responseData?.message || "Unknown error"));
        setProcessing(false);
      }
    } catch (err: any) {
      alert("Process error: " + err?.message);
      setProcessing(false);
    }
  }

  async function processTtsOnly() {
    if (!session || !selectedTtsTemplate) {
      alert("Choose TTS template.");
      return;
    }
    if (!savedScript.trim()) {
      alert("Save content first.");
      return;
    }
    try {
      setProcessing(true);
      const result = (await api(`/automation/workflow/sessions/${session.id}/process-tts-only`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ userId: "default", ttsTemplateId: selectedTtsTemplate }),
      })) as any;
      const responseData = result?.data || result;
      if (responseData?.success) {
        checkProcessingStatus();
      } else {
        alert("TTS start failed: " + (responseData?.message || "Unknown error"));
        setProcessing(false);
      }
    } catch (err: any) {
      alert("TTS error: " + err?.message);
      setProcessing(false);
    }
  }

  async function processVideoOnly() {
    if (!session || !selectedVideoTemplate) {
      alert("Choose Video template.");
      return;
    }
    try {
      setProcessing(true);
      const result = (await api(`/automation/workflow/sessions/${session.id}/process-video-only`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ userId: "default", videoTemplateId: selectedVideoTemplate }),
      })) as any;
      const responseData = result?.data || result;
      if (responseData?.success) {
        checkProcessingStatus();
      } else {
        alert("Video start failed: " + (responseData?.message || "Unknown error"));
        setProcessing(false);
      }
    } catch (err: any) {
      alert("Video error: " + err?.message);
      setProcessing(false);
    }
  }

  async function checkProcessingStatus() {
    if (!session) return;
    try {
      const result = (await api(`/automation/workflow/status/${session.id}?userId=default`, { method: "GET" })) as any;
      const responseData = result?.data || result;
      await fetchProgressStatus();
      if (responseData?.success) {
        const status = responseData.status;
        if (status === "COMPLETED" || status === "FAILED") {
          setProcessing(false);
          if (selectedPostId) initializeWorkflowForPost(selectedPostId);
          alert(status === "COMPLETED" ? "Processing completed" : "Processing failed. Check logs.");
        } else {
          setTimeout(checkProcessingStatus, 2000);
        }
      }
    } catch (err) {
      console.error("Status check failed", err);
    }
  }

  function openTemplateModal(mode: "create" | "edit", template?: any) {
    setTemplateModalMode(mode);
    if (mode === "edit" && template) {
      setEditingTemplate({ ...template });
      setTemplateForm({
        name: String(template.name || ""),
        description: String(template.description || ""),
        guidance: String(template.guidance || ""),
        style: String(template.style || ""),
        length: String(template.length || ""),
        targetAudience: String(template.targetAudience || ""),
      });
    } else {
      setEditingTemplate(null);
      setTemplateForm({ name: "", description: "", guidance: "", style: "", length: "", targetAudience: "" });
    }
    setShowTemplateModal(true);
  }

  async function saveTemplate() {
    try {
      if (!templateForm.name.trim()) { alert("Enter template name."); return; }
      if (!templateForm.guidance.trim()) { alert("Enter guidance."); return; }
      const isEdit = templateModalMode === "edit";
      let url = "/automation/workflow/templates/script";
      let method: "POST" | "PUT" = "POST";
      if (isEdit) {
        if (!editingTemplate?.id) { alert("Missing template id."); return; }
        url = `/automation/workflow/templates/script/${editingTemplate.id}`;
        method = "PUT";
      }
      const cleanData = {
        name: templateForm.name.trim(),
        description: templateForm.description.trim(),
        guidance: templateForm.guidance.trim(),
        style: templateForm.style.trim(),
        length: templateForm.length.trim(),
        targetAudience: templateForm.targetAudience.trim(),
      };
      const res = (await api(url, { method, headers: { "Content-Type": "application/json" }, body: JSON.stringify(cleanData) })) as any;
      const responseData = res?.data || res;
      if (responseData?.success) {
        alert(isEdit ? "Template updated" : "Template created");
        setShowTemplateModal(false);
        loadTemplates();
      } else {
        alert("Template save failed: " + (responseData?.message || "Unknown error"));
      }
    } catch (err: any) {
      alert("Template error: " + err?.message);
    }
  }

  async function deleteTemplate(templateId: string) {
    if (!templateId) return;
    if (!confirm("Delete selected template?")) return;
    try {
      const res = (await api(`/automation/workflow/templates/script/${templateId}`, { method: "DELETE" })) as any;
      const responseData = res?.data || res;
      if (responseData?.success) {
        alert("Deleted");
        if (selectedScriptTemplate === templateId) setSelectedScriptTemplate("");
        loadTemplates();
      } else {
        alert("Delete failed: " + (responseData?.message || "Unknown error"));
      }
    } catch (err: any) {
      alert("Delete error: " + err?.message);
    }
  }

  function createIntegratedContent() {
    const now = new Date().toISOString();
    let s = "";
    if (editableScript.trim()) s += `=== Content ===\n${editableScript.trim()}\n\n`;
    if (scriptPrompt.trim()) s += `=== Prompt ===\n${scriptPrompt.trim()}\n\n`;
    if (selectedScriptTemplate) {
      const t = scriptTemplates.find((x) => x.id === selectedScriptTemplate);
      if (t) {
        s += `=== Template ===\nName: ${t.name}\n`;
        if (t.description) s += `Desc: ${t.description}\n`;
        if (t.style) s += `Style: ${t.style}\n`;
        if (t.length) s += `Length: ${t.length}\n`;
        if (t.targetAudience) s += `Audience: ${t.targetAudience}\n`;
      }
    }
    s += `\nGenerated at ${now}`;
    return s;
  }

  const categoryStyle = useMemo(() => {
    const colors: any = {
      Comedy: { bg: "rgba(245,158,11,.12)", color: "#f59e0b" },
      Gaming: { bg: "rgba(139,69,19,.12)", color: "#8b4513" },
      Animals: { bg: "rgba(22,163,74,.12)", color: "#16a34a" },
      Sports: { bg: "rgba(37,99,255,.12)", color: "#2563ff" },
      News: { bg: "rgba(239,68,68,.12)", color: "#ef4444" },
      Others: { bg: "rgba(107,114,128,.12)", color: "#6b7280" },
    };
    return colors[post?.category as any] || colors.Others;
  }, [post?.category]);

  function getStatusColor(status: string): string {
    switch (status) {
      case "DRAFT": return "var(--muted)";
      case "SCRIPT_GENERATED": return "var(--success)";
      case "TTS_PROCESSING":
      case "EDITING": return "var(--warning)";
      case "COMPLETED": return "var(--success)";
      case "FAILED": return "var(--danger)";
      default: return "var(--muted)";
    }
  }

  function getStatusText(status: string): string {
    switch (status) {
      case "DRAFT": return "Draft";
      case "SCRIPT_GENERATED": return "Script Ready";
      case "TTS_PROCESSING": return "TTS Processing";
      case "EDITING": return "Editing";
      case "COMPLETED": return "Completed";
      case "FAILED": return "Failed";
      default: return status;
    }
  }

  if (loading) {
    return (
      <div style={{ display: "flex", justifyContent: "center", alignItems: "center", height: "60vh", flexDirection: "column", gap: "var(--space-4)" }}>
        <div style={{ color: "var(--muted)", fontSize: 16 }}>Loading workflow...</div>
      </div>
    );
  }

  if (error) {
    return (
      <div style={{ display: "flex", justifyContent: "center", alignItems: "center", height: "60vh", flexDirection: "column", gap: "var(--space-4)" }}>
        <div style={{ color: "var(--danger)", textAlign: "center", maxWidth: 500 }}>
          <div style={{ fontWeight: 600, marginBottom: 8, fontSize: 18 }}>Error</div>
          <div style={{ marginBottom: 16 }}>{error}</div>
          <button className="toss-btn toss-btn-primary" onClick={() => { setError(""); loadBookmarkedPosts(); }}>Retry</button>
        </div>
      </div>
    );
  }

  if (bookmarkedPosts.length === 0) {
    return (
      <div style={{ display: "flex", justifyContent: "center", alignItems: "center", height: "60vh", flexDirection: "column", gap: "var(--space-4)" }}>
        <div style={{ textAlign: "center", maxWidth: 500 }}>
          <div style={{ fontWeight: 600, marginBottom: 8, fontSize: 18 }}>No bookmarks yet</div>
          <div style={{ color: "var(--text-secondary)", marginBottom: 16 }}>Bookmark a Reddit post to start workflow.</div>
          <button className="toss-btn toss-btn-primary" onClick={() => router.push("/automation")}>Go to Automation</button>
        </div>
      </div>
    );
  }

  if (!session || !post) {
    return (
      <div style={{ display: "flex", justifyContent: "center", alignItems: "center", height: "60vh" }}>
        <div style={{ color: "var(--muted)" }}>Preparing data...</div>
      </div>
    );
  }

  return (
    <div style={{ padding: "var(--space-4)", maxWidth: 1400, margin: "0 auto" }}>
      <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: "var(--space-4)", height: "calc(100vh - 220px)" }}>
        <div style={{ background: "var(--bg-secondary)", borderRadius: "var(--radius-md)", padding: "var(--space-4)", overflow: "auto" }}>
          <div style={{ display: "flex", alignItems: "center", gap: 8, marginBottom: 8 }}>
            <span className="toss-badge" style={{ background: categoryStyle.bg, color: categoryStyle.color, fontSize: 12 }}>{post.category}</span>
            <span style={{ fontSize: 12, color: "var(--muted)", fontWeight: 600 }}>r/{post.subreddit}</span>
            <span className="toss-badge" style={{ background: getStatusColor(session.status) + "20", color: getStatusColor(session.status), fontSize: 12, fontWeight: 600 }}>{getStatusText(session.status)}</span>
          </div>
          <h4 style={{ fontSize: 16, fontWeight: 600, marginBottom: 8, color: "var(--text)", lineHeight: 1.4 }}>{post.title}</h4>
          <div style={{ display: "flex", gap: 12, fontSize: 12, color: "var(--muted)", marginBottom: 12 }}>
            <span>by {post.author}</span>
            <span style={{ color: "var(--success)", fontWeight: 600 }}>score {post.score?.toLocaleString?.() ?? post.score}</span>
            <span style={{ color: "var(--primary)", fontWeight: 600 }}>comments {post.numComments}</span>
            <span>ratio {((post.upvoteRatio || 0) * 100).toFixed(1)}%</span>
          </div>
          <div style={{ maxHeight: "40vh", overflowY: "auto", paddingRight: 8 }}>
            <TopCommentsList result={extractTopComments(post)} />
          </div>
        </div>

        <div style={{ display: "grid", gridTemplateRows: "auto auto 1fr auto", gap: "var(--space-4)" }}>
          <div style={{ background: "var(--surface)", border: "1px solid var(--border)", borderRadius: "var(--radius-lg)", padding: "var(--space-4)" }}>
            <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", marginBottom: 8 }}>
              <label style={{ fontSize: 14, fontWeight: 600, color: "var(--text-secondary)" }}>GPT Script Template</label>
              <div style={{ display: "flex", gap: 8 }}>
                <button className="toss-btn toss-btn-ghost" style={{ fontSize: 12, padding: "6px 12px" }} onClick={() => openTemplateModal("create")}>New</button>
                {selectedScriptTemplate && (
                  <>
                    <button className="toss-btn toss-btn-secondary" style={{ fontSize: 12, padding: "6px 12px" }} onClick={() => {
                      const t = scriptTemplates.find((x) => x.id === selectedScriptTemplate);
                      if (t) openTemplateModal("edit", t);
                    }}>Edit</button>
                    <button className="toss-btn toss-btn-outline" style={{ fontSize: 12, padding: "6px 12px", color: "var(--danger)" }} onClick={() => deleteTemplate(selectedScriptTemplate)}>Delete</button>
                  </>
                )}
              </div>
            </div>
            <select className="toss-select" value={selectedScriptTemplate} onChange={(e) => {
              setSelectedScriptTemplate(e.target.value);
              if (e.target.value) loadScriptTemplate(e.target.value);
            }}>
              <option value="">Select a template...</option>
              {scriptTemplates.map((t: any) => (
                <option key={t.id} value={t.id}>{t.name} ({t.style || "N/A"})</option>
              ))}
            </select>
            {selectedScriptTemplate && (
              <div style={{ background: "var(--info-light)", border: "1px solid var(--info)", borderRadius: "var(--radius-md)", padding: "var(--space-3)", marginTop: 8 }}>
                <div style={{ fontSize: 14, fontWeight: 600, color: "var(--info)", marginBottom: 8 }}>Selected Template</div>
                <div style={{ fontSize: 13, color: "var(--text-secondary)" }}>
                  {scriptTemplates.find((t: any) => t.id === selectedScriptTemplate)?.description || scriptTemplates.find((t: any) => t.id === selectedScriptTemplate)?.guidance || "No description"}
                </div>
              </div>
            )}
            <div style={{ marginTop: 8 }}>
              <div style={{ background: "var(--bg-secondary)", border: "1px solid var(--border)", borderRadius: "var(--radius-md)", padding: "var(--space-3)", height: 200, overflow: "auto", fontSize: 13, fontFamily: "monospace", color: "var(--text-secondary)", whiteSpace: "pre-wrap" }}>
                {scriptPrompt || "Select a template to load prompt..."}
              </div>
            </div>
          </div>

          <div style={{ background: "var(--surface)", border: "1px solid var(--border)", borderRadius: "var(--radius-lg)", padding: "var(--space-4)" }}>
            <label style={{ display: "block", fontSize: 14, fontWeight: 600, marginBottom: 8, color: "var(--text-secondary)" }}>Merged Content (Reddit + Comments)</label>
            <textarea className="toss-input" style={{ width: "100%", height: 260, resize: "vertical", fontFamily: "monospace", fontSize: 13 }} value={editableScript} onChange={(e) => setEditableScript(e.target.value)} placeholder="Write or paste your content here..." />
            <div style={{ display: "flex", gap: 8, marginTop: 8 }}>
              <button className="toss-btn toss-btn-primary" onClick={saveScript} disabled={!editableScript.trim()} style={{ fontSize: 14, fontWeight: 600, padding: "12px 20px" }}>Save Content</button>
              <button className="toss-btn toss-btn-secondary" onClick={() => { navigator.clipboard.writeText(createIntegratedContent()).then(() => alert("Copied"), () => alert("Copy failed")); }} style={{ fontSize: 14, padding: "12px 20px" }}>Copy Integrated</button>
              <button className="toss-btn toss-btn-outline" onClick={() => { const s = createIntegratedContent(); navigator.clipboard.writeText(s).finally(() => window.open("https://chat.openai.com", "_blank")); }} style={{ fontSize: 14, padding: "12px 20px" }}>Open ChatGPT</button>
            </div>
          </div>

          <div style={{ background: "var(--surface)", border: "1px solid var(--border)", borderRadius: "var(--radius-lg)", padding: "var(--space-4)" }}>
            <div style={{ fontSize: 14, fontWeight: 700, marginBottom: 8, color: "var(--text)" }}>Saved Content</div>
            <div style={{ whiteSpace: "pre-wrap", lineHeight: 1.6, fontSize: 13, color: "var(--text-secondary)", fontFamily: "monospace", maxHeight: 160, overflow: "auto" }}>
              {savedScript || "No saved content yet."}
            </div>
            <div style={{ marginTop: 8, textAlign: "center", background: session.status === "SCRIPT_GENERATED" ? "var(--success-light)" : "var(--bg-secondary)", border: `1px solid ${session.status === "SCRIPT_GENERATED" ? "var(--success)" : "var(--border)"}`, borderRadius: "var(--radius-md)", padding: "var(--space-3)" }}>
              <div style={{ fontSize: 14, fontWeight: 600, color: session.status === "SCRIPT_GENERATED" ? "var(--success)" : "var(--text-secondary)", marginBottom: 8 }}>Status: {getStatusText(session.status)}</div>
              <div style={{ fontSize: 13, color: "var(--text-secondary)" }}>{session.status === "SCRIPT_GENERATED" ? "Ready for TTS & Video" : "Proceed when content is ready"}</div>
            </div>
          </div>

          <div style={{ borderTop: "1px solid var(--border)", paddingTop: "var(--space-4)" }}>
            <h4 style={{ fontSize: 16, fontWeight: 700, marginBottom: 12, color: "var(--text)" }}>Run TTS + Video</h4>
            <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 12, marginBottom: 16 }}>
              <div>
                <label style={{ display: "block", fontSize: 13, fontWeight: 600, marginBottom: 8, color: "var(--text-secondary)" }}>TTS Template</label>
                <select className="toss-select" style={{ fontSize: 13 }} value={selectedTtsTemplate} onChange={(e) => setSelectedTtsTemplate(e.target.value)}>
                  <option value="">Choose TTS...</option>
                  {ttsTemplates.map((t: any) => (<option key={t.id} value={t.id}>{t.name || t.id}</option>))}
                </select>
              </div>
              <div>
                <label style={{ display: "block", fontSize: 13, fontWeight: 600, marginBottom: 8, color: "var(--text-secondary)" }}>Video Template</label>
                <select className="toss-select" style={{ fontSize: 13 }} value={selectedVideoTemplate} onChange={(e) => setSelectedVideoTemplate(e.target.value)}>
                  <option value="">Choose Video...</option>
                  {videoTemplates.map((t: any) => (<option key={t.id} value={t.id}>{t.name || t.id}</option>))}
                </select>
              </div>
            </div>
            <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
              <button className="toss-btn toss-btn-primary" onClick={processAutomation} disabled={processing}>Run All</button>
              <button className="toss-btn toss-btn-secondary" onClick={processTtsOnly} disabled={processing || !selectedTtsTemplate}>Run TTS Only</button>
              <button className="toss-btn toss-btn-outline" onClick={processVideoOnly} disabled={processing || !selectedVideoTemplate}>Run Video Only</button>
            </div>
            {processing && (
              <div style={{ marginTop: 12 }}>
                <div style={{ height: 10, background: "var(--bg-secondary)", border: "1px solid var(--border)", borderRadius: 999, overflow: "hidden" }}>
                  <div style={{ width: `${Math.max(0, Math.min(100, progress))}%`, height: "100%", background: "var(--primary)", transition: "width 0.5s ease" }} />
                </div>
                <div style={{ fontSize: 12, color: "var(--text-secondary)", textAlign: "center", marginTop: 6 }}>{Math.round(progress)}% {progressMessage || "Processing..."}</div>
              </div>
            )}
            {session.errorMessage && (
              <div style={{ marginTop: 16, background: "var(--danger-light)", border: "1px solid var(--danger)", borderRadius: "var(--radius-md)", padding: "var(--space-3)" }}>
                <div style={{ fontSize: 12, fontWeight: 600, marginBottom: 6, color: "var(--danger)" }}>Last Error</div>
                <div style={{ fontSize: 11, color: "var(--text-secondary)" }}>{session.errorMessage}</div>
              </div>
            )}
          </div>
        </div>
      </div>

      {showTemplateModal && (
        <TemplateModal
          mode={templateModalMode}
          form={templateForm}
          onChange={setTemplateForm}
          onClose={() => setShowTemplateModal(false)}
          onSave={saveTemplate}
        />
      )}
    </div>
  );
}

