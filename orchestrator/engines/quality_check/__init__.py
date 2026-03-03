#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Quality Check Plugin (minimal, robust)
- Provides a safe, fast pass/fail with basic media probes.
"""

from __future__ import annotations

import json
import logging
import subprocess
from pathlib import Path
from typing import Any, Dict, List, Tuple

logger = logging.getLogger(__name__)

PLUGIN_INFO = {
    "name": "Quality Check System",
    "version": "2.1.0",
    "uses": "quality.check",
    "description": "Basic audio/video/subtitle checks with ffprobe fallback",
    "author": "Reddit Automation System",
}


def execute(config: Dict[str, Any], context: Dict[str, Any]) -> Dict[str, Any]:
    """Run lightweight quality checks and emit a JSON report.

    Expected context keys: job_id, workspace
    """
    job_id = context.get("job_id", "unknown")
    workspace = Path(context.get("workspace", ".")).resolve()

    try:
        files = _collect_files(workspace)
        results: Dict[str, Any] = {}
        issues: List[Dict[str, Any]] = []

        # Audio
        if files["audio"]:
            audio_ok, audio_issues = _check_audio(files["audio"]) 
            results["audio"] = {"passed": audio_ok, "issues": audio_issues}
            issues.extend(audio_issues)

        # Video
        if files["video"]:
            video_ok, video_issues = _check_video(files["video"]) 
            results["video"] = {"passed": video_ok, "issues": video_issues}
            issues.extend(video_issues)

        # Subtitles (presence/size)
        if files["subtitles"]:
            sub_ok = all(Path(p).stat().st_size > 0 for p in files["subtitles"]) 
            sub_issues: List[Dict[str, Any]] = [] if sub_ok else [
                {"severity": "warning", "msg": "Empty subtitle file detected"}
            ]
            results["subtitle"] = {"passed": sub_ok, "issues": sub_issues}
            issues.extend(sub_issues)

        overall_passed = all(section.get("passed", True) for section in results.values())

        qc_dir = workspace / "06_qc"
        qc_dir.mkdir(parents=True, exist_ok=True)
        report_path = qc_dir / f"{job_id}_quality_report.json"

        report = {
            "job_id": job_id,
            "overall_passed": overall_passed,
            "issues": issues,
            "results": results,
            "files_checked": files,
        }
        report_path.write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")

        return {
            "success": True,
            "passed": overall_passed,
            "qc_report": str(report_path),
            "issues_count": len(issues),
        }

    except Exception as e:
        logger.exception("Quality check failed")
        return {"success": False, "passed": False, "error": str(e)}


def _collect_files(workspace: Path) -> Dict[str, List[str]]:
    audio = [str(p) for p in (workspace / "03_mix").glob("*_mixed.wav")]
    video = [str(p) for p in (workspace / "05_edit").glob("*.mp4")]
    if not video:
        video = [str(p) for p in (workspace / "00_src").glob("*.mp4")]
    subs = [str(p) for p in (workspace / "04_sub").glob("*.ass")] + [
        str(p) for p in (workspace / "04_sub").glob("*.srt")
    ]
    return {"audio": audio, "video": video, "subtitles": subs}


def _check_audio(paths: List[str]) -> Tuple[bool, List[Dict[str, Any]]]:
    issues: List[Dict[str, Any]] = []
    ok = True
    for p in paths:
        try:
            info = _ffprobe(p)
            if not info:
                ok = False
                issues.append({"severity": "warning", "file": p, "msg": "ffprobe failed"})
                continue
            if info.get("channels") not in (1, 2):
                ok = False
                issues.append({"severity": "warning", "file": p, "msg": "unexpected channel count"})
        except Exception as e:
            ok = False
            issues.append({"severity": "warning", "file": p, "msg": f"probe error: {e}"})
    return ok, issues


def _check_video(paths: List[str]) -> Tuple[bool, List[Dict[str, Any]]]:
    issues: List[Dict[str, Any]] = []
    ok = True
    for p in paths:
        try:
            info = _ffprobe(p)
            if not info:
                ok = False
                issues.append({"severity": "warning", "file": p, "msg": "ffprobe failed"})
                continue
            if info.get("width", 0) < 640 or info.get("height", 0) < 360:
                ok = False
                issues.append({"severity": "warning", "file": p, "msg": "low resolution"})
        except Exception as e:
            ok = False
            issues.append({"severity": "warning", "file": p, "msg": f"probe error: {e}"})
    return ok, issues


def _ffprobe(path: str) -> Dict[str, Any] | None:
    cmd = [
        "ffprobe",
        "-v",
        "error",
        "-select_streams",
        "v:0",
        "-show_entries",
        "stream=width,height,codec_name:stream=channels",
        "-of",
        "json",
        path,
    ]
    try:
        res = subprocess.run(cmd, capture_output=True, text=True, timeout=15)
        if res.returncode != 0:
            return None
        data = json.loads(res.stdout)
        streams = data.get("streams", [])
        if not streams:
            return None
        d = streams[0]
        return {
            "width": d.get("width"),
            "height": d.get("height"),
            "codec": d.get("codec_name"),
            "channels": d.get("channels"),
        }
    except Exception:
        return None

