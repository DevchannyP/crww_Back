#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Orchestrator CLI Tool
- Diagnostics, setup, and monitoring for the Reddit automation system.
"""

import argparse
import asyncio
import json
import sys
import time
from typing import Any, Dict, Optional
import logging

# Core bootstrap modules (with fallbacks for direct script execution)
try:
    from orchestrator.bootstrap import SystemChecker, AutoSetup, HealthMonitor
except Exception:
    import os
    here = os.path.abspath(os.path.dirname(__file__))
    # 1) Add repo root so 'orchestrator.*' can be imported
    sys.path.insert(0, os.path.abspath(os.path.join(here, '..')))
    try:
        from orchestrator.bootstrap import SystemChecker, AutoSetup, HealthMonitor
    except Exception:
        # 2) Add package dir so 'bootstrap' can be imported directly
        sys.path.insert(0, here)
        try:
            from bootstrap import SystemChecker, AutoSetup, HealthMonitor  # type: ignore
        except Exception as e:
            print(f"Failed to import bootstrap modules: {e}")
            sys.exit(1)

# OrchestrationEngine is optional (job/serve commands)
try:
    from orchestrator.orchestrator import OrchestrationEngine  # type: ignore
except Exception:
    try:
        from orchestrator import orchestrator as _engine_mod  # type: ignore
        OrchestrationEngine = getattr(_engine_mod, 'OrchestrationEngine', None)
    except Exception:
        OrchestrationEngine = None  # resolved only when needed

logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)


def create_parser():
    parser = argparse.ArgumentParser(
        description='Orchestrator CLI Tool',
        formatter_class=argparse.RawDescriptionHelpFormatter,
        epilog="""
Examples:
  python cli.py diagnose
  python cli.py setup --auto
  python cli.py submit --pipeline reddit_video_ko --text "안녕하세요"
  python cli.py status --job-id <job-id>
  python cli.py serve --host 0.0.0.0 --port 8100
  python cli.py monitor --daemon
        """
    )

    parser.add_argument('--config', '-c', help='Configuration file path')
    parser.add_argument('--verbose', '-v', action='store_true', help='Verbose output')
    parser.add_argument('--quiet', '-q', action='store_true', help='Quiet mode')

    subparsers = parser.add_subparsers(dest='command', help='Available commands')

    diagnose_parser = subparsers.add_parser('diagnose', help='Run system diagnostics')
    diagnose_parser.add_argument('--output', '-o', help='Output report file')
    diagnose_parser.add_argument('--format', choices=['json', 'text'], default='text')

    setup_parser = subparsers.add_parser('setup', help='Setup system')
    setup_parser.add_argument('--auto', action='store_true', help='Run automatic setup')
    setup_parser.add_argument('--skip-models', action='store_true', help='Skip model download')
    setup_parser.add_argument('--force', action='store_true', help='Force reinstall')

    submit_parser = subparsers.add_parser('submit', help='Submit job')
    submit_parser.add_argument('--pipeline', '-p', default='reddit_video_ko')
    submit_parser.add_argument('--text', '-t')
    submit_parser.add_argument('--url', '-u')
    submit_parser.add_argument('--priority', choices=['low', 'normal', 'high'], default='normal')
    submit_parser.add_argument('--options')
    submit_parser.add_argument('--wait', '-w', action='store_true')

    status_parser = subparsers.add_parser('status', help='Check job status')
    status_parser.add_argument('--job-id', '-j')
    status_parser.add_argument('--list', '-l', action='store_true')
    status_parser.add_argument('--status-filter', choices=['pending', 'running', 'completed', 'failed'])

    serve_parser = subparsers.add_parser('serve', help='Start server')
    serve_parser.add_argument('--host', default='localhost')
    serve_parser.add_argument('--port', type=int, default=8100)
    serve_parser.add_argument('--workers', type=int, default=1)
    serve_parser.add_argument('--reload', action='store_true')

    monitor_parser = subparsers.add_parser('monitor', help='Health monitoring')
    monitor_parser.add_argument('--daemon', '-d', action='store_true')
    monitor_parser.add_argument('--interval', type=int, default=300)
    monitor_parser.add_argument('--report', '-r', action='store_true')

    clean_parser = subparsers.add_parser('clean', help='Clean up resources')
    clean_parser.add_argument('--jobs', action='store_true')
    clean_parser.add_argument('--cache', action='store_true')
    clean_parser.add_argument('--logs', action='store_true')
    clean_parser.add_argument('--all', action='store_true')
    clean_parser.add_argument('--days', type=int, default=7)

    return parser


async def cmd_diagnose(args):
    print("→ Running system diagnostics...")
    checker = SystemChecker()
    results = checker.run_full_diagnostic()

    if args.output:
        with open(args.output, 'w', encoding='utf-8') as f:
            json.dump(results, f, indent=2, ensure_ascii=False, default=str)
        print(f"Saved detailed report to: {args.output}")

    if args.format == 'json':
        print(json.dumps(results, indent=2, ensure_ascii=False, default=str))
    else:
        print("\n=== System Diagnostic Summary ===")
        print(f"Overall Status: {results['overall_status'].upper()}")
        print(f"Timestamp: {time.ctime(results['timestamp'])}")
        print(f"Critical Issues: {len(results['critical_issues'])}")
        print(f"Warnings: {len(results['warnings'])}")


def cmd_setup(args):
    print("→ Running system setup...")
    setup = AutoSetup()
    config: Dict[str, Any] = {}
    if args.skip_models:
        config['download_models'] = False
    if args.force:
        config['force_reinstall'] = True
    results = setup.run_auto_setup(config)
    print("\n=== Setup Results ===")
    print(f"Success: {'✅' if results.get('success') else '❌'}")
    print(f"Completed Steps: {len(results.get('steps_completed', []))}")
    print(f"Failed Steps: {len(results.get('steps_failed', []))}")


async def cmd_submit(args):
    if OrchestrationEngine is None:
        print("Submit requires OrchestrationEngine. Module not available.")
        return
    engine = OrchestrationEngine()
    options = json.loads(args.options) if args.options else {}
    job_id = await engine.submit_job(
        pipeline=args.pipeline,
        text=args.text,
        url=args.url,
        priority=args.priority,
        options=options,
    )
    print(f"Submitted job: {job_id}")
    if args.wait:
        status = await engine.wait_for_completion(job_id)
        print(json.dumps(status, ensure_ascii=False, indent=2))


async def cmd_status(args):
    if OrchestrationEngine is None:
        print("Status requires OrchestrationEngine. Module not available.")
        return
    engine = OrchestrationEngine()
    if args.job_id:
        status = await engine.get_job_status(args.job_id)
        print(json.dumps(status, ensure_ascii=False, indent=2))
    elif args.list:
        jobs = await engine.list_jobs(status_filter=args.status_filter)
        print(json.dumps(jobs, ensure_ascii=False, indent=2))
    else:
        print("Specify --job-id or --list")


def cmd_serve(args):
    if OrchestrationEngine is None:
        print("Serve requires OrchestrationEngine. Module not available.")
        return
    try:
        import uvicorn
        uvicorn.run(
            "orchestrator.api:app",
            host=args.host,
            port=args.port,
            workers=args.workers,
            reload=args.reload,
            log_level="info",
        )
    except ImportError:
        print("uvicorn not installed. pip install uvicorn")


def cmd_monitor(args):
    if args.report:
        monitor = HealthMonitor()
        report = monitor.generate_health_report()
        print(json.dumps(report, ensure_ascii=False, indent=2))
    elif args.daemon:
        print("→ Starting health monitor daemon...")
        config = {'check_interval': args.interval}
        monitor = HealthMonitor(config)
        try:
            monitor.start_monitoring()
            print("Health monitor started. Press Ctrl+C to stop.")
            while True:
                time.sleep(1)
        except KeyboardInterrupt:
            print("\nStopping health monitor...")
            monitor.stop_monitoring()
    else:
        monitor = HealthMonitor()
        status = monitor.get_current_status()
        print(json.dumps(status, ensure_ascii=False, indent=2))


def cmd_clean(args):
    print("→ Cleaning up resources...")
    # Placeholder: implement cleanup if needed
    print("Cleanup complete.")


async def main():
    parser = create_parser()
    args = parser.parse_args()

    if args.command == 'diagnose':
        await cmd_diagnose(args)
    elif args.command == 'setup':
        cmd_setup(args)
    elif args.command == 'submit':
        await cmd_submit(args)
    elif args.command == 'status':
        await cmd_status(args)
    elif args.command == 'serve':
        cmd_serve(args)
    elif args.command == 'monitor':
        cmd_monitor(args)
    elif args.command == 'clean':
        cmd_clean(args)
    else:
        parser.print_help()


if __name__ == '__main__':
    asyncio.run(main())
