#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Reddit Video Orchestrator Package
오케스트레이터 패키지 초기화
"""

import os
import sys
from pathlib import Path

# 프로젝트 루트 디렉토리를 sys.path에 추가
project_root = Path(__file__).parent.parent
if str(project_root) not in sys.path:
    sys.path.insert(0, str(project_root))

# 버전 정보
__version__ = "1.0.0"

# 메인 클래스 임포트
try:
    from .orchestrator import OrchestrationEngine
    from .dsl import PipelineManager
except ImportError as e:
    # 개발 환경에서 상대 임포트가 실패할 경우 절대 임포트 시도
    try:
        from orchestrator.orchestrator import OrchestrationEngine
        from orchestrator.dsl import PipelineManager
    except ImportError:
        # 최후의 수단으로 None 설정
        OrchestrationEngine = None
        PipelineManager = None

# 로그 디렉토리 생성
log_dir = Path(__file__).parent / 'logs'
log_dir.mkdir(exist_ok=True)

# 기본 내보내기
__all__ = ['OrchestrationEngine', 'PipelineManager', '__version__']