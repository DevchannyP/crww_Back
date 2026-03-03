"use client";
import React from "react";

export interface RedditPost {
  id: number;
  title: string;
  selfText: string;
  category: string;
  subreddit: string;
  author: string;
  score: number;
  numComments: number;
  postUrl: string;
  upvoteRatio?: number;
  commentsJson?: string;
  commentsStatus?: "available" | "empty" | "oversized" | "error";
}

export type CommentsResult = {
  comments: Array<{
    id: number;
    author: string;
    body: string;
    score: number;
    rank: number;
  }>;
  status: "success" | "empty" | "oversized" | "error";
  message: string;
};

export function extractTopComments(postData: RedditPost): CommentsResult {
  if (postData.commentsStatus === "oversized") {
    return { comments: [], status: "oversized", message: "Comments payload is oversized" };
  }
  if (postData.commentsStatus === "empty" || !postData.commentsJson) {
    return { comments: [], status: "empty", message: "No comments available" };
  }
  if (postData.commentsStatus === "error") {
    return { comments: [], status: "error", message: "Failed to fetch comments" };
  }

  try {
    const parsed = JSON.parse(postData.commentsJson || "[]");
    if (!Array.isArray(parsed)) {
      return { comments: [], status: "error", message: "Invalid comments payload" };
    }
    const top = parsed
      .filter((c: any) => c && typeof c === "object")
      .sort((a: any, b: any) => (b?.score || 0) - (a?.score || 0))
      .slice(0, 15)
      .map((c: any, idx: number) => ({
        id: idx + 1,
        author: String(c.author ?? "Unknown"),
        body: String(c.body ?? "").slice(0, 500),
        score: Number(c.score ?? 0),
        rank: idx + 1,
      }));
    return { comments: top, status: "success", message: `Top ${top.length} of ${parsed.length}` };
  } catch {
    return { comments: [], status: "error", message: "Comments JSON parse error" };
  }
}

export function TopCommentsList({ result }: { result: CommentsResult }) {
  const { comments, status, message } = result;
  if (status !== "success" || comments.length === 0) {
    const color = status === "error" ? "var(--danger)" : status === "oversized" ? "var(--warning)" : "var(--muted)";
    return (
      <div style={{ textAlign: "center", padding: "var(--space-6)", color, fontSize: 14, borderRadius: "var(--radius-md)", border: status === "error" ? "1px solid rgba(239,68,68,.2)" : status === "oversized" ? "1px solid rgba(245,158,11,.2)" : "none" }}>
        {message || (status === "empty" ? "No comments" : status)}
      </div>
    );
  }
  return (
    <div style={{ display: "flex", flexDirection: "column", gap: 12 }}>
      {comments.map((c) => {
        const scoreStyle = c.score >= 100 ? { bg: "rgba(76,175,80,.1)", color: "#4CAF50" } : c.score >= 20 ? { bg: "rgba(255,193,7,.1)", color: "#FFC107" } : { bg: "rgba(158,158,158,.1)", color: "#9E9E9E" };
        return (
          <div key={c.id} style={{ background: "var(--bg)", borderRadius: "var(--radius-md)", padding: "var(--space-3)", border: "1px solid var(--border)" }}>
            <div style={{ display: "flex", alignItems: "center", gap: 8, marginBottom: 8, fontSize: 12 }}>
              <span className="toss-badge" style={{ background: "var(--primary)", color: "white", fontWeight: "bold", minWidth: 24, textAlign: "center" }}>#{c.rank}</span>
              <span style={{ fontWeight: 600, color: "var(--text)" }}>by {c.author}</span>
              <span className="toss-badge" style={{ background: scoreStyle.bg, color: scoreStyle.color, fontWeight: 600 }}>score {c.score.toLocaleString()}</span>
            </div>
            <div style={{ fontSize: 13, lineHeight: 1.5, color: "var(--text-secondary)", whiteSpace: "pre-wrap" }}>{c.body}</div>
          </div>
        );
      })}
    </div>
  );
}

