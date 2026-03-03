#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Reddit Video Orchestrator - Core System
상태기계 + DSL 파이프라인 + 품질게이트 + 자가치유 시스템
"""

import os
import sys
import json
import yaml
import sqlite3
import hashlib
import logging
import asyncio
import argparse
from pathlib import Path
from datetime import datetime, timedelta
from typing import Dict, List, Optional, Any, Tuple
from dataclasses import dataclass, asdict
from concurrent.futures import ThreadPoolExecutor, ProcessPoolExecutor
import subprocess
import shutil
import tempfile
import time
import uuid

# 로깅 설정
os.makedirs('orchestrator/logs', exist_ok=True)
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s',
    handlers=[
        logging.FileHandler('orchestrator/logs/orchestrator.log'),
        logging.StreamHandler()
    ]
)
logger = logging.getLogger(__name__)

# 상태 정의
class JobStatus:
    NEW = "NEW"
    CRAWLED = "CRAWLED"
    CURATED = "CURATED"
    SCRIPTED = "SCRIPTED"
    TTS_DONE = "TTS_DONE"
    SUB_ALIGNED = "SUB_ALIGNED"
    AUDIO_MIXED = "AUDIO_MIXED"
    EDIT_DONE = "EDIT_DONE"
    QC_PASSED = "QC_PASSED"
    RESOLVE_WRITTEN = "RESOLVE_WRITTEN"
    EXPORTED = "EXPORTED"
    
    # 실패 상태
    CRAWL_FAILED = "CRAWL_FAILED"
    CURATE_FAILED = "CURATE_FAILED"
    SCRIPT_FAILED = "SCRIPT_FAILED"
    TTS_FAILED = "TTS_FAILED"
    ALIGN_FAILED = "ALIGN_FAILED"
    AUDIO_FAILED = "AUDIO_FAILED"
    EDIT_FAILED = "EDIT_FAILED"
    QC_FAILED = "QC_FAILED"
    RESOLVE_FAILED = "RESOLVE_FAILED"
    EXPORT_FAILED = "EXPORT_FAILED"
    
    # 대체 경로
    ALIGN_FALLBACK_TTS_ASR = "ALIGN_FALLBACK_TTS_ASR"
    AUDIO_FALLBACK_AFFTDN = "AUDIO_FALLBACK_AFFTDN"

@dataclass
class Job:
    id: str
    status: str
    pipeline: str
    created_at: datetime
    updated_at: datetime
    retries: int = 0
    meta: Dict[str, Any] = None
    
    def __post_init__(self):
        if self.meta is None:
            self.meta = {}

@dataclass
class Artifact:
    job_id: str
    kind: str
    path: str
    checksum: str
    created_at: datetime

@dataclass
class QualityMetric:
    job_id: str
    stage: str
    key: str
    value: float
    unit: str = ""
    timestamp: datetime = None
    
    def __post_init__(self):
        if self.timestamp is None:
            self.timestamp = datetime.now()

class StateDB:
    """SQLite 기반 상태 관리"""
    
    def __init__(self, db_path: str):
        self.db_path = Path(db_path)
        self.db_path.parent.mkdir(parents=True, exist_ok=True)
        self._init_db()
    
    def _init_db(self):
        """데이터베이스 초기화"""
        with sqlite3.connect(self.db_path) as conn:
            conn.executescript('''
                CREATE TABLE IF NOT EXISTS jobs (
                    id TEXT PRIMARY KEY,
                    status TEXT NOT NULL,
                    pipeline TEXT NOT NULL,
                    created_at DATETIME NOT NULL,
                    updated_at DATETIME NOT NULL,
                    retries INTEGER DEFAULT 0,
                    meta JSON
                );
                
                CREATE TABLE IF NOT EXISTS artifacts (
                    job_id TEXT,
                    kind TEXT,
                    path TEXT,
                    checksum TEXT,
                    created_at DATETIME NOT NULL,
                    PRIMARY KEY(job_id, kind),
                    FOREIGN KEY(job_id) REFERENCES jobs(id)
                );
                
                CREATE TABLE IF NOT EXISTS metrics (
                    job_id TEXT,
                    stage TEXT,
                    key TEXT,
                    value REAL,
                    unit TEXT,
                    timestamp DATETIME NOT NULL,
                    PRIMARY KEY(job_id, stage, key),
                    FOREIGN KEY(job_id) REFERENCES jobs(id)
                );
                
                CREATE INDEX IF NOT EXISTS idx_jobs_status ON jobs(status);
                CREATE INDEX IF NOT EXISTS idx_jobs_updated ON jobs(updated_at);
                CREATE INDEX IF NOT EXISTS idx_metrics_stage ON metrics(stage);
            ''')
    
    def create_job(self, job: Job) -> Job:
        """새 작업 생성"""
        with sqlite3.connect(self.db_path) as conn:
            conn.execute('''
                INSERT INTO jobs (id, status, pipeline, created_at, updated_at, retries, meta)
                VALUES (?, ?, ?, ?, ?, ?, ?)
            ''', (
                job.id, job.status, job.pipeline, 
                job.created_at, job.updated_at, job.retries,
                json.dumps(job.meta) if job.meta else None
            ))
        return job
    
    def get_job(self, job_id: str) -> Optional[Job]:
        """작업 조회"""
        with sqlite3.connect(self.db_path) as conn:
            conn.row_factory = sqlite3.Row
            cursor = conn.execute('SELECT * FROM jobs WHERE id = ?', (job_id,))
            row = cursor.fetchone()
            
            if not row:
                return None
                
            return Job(
                id=row['id'],
                status=row['status'],
                pipeline=row['pipeline'],
                created_at=datetime.fromisoformat(row['created_at']),
                updated_at=datetime.fromisoformat(row['updated_at']),
                retries=row['retries'],
                meta=json.loads(row['meta']) if row['meta'] else {}
            )
    
    def update_job_status(self, job_id: str, status: str, meta_update: Dict = None) -> bool:
        """작업 상태 업데이트"""
        with sqlite3.connect(self.db_path) as conn:
            if meta_update:
                job = self.get_job(job_id)
                if job:
                    job.meta.update(meta_update)
                    meta_json = json.dumps(job.meta)
                else:
                    meta_json = json.dumps(meta_update)
                
                conn.execute('''
                    UPDATE jobs SET status = ?, updated_at = ?, meta = ?
                    WHERE id = ?
                ''', (status, datetime.now().isoformat(), meta_json, job_id))
            else:
                conn.execute('''
                    UPDATE jobs SET status = ?, updated_at = ?
                    WHERE id = ?
                ''', (status, datetime.now().isoformat(), job_id))
            
            return conn.total_changes > 0
    
    def increment_retries(self, job_id: str) -> int:
        """재시도 카운터 증가"""
        with sqlite3.connect(self.db_path) as conn:
            conn.execute('''
                UPDATE jobs SET retries = retries + 1, updated_at = ?
                WHERE id = ?
            ''', (datetime.now().isoformat(), job_id))
            
            cursor = conn.execute('SELECT retries FROM jobs WHERE id = ?', (job_id,))
            row = cursor.fetchone()
            return row[0] if row else 0
    
    def add_artifact(self, artifact: Artifact):
        """아티팩트 추가"""
        with sqlite3.connect(self.db_path) as conn:
            conn.execute('''
                INSERT OR REPLACE INTO artifacts 
                (job_id, kind, path, checksum, created_at)
                VALUES (?, ?, ?, ?, ?)
            ''', (
                artifact.job_id, artifact.kind, artifact.path,
                artifact.checksum, artifact.created_at
            ))
    
    def get_artifacts(self, job_id: str) -> List[Artifact]:
        """작업의 아티팩트 목록 조회"""
        with sqlite3.connect(self.db_path) as conn:
            conn.row_factory = sqlite3.Row
            cursor = conn.execute('''
                SELECT * FROM artifacts WHERE job_id = ?
            ''', (job_id,))
            
            return [
                Artifact(
                    job_id=row['job_id'],
                    kind=row['kind'],
                    path=row['path'],
                    checksum=row['checksum'],
                    created_at=datetime.fromisoformat(row['created_at'])
                )
                for row in cursor.fetchall()
            ]
    
    def add_metric(self, metric: QualityMetric):
        """품질 메트릭 추가"""
        with sqlite3.connect(self.db_path) as conn:
            conn.execute('''
                INSERT OR REPLACE INTO metrics 
                (job_id, stage, key, value, unit, timestamp)
                VALUES (?, ?, ?, ?, ?, ?)
            ''', (
                metric.job_id, metric.stage, metric.key,
                metric.value, metric.unit, metric.timestamp
            ))
    
    def get_metrics(self, job_id: str, stage: str = None) -> List[QualityMetric]:
        """메트릭 조회"""
        with sqlite3.connect(self.db_path) as conn:
            conn.row_factory = sqlite3.Row
            
            if stage:
                cursor = conn.execute('''
                    SELECT * FROM metrics WHERE job_id = ? AND stage = ?
                ''', (job_id, stage))
            else:
                cursor = conn.execute('''
                    SELECT * FROM metrics WHERE job_id = ?
                ''', (job_id,))
            
            return [
                QualityMetric(
                    job_id=row['job_id'],
                    stage=row['stage'],
                    key=row['key'],
                    value=row['value'],
                    unit=row['unit'],
                    timestamp=datetime.fromisoformat(row['timestamp'])
                )
                for row in cursor.fetchall()
            ]
    
    def get_jobs_by_status(self, status: str) -> List[Job]:
        """상태별 작업 목록"""
        with sqlite3.connect(self.db_path) as conn:
            conn.row_factory = sqlite3.Row
            cursor = conn.execute('''
                SELECT * FROM jobs WHERE status = ? 
                ORDER BY created_at ASC
            ''', (status,))
            
            return [
                Job(
                    id=row['id'],
                    status=row['status'],
                    pipeline=row['pipeline'],
                    created_at=datetime.fromisoformat(row['created_at']),
                    updated_at=datetime.fromisoformat(row['updated_at']),
                    retries=row['retries'],
                    meta=json.loads(row['meta']) if row['meta'] else {}
                )
                for row in cursor.fetchall()
            ]

class DSLLoader:
    """DSL YAML 로더 및 검증"""
    
    def __init__(self, dsl_dir: Path):
        self.dsl_dir = Path(dsl_dir)
        self.schema = self._load_schema()
    
    def _load_schema(self) -> Dict:
        """JSON Schema 로드"""
        schema_path = self.dsl_dir / "pipeline.schema.json"
        if schema_path.exists():
            with open(schema_path) as f:
                return json.load(f)
        return {}
    
    def load_pipeline(self, pipeline_name: str) -> Dict:
        """파이프라인 DSL 로드"""
        pipeline_path = self.dsl_dir / "presets" / f"{pipeline_name}.yaml"
        
        if not pipeline_path.exists():
            raise FileNotFoundError(f"Pipeline not found: {pipeline_path}")
        
        with open(pipeline_path, encoding='utf-8') as f:
            pipeline = yaml.safe_load(f)
        
        # 기본값 설정
        if 'concurrency' not in pipeline:
            pipeline['concurrency'] = {'max_jobs': 4, 'per_stage': {}}
        
        return pipeline

class PluginManager:
    """플러그인 엔진 관리자"""
    
    def __init__(self, engines_dir: Path):
        self.engines_dir = Path(engines_dir)
        self.plugins = {}
        self._discover_plugins()
    
    def _discover_plugins(self):
        """플러그인 발견 및 등록"""
        for plugin_dir in self.engines_dir.iterdir():
            if plugin_dir.is_dir() and (plugin_dir / "__init__.py").exists():
                try:
                    sys.path.insert(0, str(self.engines_dir))
                    module = __import__(plugin_dir.name)
                    
                    if hasattr(module, 'PLUGIN_INFO'):
                        info = module.PLUGIN_INFO
                        self.plugins[info['uses']] = {
                            'module': module,
                            'info': info
                        }
                        logger.info(f"Loaded plugin: {info['uses']} v{info['version']}")
                except Exception as e:
                    logger.error(f"Failed to load plugin {plugin_dir.name}: {e}")
    
    def execute_plugin(self, uses: str, config: Dict, context: Dict) -> Dict:
        """플러그인 실행"""
        if uses not in self.plugins:
            raise ValueError(f"Plugin not found: {uses}")
        
        plugin = self.plugins[uses]
        
        if not hasattr(plugin['module'], 'execute'):
            raise ValueError(f"Plugin {uses} missing execute function")
        
        return plugin['module'].execute(config, context)

class QualityGate:
    """품질 게이트 시스템"""
    
    def __init__(self):
        self.gates = {}
    
    def register_gate(self, stage: str, gate_config: Dict):
        """품질 게이트 등록"""
        self.gates[stage] = gate_config
    
    def check_gate(self, stage: str, metrics: List[QualityMetric]) -> Tuple[bool, List[str]]:
        """품질 게이트 검사"""
        if stage not in self.gates:
            return True, []
        
        gate = self.gates[stage]
        failures = []
        
        # 오디오 품질 검사
        if 'audio' in gate:
            audio_gate = gate['audio']
            
            # LUFS 범위 검사
            if 'lufs_range' in audio_gate:
                lufs_metrics = [m for m in metrics if m.key == 'lufs']
                if lufs_metrics:
                    lufs_value = lufs_metrics[0].value
                    min_lufs, max_lufs = audio_gate['lufs_range']
                    if not (min_lufs <= lufs_value <= max_lufs):
                        failures.append(f"LUFS {lufs_value} outside range [{min_lufs}, {max_lufs}]")
            
            # True Peak 검사
            if 'tp_max' in audio_gate:
                tp_metrics = [m for m in metrics if m.key == 'true_peak']
                if tp_metrics:
                    tp_value = tp_metrics[0].value
                    if tp_value > audio_gate['tp_max']:
                        failures.append(f"True Peak {tp_value} > {audio_gate['tp_max']}")
            
            # 클리핑 검사
            if 'clipping_pct_max' in audio_gate:
                clip_metrics = [m for m in metrics if m.key == 'clipping_pct']
                if clip_metrics:
                    clip_value = clip_metrics[0].value
                    if clip_value > audio_gate['clipping_pct_max']:
                        failures.append(f"Clipping {clip_value}% > {audio_gate['clipping_pct_max']}%")
        
        # 자막 품질 검사
        if 'subtitle' in gate:
            subtitle_gate = gate['subtitle']
            
            # 평균 오프셋 검사
            if 'avg_offset_ms_max' in subtitle_gate:
                offset_metrics = [m for m in metrics if m.key == 'avg_offset_ms']
                if offset_metrics:
                    offset_value = offset_metrics[0].value
                    if offset_value > subtitle_gate['avg_offset_ms_max']:
                        failures.append(f"Subtitle offset {offset_value}ms > {subtitle_gate['avg_offset_ms_max']}ms")
        
        return len(failures) == 0, failures

class Orchestrator:
    """메인 오케스트레이터"""
    
    def __init__(self, base_path: str):
        self.base_path = Path(base_path)
        self.db = StateDB(self.base_path / "orchestrator" / "state.db")
        self.dsl_loader = DSLLoader(self.base_path / "orchestrator" / "dsl")
        self.plugin_manager = PluginManager(self.base_path / "orchestrator" / "engines")
        self.quality_gate = QualityGate()
        
        # 로그 디렉토리 생성
        (self.base_path / "orchestrator" / "logs").mkdir(parents=True, exist_ok=True)
        
        # 실행자들
        self.thread_executor = ThreadPoolExecutor(max_workers=8)
        self.process_executor = ProcessPoolExecutor(max_workers=4)
    
    def generate_content_id(self, source_data: str) -> str:
        """콘텐츠 ID 생성 (SHA-256 기반)"""
        return hashlib.sha256(source_data.encode('utf-8')).hexdigest()[:16]
    
    def create_job(self, pipeline: str, source_data: str, meta: Dict = None) -> Job:
        """새 작업 생성"""
        content_id = self.generate_content_id(source_data)
        
        job = Job(
            id=content_id,
            status=JobStatus.NEW,
            pipeline=pipeline,
            created_at=datetime.now(),
            updated_at=datetime.now(),
            meta=meta or {}
        )
        
        # workspace 디렉토리 구조 생성
        workspace = self.base_path / "data" / "workspace" / content_id
        for stage_dir in ['00_src', '01_txt', '02_tts', '03_mix', '04_sub', '05_edit', '06_qc', '07_export']:
            (workspace / stage_dir).mkdir(parents=True, exist_ok=True)
        
        return self.db.create_job(job)
    
    async def execute_pipeline(self, job_id: str) -> bool:
        """파이프라인 실행"""
        job = self.db.get_job(job_id)
        if not job:
            logger.error(f"Job not found: {job_id}")
            return False
        
        try:
            pipeline_config = self.dsl_loader.load_pipeline(job.pipeline)
            
            # 품질 게이트 등록
            if 'quality_gates' in pipeline_config:
                for stage, gate_config in pipeline_config['quality_gates'].items():
                    self.quality_gate.register_gate(stage, gate_config)
            
            context = {
                'job_id': job.id,
                'content_id': job.id,
                'workspace': self.base_path / "data" / "workspace" / job.id,
                'job_meta': job.meta,
                'pipeline_config': pipeline_config
            }
            
            # 각 스테이지 실행
            for stage in pipeline_config['stages']:
                stage_name = stage['name']
                logger.info(f"Starting stage: {stage_name} for job {job_id}")
                
                # 조건 체크
                if 'when' in stage:
                    if not self._evaluate_condition(stage['when'], context):
                        logger.info(f"Skipping stage {stage_name} due to condition")
                        continue
                
                try:
                    # 스테이지 실행
                    self.db.update_job_status(job.id, f"{stage_name.upper()}_RUNNING")
                    
                    outputs = self.plugin_manager.execute_plugin(
                        stage['uses'], 
                        stage.get('with', {}), 
                        context
                    )
                    
                    # 아티팩트 저장
                    if 'outputs' in stage:
                        for output_key in stage['outputs']:
                            if output_key in outputs:
                                artifact_path = outputs[output_key]
                                checksum = self._calculate_checksum(artifact_path)
                                
                                artifact = Artifact(
                                    job_id=job.id,
                                    kind=output_key,
                                    path=str(artifact_path),
                                    checksum=checksum,
                                    created_at=datetime.now()
                                )
                                self.db.add_artifact(artifact)
                    
                    # 품질 측정
                    if hasattr(outputs, 'metrics'):
                        for metric in outputs['metrics']:
                            self.db.add_metric(QualityMetric(
                                job_id=job.id,
                                stage=stage_name,
                                **metric
                            ))
                    
                    # 품질 게이트 검사
                    metrics = self.db.get_metrics(job.id, stage_name)
                    passed, failures = self.quality_gate.check_gate(stage_name, metrics)
                    
                    if not passed:
                        logger.warning(f"Quality gate failed for {stage_name}: {failures}")
                        
                        # 대체 경로 시도
                        if self._try_fallback_path(stage, context, failures):
                            logger.info(f"Fallback successful for {stage_name}")
                        else:
                            self.db.update_job_status(job.id, f"{stage_name.upper()}_FAILED")
                            return False
                    
                    # 컨텍스트 업데이트
                    context.update(outputs)
                    
                    logger.info(f"Completed stage: {stage_name}")
                    
                except Exception as e:
                    logger.error(f"Stage {stage_name} failed: {e}", exc_info=True)
                    
                    # 재시도 로직
                    retries = self.db.increment_retries(job.id)
                    if retries < 3:
                        logger.info(f"Retrying stage {stage_name} (attempt {retries})")
                        # 재시도 구현
                        continue
                    else:
                        self.db.update_job_status(job.id, f"{stage_name.upper()}_FAILED")
                        return False
            
            # 모든 스테이지 완료
            self.db.update_job_status(job.id, JobStatus.EXPORTED)
            logger.info(f"Pipeline completed successfully for job {job_id}")
            return True
            
        except Exception as e:
            logger.error(f"Pipeline execution failed for job {job_id}: {e}", exc_info=True)
            self.db.update_job_status(job.id, "PIPELINE_FAILED")
            return False
    
    def _evaluate_condition(self, condition: str, context: Dict) -> bool:
        """조건 평가"""
        # 간단한 조건 평가 (실제로는 더 정교한 파서 필요)
        try:
            # ${variable} 형태의 변수 치환
            import re
            variables = re.findall(r'\$\{(\w+)\}', condition)
            for var in variables:
                if var in context:
                    condition = condition.replace(f'${{{var}}}', str(context[var]))
            
            # 간단한 비교 연산 평가
            return eval(condition)
        except:
            return True
    
    def _calculate_checksum(self, file_path: str) -> str:
        """파일 체크섬 계산"""
        try:
            with open(file_path, 'rb') as f:
                return hashlib.sha256(f.read()).hexdigest()
        except:
            return ""
    
    def _try_fallback_path(self, stage: Dict, context: Dict, failures: List[str]) -> bool:
        """대체 경로 시도"""
        stage_name = stage['name']
        
        # 자막 정렬 실패 시 TTS ASR 대체
        if stage_name == 'subtitle_align' and 'offset' in ' '.join(failures):
            logger.info("Trying TTS ASR fallback for subtitle alignment")
            try:
                fallback_config = stage.get('with', {}).copy()
                fallback_config['method'] = 'tts_asr'
                
                outputs = self.plugin_manager.execute_plugin(
                    stage['uses'], 
                    fallback_config, 
                    context
                )
                return 'subtitles' in outputs
            except:
                return False
        
        # 오디오 믹싱 실패 시 AFFTDN 대체
        if stage_name == 'audio_mix' and 'sidechaincompress' in ' '.join(failures):
            logger.info("Trying AFFTDN fallback for audio mixing")
            try:
                fallback_config = stage.get('with', {}).copy()
                fallback_config['pipeline'] = [
                    "highpass=f=80,lowpass=f=12000",
                    "afftdn=nf=-25",  # AFFTDN 노이즈 감소
                    "loudnorm=I=-16:LRA=7:TP=-1.5",
                    "amix=inputs=2:duration=longest"  # 단순 믹스
                ]
                
                outputs = self.plugin_manager.execute_plugin(
                    stage['uses'], 
                    fallback_config, 
                    context
                )
                return 'mixed_audio' in outputs
            except:
                return False
        
        return False
    
    async def run_worker(self, concurrency: int = 4):
        """워커 실행 (큐에서 작업 처리)"""
        logger.info(f"Starting worker with concurrency: {concurrency}")
        
        while True:
            # NEW 상태 작업들 가져오기
            jobs = self.db.get_jobs_by_status(JobStatus.NEW)
            
            if not jobs:
                await asyncio.sleep(5)
                continue
            
            # 동시 실행
            semaphore = asyncio.Semaphore(concurrency)
            tasks = []
            
            for job in jobs[:concurrency]:
                task = self._run_job_with_semaphore(semaphore, job.id)
                tasks.append(task)
            
            if tasks:
                await asyncio.gather(*tasks)
    
    async def _run_job_with_semaphore(self, semaphore: asyncio.Semaphore, job_id: str):
        """세마포어를 사용한 작업 실행"""
        async with semaphore:
            await self.execute_pipeline(job_id)

# CLI 인터페이스
def main():
    parser = argparse.ArgumentParser(description='Reddit Video Orchestrator')
    parser.add_argument('command', choices=['run', 'enqueue', 'worker', 'report', 'status'])
    parser.add_argument('--pipeline', help='Pipeline name')
    parser.add_argument('--input', help='Input data file')
    parser.add_argument('--job-id', help='Job ID')
    parser.add_argument('--concurrency', type=int, default=4, help='Worker concurrency')
    parser.add_argument('--dir', help='Input directory for batch processing')
    
    args = parser.parse_args()
    
    # 기본 경로 설정
    base_path = Path(__file__).parent.parent
    orchestrator = Orchestrator(base_path)
    
    if args.command == 'run':
        # 단일 작업 실행
        if not args.pipeline or not args.input:
            print("--pipeline and --input are required for run command")
            return 1
        
        with open(args.input) as f:
            source_data = f.read()
        
        job = orchestrator.create_job(args.pipeline, source_data)
        print(f"Created job: {job.id}")
        
        result = asyncio.run(orchestrator.execute_pipeline(job.id))
        return 0 if result else 1
    
    elif args.command == 'enqueue':
        # 배치 큐 투입
        if args.dir:
            input_dir = Path(args.dir)
            for input_file in input_dir.glob('*.json'):
                with open(input_file) as f:
                    source_data = f.read()
                
                job = orchestrator.create_job('reddit_video_ko', source_data)
                print(f"Enqueued job: {job.id} from {input_file}")
        
        return 0
    
    elif args.command == 'worker':
        # 워커 시작
        asyncio.run(orchestrator.run_worker(args.concurrency))
        return 0
    
    elif args.command == 'report':
        # 품질 리포트 출력
        if not args.job_id:
            print("--job-id is required for report command")
            return 1
        
        job = orchestrator.db.get_job(args.job_id)
        if not job:
            print(f"Job not found: {args.job_id}")
            return 1
        
        print(f"Job Report: {job.id}")
        print(f"Status: {job.status}")
        print(f"Pipeline: {job.pipeline}")
        print(f"Created: {job.created_at}")
        print(f"Updated: {job.updated_at}")
        print(f"Retries: {job.retries}")
        
        # 아티팩트
        artifacts = orchestrator.db.get_artifacts(job.id)
        if artifacts:
            print("\nArtifacts:")
            for artifact in artifacts:
                print(f"  {artifact.kind}: {artifact.path}")
        
        # 메트릭
        metrics = orchestrator.db.get_metrics(job.id)
        if metrics:
            print("\nMetrics:")
            for metric in metrics:
                print(f"  {metric.stage}.{metric.key}: {metric.value} {metric.unit}")
        
        return 0
    
    elif args.command == 'status':
        # 시스템 상태 출력
        all_jobs = orchestrator.db.get_jobs_by_status("%")  # 모든 상태
        status_counts = {}
        
        for job in all_jobs:
            status_counts[job.status] = status_counts.get(job.status, 0) + 1
        
        print("System Status:")
        for status, count in status_counts.items():
            print(f"  {status}: {count}")
        
        return 0

if __name__ == "__main__":
    sys.exit(main())