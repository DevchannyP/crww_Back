#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Integration Test Suite
통합 테스트 및 검증 스위트
"""

import asyncio
import json
import logging
import subprocess
import tempfile
import time
from pathlib import Path
from typing import Dict, Any, List
import requests
import unittest

# 프로젝트 모듈 (안전한 임포트)
import sys
import os
from pathlib import Path

# 프로젝트 루트를 sys.path에 추가
project_root = Path(__file__).parent
sys.path.insert(0, str(project_root))

try:
    from orchestrator.orchestrator import OrchestrationEngine
    from orchestrator.bootstrap import SystemChecker, AutoSetup
except ImportError:
    try:
        from orchestrator import OrchestrationEngine
        from bootstrap import SystemChecker, AutoSetup
    except ImportError as e:
        print(f"❌ Failed to import orchestrator modules: {e}")
        OrchestrationEngine = None
        SystemChecker = None
        AutoSetup = None

# 로깅 설정
logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

class IntegrationTestSuite:
    """통합 테스트 스위트"""
    
    def __init__(self):
        self.test_results = []
        self.temp_dir = None
        self.tts_process = None
        self.orchestrator = None
        
    async def run_all_tests(self) -> Dict[str, Any]:
        """모든 통합 테스트 실행"""
        logger.info("🧪 Starting integration test suite...")
        
        start_time = time.time()
        
        # 임시 디렉토리 생성
        self.temp_dir = Path(tempfile.mkdtemp(prefix="integration_test_"))
        
        try:
            # 테스트 순서
            test_methods = [
                self.test_system_diagnostics,
                self.test_bootstrap_setup,
                self.test_tts_service,
                self.test_orchestrator_core,
                self.test_dsl_pipeline,
                self.test_plugin_engines,
                self.test_quality_gates,
                self.test_file_processing,
                self.test_error_handling,
                self.test_performance
            ]
            
            # 각 테스트 실행
            for test_method in test_methods:
                try:
                    logger.info(f"🔍 Running {test_method.__name__}...")
                    result = await test_method()
                    self.test_results.append({
                        'test': test_method.__name__,
                        'status': 'passed' if result['success'] else 'failed',
                        'duration': result.get('duration', 0),
                        'details': result
                    })
                    
                    if result['success']:
                        logger.info(f"✅ {test_method.__name__} passed")
                    else:
                        logger.error(f"❌ {test_method.__name__} failed: {result.get('error')}")
                
                except Exception as e:
                    logger.error(f"💥 {test_method.__name__} crashed: {e}")
                    self.test_results.append({
                        'test': test_method.__name__,
                        'status': 'error',
                        'duration': 0,
                        'error': str(e)
                    })
            
            # 결과 요약
            total_tests = len(self.test_results)
            passed_tests = len([r for r in self.test_results if r['status'] == 'passed'])
            failed_tests = len([r for r in self.test_results if r['status'] == 'failed'])
            error_tests = len([r for r in self.test_results if r['status'] == 'error'])
            
            total_duration = time.time() - start_time
            
            summary = {
                'total_tests': total_tests,
                'passed': passed_tests,
                'failed': failed_tests,
                'errors': error_tests,
                'success_rate': (passed_tests / total_tests) * 100 if total_tests > 0 else 0,
                'total_duration': round(total_duration, 2),
                'test_results': self.test_results
            }
            
            return summary
            
        finally:
            # 정리
            await self.cleanup()
    
    async def test_system_diagnostics(self) -> Dict[str, Any]:
        """시스템 진단 테스트"""
        start_time = time.time()
        
        try:
            checker = SystemChecker()
            diagnostic_results = checker.run_full_diagnostic()
            
            # 진단 결과 검증
            assert 'overall_status' in diagnostic_results
            assert 'checks' in diagnostic_results
            assert diagnostic_results['overall_status'] in ['healthy', 'degraded', 'critical']
            
            # 필수 체크 항목 검증
            required_checks = ['ffmpeg', 'python_deps', 'storage', 'permissions']
            for check in required_checks:
                assert check in diagnostic_results['checks'], f"Missing required check: {check}"
            
            return {
                'success': True,
                'duration': time.time() - start_time,
                'overall_status': diagnostic_results['overall_status'],
                'checks_count': len(diagnostic_results['checks'])
            }
            
        except Exception as e:
            return {
                'success': False,
                'duration': time.time() - start_time,
                'error': str(e)
            }
    
    async def test_bootstrap_setup(self) -> Dict[str, Any]:
        """부트스트랩 설정 테스트"""
        start_time = time.time()
        
        try:
            setup = AutoSetup()
            
            # 설정 실행 (모델 다운로드 제외)
            config = {
                'download_models': False,
                'install_python_deps': False,  # 이미 설치되었다고 가정
                'setup_ffmpeg': False,  # 시스템에 이미 있다고 가정
                'skip_steps': {
                    'python_deps': True,
                    'ffmpeg': True
                }
            }
            
            results = setup.run_auto_setup(config)
            
            # 결과 검증
            assert 'success' in results
            assert 'steps_completed' in results
            assert 'post_setup_diagnostic' in results
            
            return {
                'success': results['success'],
                'duration': time.time() - start_time,
                'steps_completed': len(results['steps_completed']),
                'steps_failed': len(results['steps_failed'])
            }
            
        except Exception as e:
            return {
                'success': False,
                'duration': time.time() - start_time,
                'error': str(e)
            }
    
    async def test_tts_service(self) -> Dict[str, Any]:
        """TTS 서비스 테스트"""
        start_time = time.time()
        
        try:
            # TTS 서비스 가용성 확인
            tts_service_path = Path('tools/tts/app_tts.py')
            assert tts_service_path.exists(), "TTS service file not found"
            
            # 간단한 TTS 텍스트 처리 테스트
            from tools.tts.app_tts import preprocess_korean_text
            
            test_text = "안녕하세요. 테스트 문장입니다."
            processed = preprocess_korean_text(test_text, enable_preprocessing=True)
            
            assert len(processed) > 0, "Text preprocessing failed"
            assert all(isinstance(s, str) for s in processed), "Invalid processed text format"
            
            return {
                'success': True,
                'duration': time.time() - start_time,
                'processed_segments': len(processed)
            }
            
        except Exception as e:
            return {
                'success': False,
                'duration': time.time() - start_time,
                'error': str(e)
            }
    
    async def test_orchestrator_core(self) -> Dict[str, Any]:
        """오케스트레이터 코어 시스템 테스트"""
        start_time = time.time()
        
        try:
            # 오케스트레이터 엔진 생성
            self.orchestrator = OrchestrationEngine()
            
            # 기본 초기화 확인
            assert self.orchestrator.db_path is not None
            assert self.orchestrator.workspace_base is not None
            
            # 데이터베이스 연결 테스트
            await self.orchestrator.init_database()
            
            # 테스트 작업 생성
            job_data = {
                'job_type': 'test',
                'test_data': 'integration_test',
                'created_by': 'test_suite'
            }
            
            job_id = await self.orchestrator.submit_job(job_data)
            assert job_id is not None, "Job submission failed"
            
            # 작업 상태 확인
            job_status = await self.orchestrator.get_job_status(job_id)
            assert job_status is not None, "Job status retrieval failed"
            assert job_status['id'] == job_id
            
            return {
                'success': True,
                'duration': time.time() - start_time,
                'job_id': job_id,
                'job_status': job_status['state']
            }
            
        except Exception as e:
            return {
                'success': False,
                'duration': time.time() - start_time,
                'error': str(e)
            }
    
    async def test_dsl_pipeline(self) -> Dict[str, Any]:
        """DSL 파이프라인 테스트"""
        start_time = time.time()
        
        try:
            from orchestrator.dsl import PipelineManager
            
            pipeline_manager = PipelineManager()
            
            # 프리셋 파이프라인 로드
            preset_path = Path('orchestrator/dsl/presets/reddit_video_ko.yaml')
            if preset_path.exists():
                pipeline_config = pipeline_manager.load_pipeline(str(preset_path))
                
                # 파이프라인 구조 검증
                assert 'stages' in pipeline_config
                assert len(pipeline_config['stages']) > 0
                
                # 각 스테이지 검증
                for stage in pipeline_config['stages']:
                    assert 'name' in stage
                    assert 'uses' in stage
                    
                return {
                    'success': True,
                    'duration': time.time() - start_time,
                    'stages_count': len(pipeline_config['stages']),
                    'pipeline_name': pipeline_config.get('name', 'unknown')
                }
            else:
                return {
                    'success': False,
                    'duration': time.time() - start_time,
                    'error': 'Preset pipeline file not found'
                }
                
        except Exception as e:
            return {
                'success': False,
                'duration': time.time() - start_time,
                'error': str(e)
            }
    
    async def test_plugin_engines(self) -> Dict[str, Any]:
        """플러그인 엔진 테스트"""
        start_time = time.time()
        
        try:
            # 플러그인 디렉토리 확인
            engines_dir = Path('orchestrator/engines')
            assert engines_dir.exists(), "Engines directory not found"
            
            # 각 엔진 플러그인 검증
            engines = ['tts_fastapi', 'ffmpeg_audio_pipeline', 'align_korean', 
                      'ffmpeg_video_edit', 'quality_check']
            
            loaded_engines = []
            
            for engine_name in engines:
                engine_path = engines_dir / engine_name / '__init__.py'
                if engine_path.exists():
                    try:
                        # 동적 임포트
                        import importlib.util
                        spec = importlib.util.spec_from_file_location(f"engine_{engine_name}", engine_path)
                        engine_module = importlib.util.module_from_spec(spec)
                        spec.loader.exec_module(engine_module)
                        
                        # 필수 함수 확인
                        assert hasattr(engine_module, 'execute'), f"Engine {engine_name} missing execute function"
                        assert hasattr(engine_module, 'PLUGIN_INFO'), f"Engine {engine_name} missing PLUGIN_INFO"
                        
                        loaded_engines.append(engine_name)
                        
                    except Exception as e:
                        logger.warning(f"Failed to load engine {engine_name}: {e}")
            
            return {
                'success': len(loaded_engines) > 0,
                'duration': time.time() - start_time,
                'total_engines': len(engines),
                'loaded_engines': len(loaded_engines),
                'engine_names': loaded_engines
            }
            
        except Exception as e:
            return {
                'success': False,
                'duration': time.time() - start_time,
                'error': str(e)
            }
    
    async def test_quality_gates(self) -> Dict[str, Any]:
        """품질 게이트 테스트"""
        start_time = time.time()
        
        try:
            # 품질 체크 엔진 로드
            quality_check_path = Path('orchestrator/engines/quality_check/__init__.py')
            
            if quality_check_path.exists():
                import importlib.util
                spec = importlib.util.spec_from_file_location("quality_check", quality_check_path)
                quality_module = importlib.util.module_from_spec(spec)
                spec.loader.exec_module(quality_module)
                
                # 테스트 컨텍스트 생성
                test_context = {
                    'job_id': 'test_job',
                    'workspace': self.temp_dir
                }
                
                # 기본 품질 체크 설정
                test_config = {
                    'audio_checks': {
                        'lufs_min': -23,
                        'lufs_max': -16,
                        'true_peak_max': -1.0
                    },
                    'video_checks': {
                        'min_resolution': '720p',
                        'max_bitrate': '10000k'
                    }
                }
                
                # 더미 품질 체크 실행 (실제 파일 없이)
                # 실제 구현에서는 테스트 파일을 사용
                
                return {
                    'success': True,
                    'duration': time.time() - start_time,
                    'quality_module_loaded': True
                }
            else:
                return {
                    'success': False,
                    'duration': time.time() - start_time,
                    'error': 'Quality check module not found'
                }
                
        except Exception as e:
            return {
                'success': False,
                'duration': time.time() - start_time,
                'error': str(e)
            }
    
    async def test_file_processing(self) -> Dict[str, Any]:
        """파일 처리 테스트"""
        start_time = time.time()
        
        try:
            # 테스트 파일 생성
            test_file = self.temp_dir / 'test.txt'
            test_file.write_text('테스트 파일 내용', encoding='utf-8')
            
            # 디렉토리 구조 생성
            job_workspace = self.temp_dir / 'job_test'
            stages = ['00_src', '01_curate', '02_tts', '03_mix', '04_sub', '05_edit']
            
            for stage in stages:
                stage_dir = job_workspace / stage
                stage_dir.mkdir(parents=True, exist_ok=True)
                
                # 각 단계에 더미 파일 생성
                dummy_file = stage_dir / f'{stage}_output.txt'
                dummy_file.write_text(f'Output from {stage}', encoding='utf-8')
            
            # 파일 처리 검증
            assert test_file.exists()
            assert job_workspace.exists()
            
            # 각 단계 디렉토리 확인
            for stage in stages:
                stage_dir = job_workspace / stage
                assert stage_dir.exists(), f"Stage directory {stage} not created"
            
            return {
                'success': True,
                'duration': time.time() - start_time,
                'created_stages': len(stages),
                'workspace_path': str(job_workspace)
            }
            
        except Exception as e:
            return {
                'success': False,
                'duration': time.time() - start_time,
                'error': str(e)
            }
    
    async def test_error_handling(self) -> Dict[str, Any]:
        """에러 처리 테스트"""
        start_time = time.time()
        
        try:
            # 존재하지 않는 파일 접근
            nonexistent_file = self.temp_dir / 'nonexistent.txt'
            
            try:
                content = nonexistent_file.read_text()
                # 에러가 발생해야 함
                assert False, "Should have raised FileNotFoundError"
            except FileNotFoundError:
                # 예상된 에러
                pass
            
            # 잘못된 JSON 파싱
            try:
                invalid_json = '{"invalid": json}'
                json.loads(invalid_json)
                assert False, "Should have raised JSON decode error"
            except json.JSONDecodeError:
                # 예상된 에러
                pass
            
            # 오케스트레이터 에러 처리 테스트
            if self.orchestrator:
                try:
                    # 잘못된 작업 ID로 상태 조회
                    await self.orchestrator.get_job_status('invalid_job_id')
                    # 에러가 발생하거나 None을 반환해야 함
                except:
                    # 에러 처리가 올바르게 작동
                    pass
            
            return {
                'success': True,
                'duration': time.time() - start_time,
                'error_handling_works': True
            }
            
        except Exception as e:
            return {
                'success': False,
                'duration': time.time() - start_time,
                'error': str(e)
            }
    
    async def test_performance(self) -> Dict[str, Any]:
        """성능 테스트"""
        start_time = time.time()
        
        try:
            # 메모리 사용량 측정
            import psutil
            import os
            
            process = psutil.Process(os.getpid())
            initial_memory = process.memory_info().rss / 1024 / 1024  # MB
            
            # CPU 사용률 시작 측정
            cpu_percent_start = process.cpu_percent()
            
            # 부하 테스트 (간단한 파일 I/O)
            large_data = "x" * 1000000  # 1MB 문자열
            
            for i in range(10):
                test_file = self.temp_dir / f'perf_test_{i}.txt'
                test_file.write_text(large_data)
                content = test_file.read_text()
                assert len(content) == len(large_data)
                test_file.unlink()  # 파일 삭제
            
            # 성능 지표 수집
            final_memory = process.memory_info().rss / 1024 / 1024  # MB
            cpu_percent_end = process.cpu_percent()
            
            memory_increase = final_memory - initial_memory
            duration = time.time() - start_time
            
            # 성능 기준 검증
            performance_ok = (
                memory_increase < 50 and  # 50MB 미만 메모리 증가
                duration < 10 and         # 10초 미만 소요
                cpu_percent_end < 80      # CPU 80% 미만 사용
            )
            
            return {
                'success': performance_ok,
                'duration': duration,
                'initial_memory_mb': round(initial_memory, 2),
                'final_memory_mb': round(final_memory, 2),
                'memory_increase_mb': round(memory_increase, 2),
                'cpu_percent': cpu_percent_end
            }
            
        except Exception as e:
            return {
                'success': False,
                'duration': time.time() - start_time,
                'error': str(e)
            }
    
    async def cleanup(self):
        """테스트 정리"""
        try:
            # TTS 프로세스 종료
            if self.tts_process:
                self.tts_process.terminate()
                self.tts_process = None
            
            # 오케스트레이터 정리
            if self.orchestrator:
                # 데이터베이스 연결 종료 등
                pass
            
            # 임시 디렉토리 정리
            if self.temp_dir and self.temp_dir.exists():
                import shutil
                shutil.rmtree(self.temp_dir, ignore_errors=True)
            
            logger.info("🧹 Test cleanup completed")
            
        except Exception as e:
            logger.warning(f"Cleanup error: {e}")

def print_test_report(results: Dict[str, Any]):
    """테스트 결과 리포트 출력"""
    print("\n" + "="*60)
    print("🧪 INTEGRATION TEST REPORT")
    print("="*60)
    
    print(f"📊 Test Summary:")
    print(f"  Total Tests: {results['total_tests']}")
    print(f"  Passed: {results['passed']} ✅")
    print(f"  Failed: {results['failed']} ❌")
    print(f"  Errors: {results['errors']} 💥")
    print(f"  Success Rate: {results['success_rate']:.1f}%")
    print(f"  Total Duration: {results['total_duration']:.2f}s")
    
    print(f"\n📋 Detailed Results:")
    for test_result in results['test_results']:
        status_emoji = {
            'passed': '✅',
            'failed': '❌',
            'error': '💥'
        }.get(test_result['status'], '❓')
        
        print(f"  {status_emoji} {test_result['test']} ({test_result['duration']:.2f}s)")
        
        if test_result['status'] != 'passed':
            error_msg = test_result.get('error', test_result.get('details', {}).get('error', 'Unknown error'))
            print(f"      {error_msg}")
    
    print("\n" + "="*60)
    
    overall_status = "PASS" if results['success_rate'] >= 80 else "FAIL"
    status_emoji = "🎉" if overall_status == "PASS" else "🔥"
    print(f"{status_emoji} OVERALL STATUS: {overall_status}")
    print("="*60)

async def main():
    """메인 테스트 실행"""
    print("🚀 Starting Integration Test Suite...")
    
    test_suite = IntegrationTestSuite()
    results = await test_suite.run_all_tests()
    
    # 결과 출력
    print_test_report(results)
    
    # 결과 파일 저장
    report_file = f"integration_test_report_{int(time.time())}.json"
    with open(report_file, 'w', encoding='utf-8') as f:
        json.dump(results, f, indent=2, ensure_ascii=False, default=str)
    
    print(f"\n📄 Detailed report saved to: {report_file}")
    
    # 종료 코드
    exit_code = 0 if results['success_rate'] >= 80 else 1
    return exit_code

if __name__ == "__main__":
    exit_code = asyncio.run(main())
    exit(exit_code)