"""
Lightweight smoke tests to pin core routes and CLI availability.
Routes are validated by file presence; CLIs are checked for successful help exit.
"""

from pathlib import Path
import subprocess

REPO_ROOT = Path(__file__).resolve().parent.parent


def test_frontend_routes_exist():
    """Ensure key Next.js app routes exist so navigation surfaces stay in place."""
    app_root = REPO_ROOT / "frontend" / "app"
    expected = [
        "page.tsx",
        "automation/page.tsx",
        "automation/detail/[id]/page.tsx",
        "automation/workflow/page.tsx",
        "crawl/page.tsx",
        "finals/page.tsx",
        "integrations/page.tsx",
        "publish/page.tsx",
        "schedules/page.tsx",
        "scripts/page.tsx",
        "templates/page.tsx",
        "videos/page.tsx",
    ]
    missing = [p for p in expected if not (app_root / p).exists()]
    assert not missing, f"Missing route files: {missing}"


def test_tts_help_exits_cleanly():
    """TTS CLI should exit on --help without binding a port."""
    result = subprocess.run(
        ["python", "tools/tts/app_tts.py", "--help"],
        cwd=REPO_ROOT,
        capture_output=True,
        text=True,
        timeout=10,
    )
    assert result.returncode == 0, result.stderr
    assert "Usage: python tools/tts/app_tts.py" in result.stdout


def test_orchestrator_help_exits_cleanly():
    """Orchestrator CLI help should return 0 for smoke health."""
    result = subprocess.run(
        ["python", "orchestrator/orchestrator.py", "--help"],
        cwd=REPO_ROOT,
        capture_output=True,
        text=True,
        timeout=10,
    )
    assert result.returncode == 0, result.stderr
    assert "Reddit Video Orchestrator" in result.stdout

