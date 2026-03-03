#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Quick System Test
빠른 시스템 테스트 스크립트
"""

import sys
import os
import json
from pathlib import Path

# 프로젝트 루트 설정
PROJECT_ROOT = Path(__file__).parent
sys.path.insert(0, str(PROJECT_ROOT))

def test_basic_imports():
    """기본 임포트 테스트"""
    print("🧪 Testing basic imports...")
    
    try:
        # 오케스트레이터
        from orchestrator.orchestrator import OrchestrationEngine
        print("  ✅ OrchestrationEngine import OK")
        
        # 부트스트랩
        from orchestrator.bootstrap import SystemChecker
        print("  ✅ SystemChecker import OK")
        
        # TTS 서비스
        from tools.tts.app_tts import preprocess_korean_text
        print("  ✅ TTS app import OK")
        
        return True
        
    except ImportError as e:
        print(f"  ❌ Import failed: {e}")
        return False

def test_directory_structure():
    """디렉토리 구조 테스트"""
    print("📁 Testing directory structure...")
    
    required_dirs = [
        "orchestrator",
        "orchestrator/engines",
        "orchestrator/dsl",
        "orchestrator/bootstrap",
        "tools/tts",
        "backend/src/main/java"
    ]
    
    all_exist = True
    for dir_path in required_dirs:
        full_path = PROJECT_ROOT / dir_path
        if full_path.exists():
            print(f"  ✅ {dir_path}")
        else:
            print(f"  ❌ {dir_path} missing")
            all_exist = False
    
    return all_exist

def test_configuration_files():
    """설정 파일 테스트"""
    print("⚙️ Testing configuration files...")
    
    config_files = [
        "orchestrator/dsl/presets/reddit_video_ko.yaml",
        "orchestrator/dsl/pipeline.schema.json",
        "requirements.txt"
    ]
    
    all_exist = True
    for config_file in config_files:
        full_path = PROJECT_ROOT / config_file
        if full_path.exists():
            print(f"  ✅ {config_file}")
        else:
            print(f"  ❌ {config_file} missing")
            all_exist = False
    
    return all_exist

def test_plugin_engines():
    """플러그인 엔진 테스트"""
    print("🔌 Testing plugin engines...")
    
    engines_dir = PROJECT_ROOT / "orchestrator" / "engines"
    if not engines_dir.exists():
        print("  ❌ Engines directory missing")
        return False
    
    required_engines = [
        "tts_fastapi",
        "ffmpeg_audio_pipeline", 
        "align_korean",
        "ffmpeg_video_edit",
        "quality_check"
    ]
    
    all_exist = True
    for engine in required_engines:
        engine_init = engines_dir / engine / "__init__.py"
        if engine_init.exists():
            print(f"  ✅ {engine}")
            
            # 플러그인 정보 확인
            try:
                import importlib.util
                spec = importlib.util.spec_from_file_location(f"engine_{engine}", engine_init)
                engine_module = importlib.util.module_from_spec(spec)
                spec.loader.exec_module(engine_module)
                
                if hasattr(engine_module, 'PLUGIN_INFO'):
                    info = engine_module.PLUGIN_INFO
                    print(f"    • {info.get('name', 'Unknown')} v{info.get('version', '1.0')}")
                
            except Exception as e:
                print(f"    ⚠️ Plugin load error: {e}")
                
        else:
            print(f"  ❌ {engine}")
            all_exist = False
    
    return all_exist

def test_korean_text_processing():
    """한국어 텍스트 처리 테스트"""
    print("🇰🇷 Testing Korean text processing...")
    
    try:
        from tools.tts.app_tts import preprocess_korean_text
        
        test_text = "안녕하세요. 테스트 문장입니다. 한국어 처리가 잘 되는지 확인합니다."
        
        # KSS 사용
        result_kss = preprocess_korean_text(test_text, enable_preprocessing=True)
        print(f"  ✅ With preprocessing: {len(result_kss)} segments")
        
        # KSS 미사용
        result_simple = preprocess_korean_text(test_text, enable_preprocessing=False)
        print(f"  ✅ Without preprocessing: {len(result_simple)} segments")
        
        return True
        
    except Exception as e:
        print(f"  ❌ Korean processing failed: {e}")
        return False

def test_system_diagnostics():
    """시스템 진단 테스트"""
    print("🔍 Testing system diagnostics...")
    
    try:
        from orchestrator.bootstrap import SystemChecker
        
        checker = SystemChecker()
        
        # FFmpeg 확인
        ffmpeg_result = checker._check_ffmpeg_capabilities()
        if ffmpeg_result['status'] == 'ok':
            print("  ✅ FFmpeg capabilities check")
        else:
            print(f"  ⚠️ FFmpeg issues: {ffmpeg_result.get('issues', [])}")
        
        # Python 종속성 확인
        deps_result = checker._check_python_dependencies()
        if deps_result['status'] == 'ok':
            print("  ✅ Python dependencies check")
        else:
            print(f"  ⚠️ Dependency issues: {deps_result.get('issues', [])}")
        
        return True
        
    except Exception as e:
        print(f"  ❌ Diagnostics failed: {e}")
        return False

def main():
    """메인 테스트 함수"""
    print("🚀 Quick System Test")
    print("="*50)
    
    tests = [
        ("Basic Imports", test_basic_imports),
        ("Directory Structure", test_directory_structure), 
        ("Configuration Files", test_configuration_files),
        ("Plugin Engines", test_plugin_engines),
        ("Korean Text Processing", test_korean_text_processing),
        ("System Diagnostics", test_system_diagnostics)
    ]
    
    results = []
    
    for test_name, test_func in tests:
        try:
            result = test_func()
            results.append((test_name, result))
        except Exception as e:
            print(f"💥 {test_name} crashed: {e}")
            results.append((test_name, False))
        
        print()  # 빈 줄
    
    # 결과 요약
    print("📊 Test Results Summary")
    print("="*50)
    
    passed = 0
    total = len(results)
    
    for test_name, result in results:
        status = "✅ PASS" if result else "❌ FAIL"
        print(f"{status} {test_name}")
        if result:
            passed += 1
    
    print("="*50)
    print(f"Total: {passed}/{total} tests passed ({(passed/total)*100:.1f}%)")
    
    if passed == total:
        print("🎉 All tests passed! System ready to use.")
        return 0
    else:
        print("⚠️ Some tests failed. Check the issues above.")
        return 1

if __name__ == "__main__":
    exit_code = main()
    sys.exit(exit_code)