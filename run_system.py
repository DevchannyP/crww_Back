#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
System Startup Script
전체 시스템 시작 스크립트
"""

import os
import sys
import time
import subprocess
import threading
from pathlib import Path

# 프로젝트 루트 설정
PROJECT_ROOT = Path(__file__).parent
sys.path.insert(0, str(PROJECT_ROOT))

def run_tts_service():
    """TTS 서비스 시작"""
    print("🎤 Starting TTS Service...")
    
    tts_dir = PROJECT_ROOT / "tools" / "tts"
    
    try:
        os.chdir(tts_dir)
        subprocess.run([
            sys.executable, "app_tts.py"
        ], check=True)
    except Exception as e:
        print(f"❌ Failed to start TTS service: {e}")

def run_orchestrator():
    """오케스트레이터 시작"""
    print("🎯 Starting Orchestrator...")
    
    orchestrator_dir = PROJECT_ROOT / "orchestrator"
    
    try:
        os.chdir(orchestrator_dir)
        subprocess.run([
            sys.executable, "cli.py", "serve", "--host", "0.0.0.0", "--port", "8100"
        ], check=True)
    except Exception as e:
        print(f"❌ Failed to start orchestrator: {e}")

def run_java_backend():
    """Java 백엔드 시작"""
    print("☕ Starting Java Backend...")
    
    backend_dir = PROJECT_ROOT / "backend"
    
    try:
        os.chdir(backend_dir)
        if os.name == 'nt':  # Windows
            subprocess.run([
                "gradlew.bat", "bootRun"
            ], check=True)
        else:  # Unix-like
            subprocess.run([
                "./gradlew", "bootRun"
            ], check=True)
    except Exception as e:
        print(f"❌ Failed to start Java backend: {e}")

def check_system():
    """시스템 상태 확인"""
    print("🔍 Running system diagnostics...")
    
    try:
        # 진단 실행
        result = subprocess.run([
            sys.executable, "orchestrator/cli.py", "diagnose"
        ], capture_output=True, text=True, cwd=PROJECT_ROOT)
        
        if result.returncode == 0:
            print("✅ System diagnostics passed")
            return True
        else:
            print("⚠️ System diagnostics found issues:")
            print(result.stdout)
            return False
            
    except Exception as e:
        print(f"❌ Failed to run diagnostics: {e}")
        return False

def main():
    """메인 실행 함수"""
    print("🚀 Starting Reddit TTS Video Automation System")
    print("="*60)
    
    # 1. 시스템 진단
    if not check_system():
        print("❌ System check failed. Please fix issues before starting.")
        response = input("Continue anyway? (y/N): ")
        if response.lower() != 'y':
            return
    
    # 2. 서비스들을 별도 스레드에서 시작
    services = []
    
    # TTS 서비스
    tts_thread = threading.Thread(target=run_tts_service, daemon=True)
    services.append(("TTS Service", tts_thread))
    
    # 오케스트레이터
    orchestrator_thread = threading.Thread(target=run_orchestrator, daemon=True)
    services.append(("Orchestrator", orchestrator_thread))
    
    # Java 백엔드 (선택사항)
    java_available = (PROJECT_ROOT / "backend" / "gradlew.bat").exists() or \
                     (PROJECT_ROOT / "backend" / "gradlew").exists()
    
    if java_available:
        java_thread = threading.Thread(target=run_java_backend, daemon=True)
        services.append(("Java Backend", java_thread))
    else:
        print("⚠️ Java backend not found, skipping...")
    
    # 서비스 시작
    for name, thread in services:
        print(f"🔄 Starting {name}...")
        thread.start()
        time.sleep(2)  # 각 서비스 간 대기
    
    print("\n🎉 All services started!")
    print("="*60)
    print("📋 Service URLs:")
    print("  • TTS Service: http://localhost:8099")
    print("  • Orchestrator: http://localhost:8100")
    if java_available:
        print("  • Java Backend: http://localhost:8080")
    print("  • API Docs: http://localhost:8100/docs")
    print("="*60)
    
    try:
        print("✨ System running. Press Ctrl+C to stop...")
        while True:
            time.sleep(1)
    except KeyboardInterrupt:
        print("\n🛑 Shutting down...")
    
    print("👋 Goodbye!")

if __name__ == "__main__":
    main()