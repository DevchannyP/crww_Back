#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Auto-Setup and Dependency Installation
자동 설정 및 종속성 설치 시스템
"""

import os
import subprocess
import logging
import platform
from pathlib import Path
from typing import Dict, List, Any, Optional
import json
import urllib.request
import shutil
import tempfile

from .system_check import SystemChecker

logger = logging.getLogger(__name__)

class AutoSetup:
    """자동 설정 및 설치 클래스"""
    
    def __init__(self):
        self.system = platform.system()
        self.machine = platform.machine()
        self.setup_log = []
        
    def run_auto_setup(self, config: Optional[Dict[str, Any]] = None) -> Dict[str, Any]:
        """자동 설정 실행"""
        logger.info("Starting automatic setup...")
        
        # 기본 설정
        if config is None:
            config = self._get_default_config()
        
        setup_result = {
            'success': True,
            'steps_completed': [],
            'steps_failed': [],
            'warnings': [],
            'setup_log': []
        }
        
        setup_steps = [
            ('python_deps', self._setup_python_dependencies),
            ('korean_libs', self._setup_korean_libraries),
            ('ffmpeg', self._setup_ffmpeg),
            ('fonts', self._setup_korean_fonts),
            ('directories', self._setup_directories),
            ('models', self._setup_models),
            ('config_files', self._setup_config_files)
        ]
        
        for step_name, setup_func in setup_steps:
            if config.get('skip_steps', {}).get(step_name, False):
                logger.info(f"Skipping {step_name} (configured to skip)")
                continue
                
            try:
                logger.info(f"Running setup step: {step_name}")
                step_result = setup_func(config)
                
                if step_result.get('success', True):
                    setup_result['steps_completed'].append(step_name)
                    if step_result.get('log'):
                        setup_result['setup_log'].extend(step_result['log'])
                else:
                    setup_result['steps_failed'].append(step_name)
                    setup_result['success'] = False
                    if step_result.get('error'):
                        setup_result['setup_log'].append(f"ERROR in {step_name}: {step_result['error']}")
                
                if step_result.get('warnings'):
                    setup_result['warnings'].extend(step_result['warnings'])
                    
            except Exception as e:
                logger.error(f"Setup step {step_name} failed: {e}")
                setup_result['steps_failed'].append(step_name)
                setup_result['success'] = False
                setup_result['setup_log'].append(f"EXCEPTION in {step_name}: {str(e)}")
        
        # 설정 완료 후 재진단
        logger.info("Running post-setup diagnostic...")
        checker = SystemChecker()
        post_setup_diag = checker.run_full_diagnostic()
        setup_result['post_setup_diagnostic'] = post_setup_diag
        
        return setup_result
    
    def _get_default_config(self) -> Dict[str, Any]:
        """기본 설정 반환"""
        return {
            'install_python_deps': True,
            'install_korean_libs': True,
            'setup_ffmpeg': True,
            'install_fonts': True,
            'download_models': False,  # 기본적으로 비활성화 (크기 때문)
            'create_directories': True,
            'skip_steps': {},
            'force_reinstall': False,
            'korean_libs': ['kss', 'g2pk'],
            'python_deps': [
                'fastapi>=0.68.0',
                'uvicorn>=0.15.0',
                'pydantic>=1.8.0',
                'requests>=2.25.0',
                'pyyaml>=5.4.0',
                'sqlalchemy>=1.4.0'
            ]
        }
    
    def _setup_python_dependencies(self, config: Dict[str, Any]) -> Dict[str, Any]:
        """Python 종속성 설치"""
        result = {'success': True, 'log': [], 'warnings': []}
        
        if not config.get('install_python_deps', True):
            result['log'].append('Python dependencies installation skipped')
            return result
        
        required_packages = config.get('python_deps', [])
        
        for package in required_packages:
            try:
                # pip install 실행
                install_cmd = ['pip', 'install', package]
                if config.get('force_reinstall', False):
                    install_cmd.append('--force-reinstall')
                
                logger.info(f"Installing {package}...")
                install_result = subprocess.run(
                    install_cmd, 
                    capture_output=True, text=True, timeout=300
                )
                
                if install_result.returncode == 0:
                    result['log'].append(f"Successfully installed {package}")
                else:
                    result['log'].append(f"Failed to install {package}: {install_result.stderr}")
                    result['warnings'].append(f"Package installation failed: {package}")
                    
            except Exception as e:
                result['log'].append(f"Error installing {package}: {str(e)}")
                result['warnings'].append(f"Package installation error: {package}")
        
        return result
    
    def _setup_korean_libraries(self, config: Dict[str, Any]) -> Dict[str, Any]:
        """한국어 라이브러리 설치"""
        result = {'success': True, 'log': [], 'warnings': []}
        
        if not config.get('install_korean_libs', True):
            result['log'].append('Korean libraries installation skipped')
            return result
        
        korean_packages = config.get('korean_libs', ['kss', 'g2pk'])
        
        for package in korean_packages:
            try:
                # 패키지별 특별 처리
                if package == 'kss':
                    install_cmd = ['pip', 'install', 'kss>=4.0.0']
                elif package == 'g2pk':
                    install_cmd = ['pip', 'install', 'g2pk']
                else:
                    install_cmd = ['pip', 'install', package]
                
                logger.info(f"Installing Korean library {package}...")
                install_result = subprocess.run(
                    install_cmd,
                    capture_output=True, text=True, timeout=300
                )
                
                if install_result.returncode == 0:
                    result['log'].append(f"Successfully installed {package}")
                    
                    # 설치 후 테스트
                    if package == 'kss':
                        try:
                            from kss import split_sentences
                            test_result = split_sentences('테스트 문장입니다.')
                            result['log'].append(f"KSS test passed: {len(test_result)} sentences")
                        except Exception as e:
                            result['warnings'].append(f"KSS installation may have issues: {e}")
                    
                    elif package == 'g2pk':
                        try:
                            from g2pk import G2p
                            g2p = G2p()
                            test_result = g2p('테스트')
                            result['log'].append(f"g2pK test passed: {test_result}")
                        except Exception as e:
                            result['warnings'].append(f"g2pK installation may have issues: {e}")
                
                else:
                    result['log'].append(f"Failed to install {package}: {install_result.stderr}")
                    result['warnings'].append(f"Korean library installation failed: {package}")
                    
            except Exception as e:
                result['log'].append(f"Error installing {package}: {str(e)}")
                result['warnings'].append(f"Korean library installation error: {package}")
        
        return result
    
    def _setup_ffmpeg(self, config: Dict[str, Any]) -> Dict[str, Any]:
        """FFmpeg 설정 및 확인"""
        result = {'success': True, 'log': [], 'warnings': []}
        
        if not config.get('setup_ffmpeg', True):
            result['log'].append('FFmpeg setup skipped')
            return result
        
        # FFmpeg 가용성 확인
        try:
            ffmpeg_result = subprocess.run(
                ['ffmpeg', '-version'],
                capture_output=True, text=True, timeout=10
            )
            
            if ffmpeg_result.returncode == 0:
                result['log'].append('FFmpeg is already available')
                version_line = ffmpeg_result.stdout.split('\n')[0]
                result['log'].append(f'Version: {version_line}')
                return result
            
        except FileNotFoundError:
            result['log'].append('FFmpeg not found, attempting installation...')
        
        # 시스템별 FFmpeg 설치 시도
        if self.system == 'Windows':
            result.update(self._install_ffmpeg_windows())
        elif self.system == 'Darwin':  # macOS
            result.update(self._install_ffmpeg_macos())
        elif self.system == 'Linux':
            result.update(self._install_ffmpeg_linux())
        else:
            result['warnings'].append(f'Automatic FFmpeg installation not supported on {self.system}')
            result['log'].append('Please install FFmpeg manually')
        
        return result
    
    def _install_ffmpeg_windows(self) -> Dict[str, Any]:
        """Windows에서 FFmpeg 설치"""
        result = {'success': False, 'log': [], 'warnings': []}
        
        # Windows에서는 수동 설치 안내
        result['warnings'].append('Automatic FFmpeg installation not available on Windows')
        result['log'].append('Please download FFmpeg from https://ffmpeg.org/download.html')
        result['log'].append('Extract to a folder and add to PATH environment variable')
        
        return result
    
    def _install_ffmpeg_macos(self) -> Dict[str, Any]:
        """macOS에서 FFmpeg 설치 (Homebrew)"""
        result = {'success': True, 'log': [], 'warnings': []}
        
        try:
            # Homebrew 확인
            brew_result = subprocess.run(['which', 'brew'], capture_output=True)
            
            if brew_result.returncode != 0:
                result['warnings'].append('Homebrew not found')
                result['log'].append('Install Homebrew first: /bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)"')
                result['success'] = False
                return result
            
            # FFmpeg 설치
            logger.info('Installing FFmpeg via Homebrew...')
            install_result = subprocess.run(
                ['brew', 'install', 'ffmpeg'],
                capture_output=True, text=True, timeout=600
            )
            
            if install_result.returncode == 0:
                result['log'].append('FFmpeg installed successfully via Homebrew')
            else:
                result['success'] = False
                result['log'].append(f'FFmpeg installation failed: {install_result.stderr}')
        
        except Exception as e:
            result['success'] = False
            result['log'].append(f'FFmpeg installation error: {str(e)}')
        
        return result
    
    def _install_ffmpeg_linux(self) -> Dict[str, Any]:
        """Linux에서 FFmpeg 설치"""
        result = {'success': True, 'log': [], 'warnings': []}
        
        try:
            # 배포판 감지
            distro_commands = [
                (['apt', 'update'], ['apt', 'install', '-y', 'ffmpeg']),  # Ubuntu/Debian
                (['yum', 'install', '-y', 'ffmpeg'], None),  # CentOS/RHEL (older)
                (['dnf', 'install', '-y', 'ffmpeg'], None),  # Fedora/RHEL 8+
                (['pacman', '-Sy', 'ffmpeg'], None)  # Arch
            ]
            
            for update_cmd, install_cmd in distro_commands:
                try:
                    # 패키지 매니저 확인
                    pm_check = subprocess.run(
                        ['which', update_cmd[0]], 
                        capture_output=True, timeout=5
                    )
                    
                    if pm_check.returncode == 0:
                        logger.info(f'Using {update_cmd[0]} package manager')
                        
                        # 업데이트 (필요한 경우)
                        if update_cmd and install_cmd:
                            subprocess.run(update_cmd, timeout=300)
                            
                        # 설치
                        cmd = install_cmd if install_cmd else update_cmd
                        install_result = subprocess.run(
                            cmd, capture_output=True, text=True, timeout=600
                        )
                        
                        if install_result.returncode == 0:
                            result['log'].append(f'FFmpeg installed successfully via {update_cmd[0]}')
                            return result
                        else:
                            result['log'].append(f'Failed with {update_cmd[0]}: {install_result.stderr}')
                
                except Exception:
                    continue
            
            # 모든 패키지 매니저 실패
            result['success'] = False
            result['warnings'].append('Could not detect supported package manager')
            result['log'].append('Please install FFmpeg manually using your distribution\'s package manager')
        
        except Exception as e:
            result['success'] = False
            result['log'].append(f'FFmpeg installation error: {str(e)}')
        
        return result
    
    def _setup_korean_fonts(self, config: Dict[str, Any]) -> Dict[str, Any]:
        """한국어 폰트 설정"""
        result = {'success': True, 'log': [], 'warnings': []}
        
        if not config.get('install_fonts', True):
            result['log'].append('Korean fonts setup skipped')
            return result
        
        # 시스템별 폰트 설치
        if self.system == 'Windows':
            result.update(self._setup_fonts_windows())
        elif self.system == 'Darwin':
            result.update(self._setup_fonts_macos())
        elif self.system == 'Linux':
            result.update(self._setup_fonts_linux())
        
        return result
    
    def _setup_fonts_windows(self) -> Dict[str, Any]:
        """Windows 폰트 설정"""
        result = {'success': True, 'log': [], 'warnings': []}
        
        # Windows는 기본적으로 맑은 고딕이 있음
        font_paths = [
            'C:/Windows/Fonts/malgun.ttf',
            'C:/Windows/Fonts/malgunbd.ttf'
        ]
        
        found_fonts = [p for p in font_paths if Path(p).exists()]
        
        if found_fonts:
            result['log'].append(f'Found Korean fonts: {len(found_fonts)}')
            result['log'].extend([f'  - {Path(f).name}' for f in found_fonts])
        else:
            result['warnings'].append('No Korean fonts found in Windows Fonts directory')
            result['log'].append('Consider installing additional Korean fonts')
        
        return result
    
    def _setup_fonts_macos(self) -> Dict[str, Any]:
        """macOS 폰트 설정"""
        result = {'success': True, 'log': [], 'warnings': []}
        
        # macOS는 기본적으로 AppleGothic이 있음
        system_fonts = Path('/System/Library/Fonts')
        found_fonts = []
        
        if system_fonts.exists():
            for font_file in system_fonts.glob('*'):
                if 'gothic' in font_file.name.lower() or 'korean' in font_file.name.lower():
                    found_fonts.append(str(font_file))
        
        if found_fonts:
            result['log'].append(f'Found Korean fonts: {len(found_fonts)}')
        else:
            result['warnings'].append('Consider installing Noto Sans CJK KR for better compatibility')
        
        return result
    
    def _setup_fonts_linux(self) -> Dict[str, Any]:
        """Linux 폰트 설정"""
        result = {'success': True, 'log': [], 'warnings': []}
        
        try:
            # Noto Sans CJK 설치 시도
            distro_commands = [
                ['apt', 'install', '-y', 'fonts-noto-cjk'],  # Ubuntu/Debian
                ['yum', 'install', '-y', 'noto-cjk-fonts'],  # CentOS/RHEL
                ['dnf', 'install', '-y', 'noto-cjk-fonts'],  # Fedora
                ['pacman', '-S', 'noto-fonts-cjk']  # Arch
            ]
            
            for install_cmd in distro_commands:
                try:
                    pm_check = subprocess.run(
                        ['which', install_cmd[0]], 
                        capture_output=True, timeout=5
                    )
                    
                    if pm_check.returncode == 0:
                        logger.info(f'Installing Korean fonts via {install_cmd[0]}')
                        install_result = subprocess.run(
                            install_cmd, 
                            capture_output=True, text=True, timeout=300
                        )
                        
                        if install_result.returncode == 0:
                            result['log'].append(f'Korean fonts installed via {install_cmd[0]}')
                            # 폰트 캐시 업데이트
                            subprocess.run(['fc-cache', '-f'], timeout=60)
                            return result
                
                except Exception:
                    continue
            
            result['warnings'].append('Could not install Korean fonts automatically')
            result['log'].append('Please install Korean fonts manually')
        
        except Exception as e:
            result['warnings'].append(f'Font setup error: {str(e)}')
        
        return result
    
    def _setup_directories(self, config: Dict[str, Any]) -> Dict[str, Any]:
        """필요한 디렉토리 생성"""
        result = {'success': True, 'log': [], 'warnings': []}
        
        if not config.get('create_directories', True):
            result['log'].append('Directory creation skipped')
            return result
        
        required_dirs = [
            'orchestrator/engines',
            'orchestrator/dsl/presets',
            'orchestrator/bootstrap',
            'data/jobs',
            'data/models',
            'data/cache',
            'data/tts',
            'logs',
            'tools/tts/models',
            'tools/tts/logs'
        ]
        
        created_dirs = []
        
        for dir_path in required_dirs:
            try:
                path = Path(dir_path)
                if not path.exists():
                    path.mkdir(parents=True, exist_ok=True)
                    created_dirs.append(str(path))
                    result['log'].append(f'Created directory: {path}')
                else:
                    result['log'].append(f'Directory exists: {path}')
            
            except Exception as e:
                result['warnings'].append(f'Failed to create directory {dir_path}: {str(e)}')
        
        result['created_directories'] = created_dirs
        return result
    
    def _setup_models(self, config: Dict[str, Any]) -> Dict[str, Any]:
        """AI 모델 다운로드 및 설정"""
        result = {'success': True, 'log': [], 'warnings': []}
        
        if not config.get('download_models', False):
            result['log'].append('Model download skipped (enable with download_models: true)')
            return result
        
        # 모델 다운로드는 선택사항으로, 여기서는 디렉토리만 준비
        model_dirs = [
            'tools/tts/models/melo',
            'tools/tts/models/openvoice',
            'data/models/whisper'
        ]
        
        for model_dir in model_dirs:
            try:
                path = Path(model_dir)
                path.mkdir(parents=True, exist_ok=True)
                result['log'].append(f'Prepared model directory: {path}')
            except Exception as e:
                result['warnings'].append(f'Failed to create model directory {model_dir}: {str(e)}')
        
        result['log'].append('Model directories prepared. Download models manually as needed.')
        return result
    
    def _setup_config_files(self, config: Dict[str, Any]) -> Dict[str, Any]:
        """설정 파일 생성"""
        result = {'success': True, 'log': [], 'warnings': []}
        
        # 기본 설정 파일들 생성
        config_files = {
            'orchestrator/config.yaml': self._create_orchestrator_config(),
            'tools/tts/config.yaml': self._create_tts_config(),
            '.env.example': self._create_env_example()
        }
        
        for file_path, content in config_files.items():
            try:
                path = Path(file_path)
                if not path.exists():
                    path.parent.mkdir(parents=True, exist_ok=True)
                    path.write_text(content, encoding='utf-8')
                    result['log'].append(f'Created config file: {path}')
                else:
                    result['log'].append(f'Config file exists: {path}')
            
            except Exception as e:
                result['warnings'].append(f'Failed to create config file {file_path}: {str(e)}')
        
        return result
    
    def _create_orchestrator_config(self) -> str:
        """오케스트레이터 기본 설정 생성"""
        return """# Orchestrator Configuration
database:
  path: "data/jobs/orchestrator.db"
  
workspace:
  base_path: "data/jobs"
  
services:
  tts:
    url: "http://localhost:8099"
    timeout: 300
    
logging:
  level: "INFO"
  file: "logs/orchestrator.log"
  
quality_gates:
  audio_processing:
    lufs_min: -23
    lufs_max: -16
    true_peak_max: -1.0
  
  subtitle_alignment:
    min_confidence: 0.7
    avg_offset_ms_max: 200
"""
    
    def _create_tts_config(self) -> str:
        """TTS 서비스 기본 설정 생성"""
        return """# TTS Service Configuration
server:
  host: "0.0.0.0"
  port: 8099
  
models:
  melo:
    path: "models/melo"
    voices: ["ko_standard_f", "ko_standard_m"]
  
  openvoice:
    path: "models/openvoice"
    voices: ["k-female-a", "k-male-a"]

cache:
  enabled: true
  path: "data/tts/cache"
  max_size_mb: 1024

korean:
  kss_enabled: true
  g2pk_enabled: true
"""
    
    def _create_env_example(self) -> str:
        """환경변수 예제 파일 생성"""
        return """# Environment Variables Example
# Copy to .env and modify as needed

# TTS Service
TTS_PORT=8099
TTS_DATA_PATH=data/tts

# Orchestrator
ORCHESTRATOR_DB_PATH=data/jobs/orchestrator.db
ORCHESTRATOR_LOG_LEVEL=INFO

# FFmpeg
FFMPEG_LOG_LEVEL=warning

# Optional: GPU acceleration
CUDA_VISIBLE_DEVICES=0
"""

if __name__ == "__main__":
    import argparse
    
    parser = argparse.ArgumentParser(description='Auto-setup system')
    parser.add_argument('--config', '-c', help='Configuration file path')
    parser.add_argument('--skip-models', action='store_true', help='Skip model download')
    parser.add_argument('--force', '-f', action='store_true', help='Force reinstall')
    
    args = parser.parse_args()
    
    # 로깅 설정
    logging.basicConfig(level=logging.INFO, format='%(levelname)s: %(message)s')
    
    # 설정 로드
    setup_config = None
    if args.config and Path(args.config).exists():
        with open(args.config, 'r') as f:
            setup_config = json.load(f)
    
    # 명령행 옵션 반영
    if setup_config is None:
        setup_config = {}
    
    if args.skip_models:
        setup_config['download_models'] = False
    
    if args.force:
        setup_config['force_reinstall'] = True
    
    # 자동 설정 실행
    auto_setup = AutoSetup()
    results = auto_setup.run_auto_setup(setup_config)
    
    # 결과 출력
    print("\n=== Auto-Setup Results ===")
    print(f"Success: {results['success']}")
    print(f"Steps completed: {len(results['steps_completed'])}")
    print(f"Steps failed: {len(results['steps_failed'])}")
    print(f"Warnings: {len(results['warnings'])}")
    
    if results['setup_log']:
        print("\nSetup Log:")
        for log_entry in results['setup_log']:
            print(f"  {log_entry}")
    
    # 사후 진단 결과
    if 'post_setup_diagnostic' in results:
        diag = results['post_setup_diagnostic']
        print(f"\nPost-setup system status: {diag['overall_status'].upper()}")
    
    # 종료 코드
    exit(0 if results['success'] else 1)