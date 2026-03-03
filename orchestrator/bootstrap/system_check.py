#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
System Bootstrap and Self-Diagnosis
시스템 자가진단 및 부트스트랩 시스템
"""

import os
import subprocess
import logging
import json
from pathlib import Path
from typing import Dict, List, Any, Optional, Tuple
import platform
import shutil
import tempfile
import time

logger = logging.getLogger(__name__)

class SystemChecker:
    """시스템 자가진단 및 부트스트랩 클래스"""
    
    def __init__(self, config_path: Optional[str] = None):
        self.config_path = config_path
        self.system_info = self._get_system_info()
        self.check_results = {}
        
    def run_full_diagnostic(self) -> Dict[str, Any]:
        """전체 시스템 진단 실행"""
        logger.info("Starting full system diagnostic...")
        
        checks = [
            ('ffmpeg', self._check_ffmpeg_capabilities),
            ('gpu', self._check_gpu_acceleration),
            ('python_deps', self._check_python_dependencies),
            ('korean_libs', self._check_korean_libraries),
            ('tts_service', self._check_tts_service),
            ('storage', self._check_storage_requirements),
            ('fonts', self._check_korean_fonts),
            ('models', self._check_ai_models),
            ('permissions', self._check_file_permissions)
        ]
        
        results = {
            'system_info': self.system_info,
            'timestamp': time.time(),
            'checks': {},
            'overall_status': 'unknown',
            'critical_issues': [],
            'warnings': [],
            'recommendations': []
        }
        
        critical_failed = 0
        total_checks = 0
        
        for check_name, check_func in checks:
            try:
                logger.info(f"Running {check_name} check...")
                check_result = check_func()
                results['checks'][check_name] = check_result
                
                if check_result['status'] == 'critical_error':
                    critical_failed += 1
                    results['critical_issues'].extend(check_result.get('issues', []))
                elif check_result['status'] == 'warning':
                    results['warnings'].extend(check_result.get('issues', []))
                
                if check_result.get('recommendations'):
                    results['recommendations'].extend(check_result['recommendations'])
                
                total_checks += 1
                
            except Exception as e:
                logger.error(f"Check {check_name} failed: {e}")
                results['checks'][check_name] = {
                    'status': 'error',
                    'error': str(e)
                }
                critical_failed += 1
                total_checks += 1
        
        # 전체 상태 결정
        if critical_failed == 0:
            results['overall_status'] = 'healthy'
        elif critical_failed < total_checks // 2:
            results['overall_status'] = 'degraded'
        else:
            results['overall_status'] = 'critical'
        
        logger.info(f"Diagnostic complete. Status: {results['overall_status']}")
        return results
    
    def _get_system_info(self) -> Dict[str, Any]:
        """시스템 정보 수집"""
        return {
            'platform': platform.platform(),
            'system': platform.system(),
            'machine': platform.machine(),
            'processor': platform.processor(),
            'python_version': platform.python_version(),
            'cpu_count': os.cpu_count(),
            'working_directory': str(Path.cwd()),
            'environment_vars': {
                k: v for k, v in os.environ.items() 
                if k.startswith(('TTS_', 'FFMPEG_', 'ORCHESTRATOR_'))
            }
        }
    
    def _check_ffmpeg_capabilities(self) -> Dict[str, Any]:
        """FFmpeg 기능 및 코덱 지원 확인"""
        result = {
            'status': 'ok',
            'issues': [],
            'recommendations': [],
            'details': {}
        }
        
        # FFmpeg 기본 가용성 확인
        try:
            ffmpeg_result = subprocess.run(
                ['ffmpeg', '-version'], 
                capture_output=True, text=True, timeout=10
            )
            
            if ffmpeg_result.returncode != 0:
                result['status'] = 'critical_error'
                result['issues'].append('FFmpeg not found or not executable')
                return result
                
            # 버전 정보 추출
            version_line = ffmpeg_result.stdout.split('\n')[0]
            result['details']['version'] = version_line
            
        except (subprocess.TimeoutExpired, FileNotFoundError) as e:
            result['status'] = 'critical_error'
            result['issues'].append(f'FFmpeg check failed: {e}')
            return result
        
        # 코덱 지원 확인
        codecs_to_check = ['h264', 'h264_nvenc', 'h264_amf', 'h264_qsv', 'aac', 'pcm_s16le']
        supported_codecs = []
        
        try:
            codecs_result = subprocess.run(
                ['ffmpeg', '-codecs'], 
                capture_output=True, text=True, timeout=10
            )
            
            codec_output = codecs_result.stdout
            for codec in codecs_to_check:
                if codec in codec_output:
                    supported_codecs.append(codec)
            
            result['details']['supported_codecs'] = supported_codecs
            
            # 하드웨어 인코더 확인
            hw_encoders = [c for c in supported_codecs if '_nvenc' in c or '_amf' in c or '_qsv' in c]
            result['details']['hardware_encoders'] = hw_encoders
            
            if not hw_encoders:
                result['recommendations'].append(
                    'No hardware encoders available. Consider installing GPU drivers for better performance.'
                )
            
        except Exception as e:
            result['issues'].append(f'Codec check failed: {e}')
        
        # 필터 지원 확인
        critical_filters = ['loudnorm', 'sidechaincompress', 'ebur128', 'scale']
        try:
            filters_result = subprocess.run(
                ['ffmpeg', '-filters'], 
                capture_output=True, text=True, timeout=10
            )
            
            filter_output = filters_result.stdout
            supported_filters = []
            
            for filter_name in critical_filters:
                if filter_name in filter_output:
                    supported_filters.append(filter_name)
                else:
                    result['issues'].append(f'Critical filter {filter_name} not supported')
                    result['status'] = 'warning'
            
            result['details']['supported_filters'] = supported_filters
            
        except Exception as e:
            result['issues'].append(f'Filter check failed: {e}')
        
        # 실제 테스트 비디오 생성
        try:
            with tempfile.TemporaryDirectory() as temp_dir:
                test_video = Path(temp_dir) / 'test.mp4'
                
                test_cmd = [
                    'ffmpeg', '-f', 'lavfi', '-i', 'testsrc=duration=1:size=320x240:rate=30',
                    '-f', 'lavfi', '-i', 'sine=frequency=1000:duration=1',
                    '-c:v', 'libx264', '-c:a', 'aac', '-t', '1',
                    str(test_video)
                ]
                
                test_result = subprocess.run(test_cmd, capture_output=True, timeout=30)
                
                if test_result.returncode == 0 and test_video.exists():
                    result['details']['test_encode'] = 'success'
                else:
                    result['issues'].append('FFmpeg test encoding failed')
                    result['status'] = 'warning'
        
        except Exception as e:
            result['issues'].append(f'FFmpeg test failed: {e}')
        
        return result
    
    def _check_gpu_acceleration(self) -> Dict[str, Any]:
        """GPU 가속 지원 확인"""
        result = {
            'status': 'ok',
            'issues': [],
            'recommendations': [],
            'details': {}
        }
        
        gpu_info = []
        
        # NVIDIA GPU 확인
        try:
            nvidia_result = subprocess.run(
                ['nvidia-smi', '--query-gpu=name,driver_version,memory.total', '--format=csv,noheader'],
                capture_output=True, text=True, timeout=10
            )
            
            if nvidia_result.returncode == 0:
                nvidia_gpus = []
                for line in nvidia_result.stdout.strip().split('\n'):
                    if line.strip():
                        parts = line.split(', ')
                        if len(parts) >= 3:
                            nvidia_gpus.append({
                                'vendor': 'NVIDIA',
                                'name': parts[0].strip(),
                                'driver': parts[1].strip(),
                                'memory': parts[2].strip()
                            })
                
                gpu_info.extend(nvidia_gpus)
                result['details']['nvidia_count'] = len(nvidia_gpus)
                
        except (subprocess.TimeoutExpired, FileNotFoundError):
            pass  # NVIDIA 없음
        
        # AMD GPU 확인 (Windows)
        if platform.system() == 'Windows':
            try:
                # WMI를 통한 GPU 정보 (대안적 방법)
                wmic_result = subprocess.run([
                    'wmic', 'path', 'win32_VideoController', 
                    'get', 'name,DriverVersion,AdapterRAM', '/format:csv'
                ], capture_output=True, text=True, timeout=15)
                
                if wmic_result.returncode == 0:
                    lines = wmic_result.stdout.strip().split('\n')[1:]  # 헤더 제외
                    for line in lines:
                        parts = [p.strip() for p in line.split(',')]
                        if len(parts) >= 4 and parts[1]:  # AdapterRAM 존재
                            gpu_info.append({
                                'vendor': 'Unknown',
                                'name': parts[3],  # Name
                                'driver': parts[2],  # DriverVersion
                                'memory': parts[1] if parts[1] != 'NULL' else 'Unknown'  # AdapterRAM
                            })
                
            except Exception:
                pass
        
        result['details']['gpu_devices'] = gpu_info
        
        if not gpu_info:
            result['status'] = 'warning'
            result['recommendations'].append(
                'No GPU acceleration detected. Video processing will use CPU only.'
            )
        else:
            # 하드웨어 인코더 테스트
            hw_encoders = ['h264_nvenc', 'h264_amf', 'h264_qsv']
            working_encoders = []
            
            for encoder in hw_encoders:
                try:
                    test_cmd = [
                        'ffmpeg', '-f', 'lavfi', '-i', 'testsrc=duration=1:size=320x240:rate=30',
                        '-c:v', encoder, '-t', '1', '-f', 'null', '-'
                    ]
                    
                    encoder_result = subprocess.run(test_cmd, capture_output=True, timeout=15)
                    
                    if encoder_result.returncode == 0:
                        working_encoders.append(encoder)
                
                except Exception:
                    continue
            
            result['details']['working_hw_encoders'] = working_encoders
            
            if not working_encoders:
                result['status'] = 'warning'
                result['recommendations'].append(
                    'GPU detected but no hardware encoders working. Check GPU drivers.'
                )
        
        return result
    
    def _check_python_dependencies(self) -> Dict[str, Any]:
        """Python 종속성 확인"""
        result = {
            'status': 'ok',
            'issues': [],
            'recommendations': [],
            'details': {}
        }
        
        critical_packages = {
            'fastapi': '0.68.0',
            'uvicorn': '0.15.0',
            'pydantic': '1.8.0',
            'requests': '2.25.0',
            'pyyaml': '5.4.0',
            'sqlalchemy': '1.4.0',
            'asyncio': None  # 내장 모듈
        }
        
        optional_packages = {
            'kss': '4.0.0',
            'g2pk': '0.1.0',
            'whisper': '1.0.0',
            'torch': '1.9.0'
        }
        
        installed_packages = {}
        missing_critical = []
        missing_optional = []
        
        # 중요 패키지 확인
        for package, min_version in critical_packages.items():
            try:
                if package == 'asyncio':
                    import asyncio
                    installed_packages[package] = 'builtin'
                else:
                    module = __import__(package)
                    version = getattr(module, '__version__', 'unknown')
                    installed_packages[package] = version
                    
            except ImportError:
                missing_critical.append(package)
                result['status'] = 'critical_error'
        
        # 선택적 패키지 확인
        for package, min_version in optional_packages.items():
            try:
                module = __import__(package)
                version = getattr(module, '__version__', 'unknown')
                installed_packages[package] = version
            except ImportError:
                missing_optional.append(package)
        
        result['details']['installed_packages'] = installed_packages
        result['details']['missing_critical'] = missing_critical
        result['details']['missing_optional'] = missing_optional
        
        if missing_critical:
            result['issues'].extend([f'Missing critical package: {p}' for p in missing_critical])
            result['recommendations'].append(
                f'Install missing packages: pip install {" ".join(missing_critical)}'
            )
        
        if missing_optional:
            result['recommendations'].append(
                f'Consider installing optional packages for enhanced features: pip install {" ".join(missing_optional)}'
            )
        
        return result
    
    def _check_korean_libraries(self) -> Dict[str, Any]:
        """한국어 처리 라이브러리 확인"""
        result = {
            'status': 'ok',
            'issues': [],
            'recommendations': [],
            'details': {}
        }
        
        korean_libs = {
            'kss': 'Korean sentence splitter',
            'g2pk': 'Korean grapheme to phoneme',
            'konlpy': 'Korean NLP (optional)',
            'soynlp': 'Korean NLP (optional)'
        }
        
        available_libs = {}
        
        for lib_name, description in korean_libs.items():
            try:
                module = __import__(lib_name)
                version = getattr(module, '__version__', 'unknown')
                available_libs[lib_name] = {
                    'version': version,
                    'description': description,
                    'working': True
                }
                
                # 실제 동작 테스트
                if lib_name == 'kss':
                    from kss import split_sentences
                    test_result = split_sentences('안녕하세요. 테스트입니다.')
                    available_libs[lib_name]['test_result'] = len(test_result) == 2
                elif lib_name == 'g2pk':
                    from g2pk import G2p
                    g2p = G2p()
                    test_result = g2p('안녕')
                    available_libs[lib_name]['test_result'] = bool(test_result)
                    
            except ImportError:
                available_libs[lib_name] = {
                    'version': None,
                    'description': description,
                    'working': False
                }
            except Exception as e:
                available_libs[lib_name]['working'] = False
                available_libs[lib_name]['error'] = str(e)
        
        result['details']['korean_libraries'] = available_libs
        
        # KSS 필수 확인
        if not available_libs.get('kss', {}).get('working'):
            result['status'] = 'warning'
            result['issues'].append('KSS (Korean Sentence Splitter) not available')
            result['recommendations'].append('Install KSS: pip install kss')
        
        # g2pK 권장 확인
        if not available_libs.get('g2pk', {}).get('working'):
            result['recommendations'].append('Install g2pK for better Korean text processing: pip install g2pk')
        
        return result
    
    def _check_tts_service(self) -> Dict[str, Any]:
        """TTS 서비스 상태 확인"""
        result = {
            'status': 'ok',
            'issues': [],
            'recommendations': [],
            'details': {}
        }
        
        # TTS 서비스 파일 존재 확인
        tts_service_path = Path('tools/tts/app_tts.py')
        if not tts_service_path.exists():
            result['status'] = 'critical_error'
            result['issues'].append(f'TTS service file not found: {tts_service_path}')
            return result
        
        result['details']['service_file'] = str(tts_service_path)
        
        # TTS 포트 확인
        tts_port = int(os.environ.get('TTS_PORT', 8099))
        result['details']['configured_port'] = tts_port
        
        # 서비스 접근성 확인 (선택적)
        try:
            import requests
            response = requests.get(f'http://localhost:{tts_port}/', timeout=5)
            if response.status_code == 200:
                result['details']['service_status'] = 'running'
                service_data = response.json()
                result['details']['service_info'] = service_data
            else:
                result['details']['service_status'] = 'not_responding'
                result['recommendations'].append(f'TTS service not running on port {tts_port}')
        except Exception as e:
            result['details']['service_status'] = 'not_accessible'
            result['details']['service_error'] = str(e)
            result['recommendations'].append('Start TTS service: python tools/tts/app_tts.py')
        
        # TTS 모델 파일 확인
        tts_models_path = Path('tools/tts/models')
        if tts_models_path.exists():
            model_files = list(tts_models_path.rglob('*.pth')) + list(tts_models_path.rglob('*.pt'))
            result['details']['model_files'] = len(model_files)
        else:
            result['recommendations'].append('Create TTS models directory and download required models')
        
        return result
    
    def _check_storage_requirements(self) -> Dict[str, Any]:
        """스토리지 요구사항 확인"""
        result = {
            'status': 'ok',
            'issues': [],
            'recommendations': [],
            'details': {}
        }
        
        # 작업 디렉토리 공간 확인
        try:
            disk_usage = shutil.disk_usage(Path.cwd())
            free_gb = disk_usage.free / (1024**3)
            total_gb = disk_usage.total / (1024**3)
            used_gb = (disk_usage.total - disk_usage.free) / (1024**3)
            
            result['details']['disk_space'] = {
                'free_gb': round(free_gb, 2),
                'total_gb': round(total_gb, 2),
                'used_gb': round(used_gb, 2),
                'usage_percent': round((used_gb / total_gb) * 100, 2)
            }
            
            # 최소 10GB 권장
            if free_gb < 10:
                result['status'] = 'critical_error'
                result['issues'].append(f'Low disk space: {free_gb:.1f}GB free')
            elif free_gb < 50:
                result['status'] = 'warning'
                result['issues'].append(f'Limited disk space: {free_gb:.1f}GB free')
                result['recommendations'].append('Consider freeing up disk space for optimal performance')
        
        except Exception as e:
            result['issues'].append(f'Could not check disk space: {e}')
        
        # 임시 디렉토리 쓰기 권한 확인
        try:
            with tempfile.NamedTemporaryFile(delete=True) as tmp:
                tmp.write(b'test')
            result['details']['temp_dir_writable'] = True
        except Exception as e:
            result['status'] = 'critical_error'
            result['issues'].append(f'Cannot write to temp directory: {e}')
            result['details']['temp_dir_writable'] = False
        
        # 프로젝트 디렉토리 구조 확인
        required_dirs = ['orchestrator', 'tools/tts', 'backend', 'frontend']
        existing_dirs = []
        missing_dirs = []
        
        for dir_name in required_dirs:
            dir_path = Path(dir_name)
            if dir_path.exists() and dir_path.is_dir():
                existing_dirs.append(dir_name)
            else:
                missing_dirs.append(dir_name)
        
        result['details']['existing_dirs'] = existing_dirs
        result['details']['missing_dirs'] = missing_dirs
        
        if missing_dirs:
            result['status'] = 'warning'
            result['issues'].extend([f'Missing directory: {d}' for d in missing_dirs])
        
        return result
    
    def _check_korean_fonts(self) -> Dict[str, Any]:
        """한국어 폰트 확인"""
        result = {
            'status': 'ok',
            'issues': [],
            'recommendations': [],
            'details': {}
        }
        
        font_locations = []
        
        # 시스템별 폰트 경로
        if platform.system() == 'Windows':
            font_dirs = [
                Path('C:/Windows/Fonts'),
                Path(os.path.expanduser('~/AppData/Local/Microsoft/Windows/Fonts'))
            ]
        elif platform.system() == 'Darwin':  # macOS
            font_dirs = [
                Path('/System/Library/Fonts'),
                Path('/Library/Fonts'),
                Path(os.path.expanduser('~/Library/Fonts'))
            ]
        else:  # Linux
            font_dirs = [
                Path('/usr/share/fonts'),
                Path('/usr/local/share/fonts'),
                Path(os.path.expanduser('~/.fonts')),
                Path(os.path.expanduser('~/.local/share/fonts'))
            ]
        
        # 한국어 폰트 패턴
        korean_font_patterns = [
            'Noto Sans CJK KR',
            'NanumGothic',
            'NanumBarunGothic',
            'Malgun Gothic',
            'AppleGothic',
            'Batang',
            'Gulim'
        ]
        
        found_fonts = []
        
        for font_dir in font_dirs:
            if font_dir.exists():
                try:
                    for font_file in font_dir.rglob('*'):
                        if font_file.is_file() and font_file.suffix.lower() in ['.ttf', '.otf', '.ttc']:
                            font_name = font_file.stem
                            for pattern in korean_font_patterns:
                                if pattern.lower() in font_name.lower():
                                    found_fonts.append({
                                        'name': pattern,
                                        'file': str(font_file),
                                        'found_name': font_name
                                    })
                                    break
                except Exception:
                    continue
        
        result['details']['found_fonts'] = found_fonts
        result['details']['font_count'] = len(found_fonts)
        
        if not found_fonts:
            result['status'] = 'warning'
            result['issues'].append('No Korean fonts detected')
            result['recommendations'].append('Install Korean fonts (Noto Sans CJK KR recommended)')
        else:
            # FFmpeg 폰트 접근 테스트
            try:
                test_font = found_fonts[0]['name']
                with tempfile.NamedTemporaryFile(suffix='.mp4', delete=False) as tmp:
                    font_test_cmd = [
                        'ffmpeg', '-f', 'lavfi', '-i', 'color=black:size=320x240:duration=1',
                        '-vf', f"drawtext=text='테스트':fontfile='{test_font}':fontsize=24:fontcolor=white:x=10:y=10",
                        '-y', tmp.name
                    ]
                    
                    font_result = subprocess.run(font_test_cmd, capture_output=True, timeout=15)
                    
                    if font_result.returncode == 0:
                        result['details']['ffmpeg_font_test'] = 'success'
                    else:
                        result['details']['ffmpeg_font_test'] = 'failed'
                        result['recommendations'].append('FFmpeg cannot access Korean fonts properly')
                    
                    # 임시 파일 정리
                    try:
                        os.unlink(tmp.name)
                    except:
                        pass
                        
            except Exception as e:
                result['details']['ffmpeg_font_test'] = f'error: {e}'
        
        return result
    
    def _check_ai_models(self) -> Dict[str, Any]:
        """AI 모델 파일 확인"""
        result = {
            'status': 'ok',
            'issues': [],
            'recommendations': [],
            'details': {}
        }
        
        model_locations = [
            'tools/tts/models',
            'models',
            'data/models'
        ]
        
        found_models = {}
        
        for location in model_locations:
            model_dir = Path(location)
            if model_dir.exists():
                model_files = []
                
                # 일반적인 모델 파일 형식
                for pattern in ['*.pth', '*.pt', '*.bin', '*.onnx', '*.pkl']:
                    model_files.extend(list(model_dir.rglob(pattern)))
                
                if model_files:
                    found_models[location] = []
                    for model_file in model_files:
                        file_size = model_file.stat().st_size / (1024*1024)  # MB
                        found_models[location].append({
                            'name': model_file.name,
                            'path': str(model_file),
                            'size_mb': round(file_size, 2)
                        })
        
        result['details']['model_locations'] = found_models
        
        # 특정 모델 타입 확인
        whisper_models = []
        tts_models = []
        
        for location, models in found_models.items():
            for model in models:
                if 'whisper' in model['name'].lower():
                    whisper_models.append(model)
                elif any(x in model['name'].lower() for x in ['melo', 'voice', 'tts']):
                    tts_models.append(model)
        
        result['details']['whisper_models'] = whisper_models
        result['details']['tts_models'] = tts_models
        
        if not tts_models:
            result['status'] = 'warning'
            result['issues'].append('No TTS models found')
            result['recommendations'].append('Download and install TTS models for voice synthesis')
        
        if not whisper_models:
            result['recommendations'].append('Consider downloading Whisper models for speech recognition')
        
        # 모델 총 크기 계산
        total_size = sum(
            sum(m['size_mb'] for m in models)
            for models in found_models.values()
        )
        result['details']['total_model_size_mb'] = round(total_size, 2)
        
        return result
    
    def _check_file_permissions(self) -> Dict[str, Any]:
        """파일 권한 확인"""
        result = {
            'status': 'ok',
            'issues': [],
            'recommendations': [],
            'details': {}
        }
        
        # 중요한 디렉토리들의 읽기/쓰기 권한 확인
        critical_paths = [
            Path.cwd(),
            Path('orchestrator') if Path('orchestrator').exists() else None,
            Path('tools') if Path('tools').exists() else None,
            Path('data') if Path('data').exists() else None
        ]
        
        permission_status = {}
        
        for path in critical_paths:
            if path is None:
                continue
                
            path_name = str(path)
            permission_status[path_name] = {}
            
            try:
                # 읽기 권한 확인
                permission_status[path_name]['readable'] = os.access(path, os.R_OK)
                
                # 쓰기 권한 확인
                permission_status[path_name]['writable'] = os.access(path, os.W_OK)
                
                # 실행 권한 확인 (디렉토리의 경우)
                if path.is_dir():
                    permission_status[path_name]['executable'] = os.access(path, os.X_OK)
                
                # 실제 쓰기 테스트
                if permission_status[path_name]['writable']:
                    try:
                        test_file = path / '.permission_test'
                        test_file.write_text('test')
                        test_file.unlink()
                        permission_status[path_name]['write_test'] = True
                    except Exception:
                        permission_status[path_name]['write_test'] = False
                        permission_status[path_name]['writable'] = False
                
            except Exception as e:
                permission_status[path_name]['error'] = str(e)
        
        result['details']['permissions'] = permission_status
        
        # 권한 문제 확인
        permission_issues = []
        for path_name, perms in permission_status.items():
            if not perms.get('readable'):
                permission_issues.append(f'Cannot read: {path_name}')
            if not perms.get('writable'):
                permission_issues.append(f'Cannot write: {path_name}')
            if 'error' in perms:
                permission_issues.append(f'Permission error in {path_name}: {perms["error"]}')
        
        if permission_issues:
            result['status'] = 'critical_error'
            result['issues'].extend(permission_issues)
            result['recommendations'].append('Fix file permissions for the application directories')
        
        return result

def create_system_report(diagnostic_results: Dict[str, Any], output_path: str = None) -> str:
    """시스템 진단 리포트 생성"""
    
    if output_path is None:
        output_path = f"system_diagnostic_report_{int(time.time())}.json"
    
    # 리포트 저장
    with open(output_path, 'w', encoding='utf-8') as f:
        json.dump(diagnostic_results, f, indent=2, ensure_ascii=False, default=str)
    
    # 간단한 텍스트 요약 생성
    summary = []
    summary.append("=== System Diagnostic Report ===")
    summary.append(f"Timestamp: {time.ctime(diagnostic_results['timestamp'])}")
    summary.append(f"Overall Status: {diagnostic_results['overall_status'].upper()}")
    summary.append("")
    
    if diagnostic_results['critical_issues']:
        summary.append("CRITICAL ISSUES:")
        for issue in diagnostic_results['critical_issues']:
            summary.append(f"  - {issue}")
        summary.append("")
    
    if diagnostic_results['warnings']:
        summary.append("WARNINGS:")
        for warning in diagnostic_results['warnings'][:5]:  # 상위 5개만
            summary.append(f"  - {warning}")
        summary.append("")
    
    # 각 체크 상태 요약
    summary.append("CHECK RESULTS:")
    for check_name, check_result in diagnostic_results['checks'].items():
        status = check_result.get('status', 'unknown').upper()
        summary.append(f"  {check_name}: {status}")
    
    summary.append("")
    summary.append(f"Full report saved to: {output_path}")
    
    return "\n".join(summary)

if __name__ == "__main__":
    # CLI 실행 시 진단 수행
    import argparse
    
    parser = argparse.ArgumentParser(description='System Bootstrap and Diagnostic')
    parser.add_argument('--output', '-o', help='Output file path for detailed report')
    parser.add_argument('--quiet', '-q', action='store_true', help='Quiet mode')
    
    args = parser.parse_args()
    
    # 로깅 설정
    if not args.quiet:
        logging.basicConfig(level=logging.INFO, format='%(levelname)s: %(message)s')
    
    # 진단 실행
    checker = SystemChecker()
    results = checker.run_full_diagnostic()
    
    # 리포트 생성
    summary = create_system_report(results, args.output)
    
    if not args.quiet:
        print(summary)
    
    # 종료 코드 설정
    if results['overall_status'] == 'critical':
        exit(1)
    elif results['overall_status'] == 'degraded':
        exit(2)
    else:
        exit(0)