#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Korean TTS System Test Script
Tests the complete TTS pipeline with various scenarios
"""

import requests
import json
import time
import os
from pathlib import Path

TTS_URL = "http://localhost:8099"

def test_service_health():
    """Test if the TTS service is running"""
    print("🔍 Testing service health...")
    try:
        response = requests.get(f"{TTS_URL}/")
        if response.status_code == 200:
            data = response.json()
            print(f"✅ Service is running: {data['status']}")
            print(f"📊 Cache size: {data['cache_size']} MB")
            print(f"🎭 Available engines: {', '.join(data['engines'].keys())}")
            return True
        else:
            print(f"❌ Service health check failed: {response.status_code}")
            return False
    except requests.exceptions.ConnectionError:
        print("❌ Cannot connect to TTS service. Is it running?")
        return False

def test_melo_tts():
    """Test MeloTTS synthesis"""
    print("\n🎙️ Testing MeloTTS synthesis...")
    
    payload = {
        "session_id": "test_melo",
        "text": "안녕하세요! 이것은 멜로 TTS 테스트입니다. 한국어 발음이 자연스러운지 확인해보세요.",
        "engine": "melo",
        "voice": "ko_standard_f",
        "speed": 1.0,
        "pitch": 0.0,
        "normalize_lufs": -16,
        "enable_preprocessing": True
    }
    
    try:
        start_time = time.time()
        response = requests.post(f"{TTS_URL}/synthesize", json=payload, timeout=60)
        end_time = time.time()
        
        if response.status_code == 200:
            data = response.json()
            if data['ok']:
                processing_time = data.get('processing_time_ms', 0)
                print(f"✅ MeloTTS synthesis successful!")
                print(f"📁 Output: {data['path']}")
                print(f"⏱️ Processing time: {processing_time}ms")
                print(f"🌐 Total time: {(end_time - start_time)*1000:.0f}ms")
                
                # Check if file exists
                if os.path.exists(data['path']):
                    file_size = os.path.getsize(data['path'])
                    print(f"📄 File size: {file_size} bytes")
                else:
                    print("⚠️ Output file not found")
                
                return data['path']
            else:
                print(f"❌ MeloTTS synthesis failed: {data.get('error')}")
        else:
            print(f"❌ HTTP error {response.status_code}: {response.text}")
    except Exception as e:
        print(f"❌ MeloTTS test error: {e}")
    
    return None

def test_openvoice_tts():
    """Test OpenVoice V2 synthesis"""
    print("\n🎭 Testing OpenVoice V2 synthesis...")
    
    payload = {
        "session_id": "test_openvoice", 
        "text": "반갑습니다! 저는 오픈보이스 V2로 만들어진 음성입니다. 감정 표현이 가능한 고품질 한국어 TTS입니다.",
        "engine": "openvoice",
        "voice": "k-female-a",
        "style": "calm",
        "speed": 1.0,
        "pitch": 0.0,
        "normalize_lufs": -16,
        "enable_preprocessing": True,
        "seed": 42
    }
    
    try:
        start_time = time.time()
        response = requests.post(f"{TTS_URL}/synthesize", json=payload, timeout=60)
        end_time = time.time()
        
        if response.status_code == 200:
            data = response.json()
            if data['ok']:
                processing_time = data.get('processing_time_ms', 0)
                print(f"✅ OpenVoice V2 synthesis successful!")
                print(f"📁 Output: {data['path']}")
                print(f"⏱️ Processing time: {processing_time}ms")
                print(f"🌐 Total time: {(end_time - start_time)*1000:.0f}ms")
                
                # Check if file exists
                if os.path.exists(data['path']):
                    file_size = os.path.getsize(data['path'])
                    print(f"📄 File size: {file_size} bytes")
                else:
                    print("⚠️ Output file not found")
                
                return data['path']
            else:
                print(f"❌ OpenVoice V2 synthesis failed: {data.get('error')}")
        else:
            print(f"❌ HTTP error {response.status_code}: {response.text}")
    except Exception as e:
        print(f"❌ OpenVoice V2 test error: {e}")
    
    return None

def test_korean_preprocessing():
    """Test Korean text preprocessing"""
    print("\n🇰🇷 Testing Korean preprocessing...")
    
    # Test with numbers, punctuation, and complex text
    test_text = """
    안녕하세요! 2025년 9월 2일 오늘은 정말 좋은 날씨입니다. 
    온도는 25.5도이고, 습도는 60%입니다. 
    1,234,567원의 상금을 받았다고 하네요... 정말 대단하죠?
    GPU, CPU, RAM 등의 하드웨어 성능도 체크해보세요.
    """
    
    payload = {
        "session_id": "test_korean_preprocessing",
        "text": test_text,
        "engine": "melo", 
        "voice": "ko_standard_f",
        "speed": 1.0,
        "pitch": 0.0,
        "normalize_lufs": -16,
        "enable_preprocessing": True
    }
    
    try:
        response = requests.post(f"{TTS_URL}/synthesize", json=payload, timeout=90)
        
        if response.status_code == 200:
            data = response.json()
            if data['ok']:
                print(f"✅ Korean preprocessing test successful!")
                meta = data.get('meta', {})
                segments_count = meta.get('segments_count', 0)
                print(f"📝 Text segments: {segments_count}")
                print(f"📁 Output: {data['path']}")
                return True
            else:
                print(f"❌ Korean preprocessing test failed: {data.get('error')}")
        else:
            print(f"❌ HTTP error {response.status_code}: {response.text}")
    except Exception as e:
        print(f"❌ Korean preprocessing test error: {e}")
    
    return False

def test_cache_functionality():
    """Test caching functionality"""
    print("\n💾 Testing cache functionality...")
    
    test_text = "이것은 캐시 테스트용 텍스트입니다."
    
    payload = {
        "session_id": "cache_test",
        "text": test_text,
        "engine": "melo",
        "voice": "ko_standard_f",
        "speed": 1.0,
        "pitch": 0.0,
        "normalize_lufs": -16
    }
    
    # First request
    print("  📤 First request (cache miss)...")
    start1 = time.time()
    response1 = requests.post(f"{TTS_URL}/synthesize", json=payload, timeout=60)
    end1 = time.time()
    time1 = (end1 - start1) * 1000
    
    # Second request (should be cached)
    print("  📤 Second request (cache hit)...")  
    start2 = time.time()
    response2 = requests.post(f"{TTS_URL}/synthesize", json=payload, timeout=60)
    end2 = time.time()
    time2 = (end2 - start2) * 1000
    
    if response1.status_code == 200 and response2.status_code == 200:
        data1 = response1.json()
        data2 = response2.json()
        
        if data1['ok'] and data2['ok']:
            print(f"✅ Cache test successful!")
            print(f"⏱️ First request: {time1:.0f}ms")
            print(f"⏱️ Second request: {time2:.0f}ms")
            print(f"🚀 Speed improvement: {((time1 - time2) / time1 * 100):.1f}%")
            return True
    
    print("❌ Cache test failed")
    return False

def test_batch_processing():
    """Test batch processing endpoint"""
    print("\n🔄 Testing batch processing...")
    
    texts = [
        "첫 번째 배치 텍스트입니다.",
        "두 번째 배치 텍스트입니다.", 
        "세 번째 배치 텍스트입니다."
    ]
    
    requests_list = []
    for i, text in enumerate(texts):
        requests_list.append({
            "session_id": f"batch_test_{i}",
            "text": text,
            "engine": "melo",
            "voice": "ko_standard_f",
            "speed": 1.0,
            "pitch": 0.0,
            "normalize_lufs": -16
        })
    
    try:
        start_time = time.time()
        response = requests.post(f"{TTS_URL}/batch_synthesize", 
                               json=requests_list, timeout=180)
        end_time = time.time()
        
        if response.status_code == 200:
            data = response.json()
            results = data.get('results', [])
            successful = sum(1 for r in results if r.get('ok', False))
            
            print(f"✅ Batch processing completed!")
            print(f"📊 Success rate: {successful}/{len(texts)}")
            print(f"⏱️ Total time: {(end_time - start_time)*1000:.0f}ms")
            print(f"⚡ Avg per text: {(end_time - start_time)*1000/len(texts):.0f}ms")
            
            return successful == len(texts)
        else:
            print(f"❌ Batch processing failed: {response.status_code}")
    except Exception as e:
        print(f"❌ Batch processing error: {e}")
    
    return False

def run_all_tests():
    """Run all TTS system tests"""
    print("🚀 Starting Korean TTS System Tests")
    print("=" * 50)
    
    test_results = []
    
    # Health check first
    if not test_service_health():
        print("\n❌ Service not available. Please start the TTS service first:")
        print("   Windows: tools\\tts\\start_tts_service.bat")
        print("   Linux/Mac: tools/tts/start_tts_service.sh")
        return
    
    # Run all tests
    tests = [
        ("MeloTTS Synthesis", test_melo_tts),
        ("OpenVoice V2 Synthesis", test_openvoice_tts),
        ("Korean Preprocessing", test_korean_preprocessing),
        ("Cache Functionality", test_cache_functionality),
        ("Batch Processing", test_batch_processing)
    ]
    
    for test_name, test_func in tests:
        try:
            result = test_func()
            test_results.append((test_name, bool(result)))
        except Exception as e:
            print(f"❌ {test_name} crashed: {e}")
            test_results.append((test_name, False))
    
    # Summary
    print("\n" + "=" * 50)
    print("📊 Test Results Summary:")
    print("=" * 50)
    
    passed = 0
    for test_name, success in test_results:
        status = "✅ PASS" if success else "❌ FAIL"
        print(f"{status} {test_name}")
        if success:
            passed += 1
    
    print(f"\nOverall: {passed}/{len(test_results)} tests passed")
    
    if passed == len(test_results):
        print("🎉 All tests passed! TTS system is ready for production.")
    else:
        print("⚠️ Some tests failed. Check the logs above for details.")

if __name__ == "__main__":
    run_all_tests()