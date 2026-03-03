#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Health Monitoring and System Alerts
시스템 상태 모니터링 및 알림 시스템
"""

import asyncio
import logging
import time
from pathlib import Path
from typing import Dict, List, Any, Optional, Callable
import json
import threading
from datetime import datetime, timedelta
import smtplib
from email.mime.text import MIMEText
from email.mime.multipart import MIMEMultipart

from .system_check import SystemChecker

logger = logging.getLogger(__name__)

class HealthMonitor:
    """시스템 상태 모니터링 클래스"""
    
    def __init__(self, config: Optional[Dict[str, Any]] = None):
        self.config = config or self._get_default_config()
        self.is_running = False
        self.monitor_thread = None
        self.last_check = None
        self.alert_history = []
        self.health_history = []
        self.callbacks = []
        
    def _get_default_config(self) -> Dict[str, Any]:
        """기본 모니터링 설정"""
        return {
            'check_interval': 300,  # 5분
            'alert_thresholds': {
                'disk_space_gb': 5,
                'memory_usage_pct': 90,
                'cpu_usage_pct': 95,
                'ffmpeg_test_failure_count': 3,
                'service_down_duration': 600  # 10분
            },
            'alerts': {
                'email': {
                    'enabled': False,
                    'smtp_server': 'smtp.gmail.com',
                    'smtp_port': 587,
                    'username': '',
                    'password': '',
                    'recipients': []
                },
                'webhook': {
                    'enabled': False,
                    'url': '',
                    'headers': {}
                }
            },
            'health_retention_days': 7,
            'alert_cooldown_minutes': 30
        }
    
    def start_monitoring(self):
        """모니터링 시작"""
        if self.is_running:
            logger.warning("Health monitor is already running")
            return
        
        logger.info("Starting health monitor...")
        self.is_running = True
        self.monitor_thread = threading.Thread(target=self._monitor_loop, daemon=True)
        self.monitor_thread.start()
    
    def stop_monitoring(self):
        """모니터링 중지"""
        if not self.is_running:
            return
        
        logger.info("Stopping health monitor...")
        self.is_running = False
        if self.monitor_thread:
            self.monitor_thread.join(timeout=10)
    
    def add_callback(self, callback: Callable[[Dict[str, Any]], None]):
        """상태 변경 콜백 추가"""
        self.callbacks.append(callback)
    
    def get_current_status(self) -> Dict[str, Any]:
        """현재 시스템 상태 반환"""
        checker = SystemChecker()
        return checker.run_full_diagnostic()
    
    def get_health_history(self, hours: int = 24) -> List[Dict[str, Any]]:
        """상태 히스토리 반환"""
        cutoff_time = time.time() - (hours * 3600)
        return [
            entry for entry in self.health_history 
            if entry['timestamp'] >= cutoff_time
        ]
    
    def _monitor_loop(self):
        """모니터링 루프"""
        while self.is_running:
            try:
                start_time = time.time()
                
                # 시스템 상태 확인
                health_status = self.get_current_status()
                self.last_check = health_status
                
                # 히스토리에 추가
                self._add_to_history(health_status)
                
                # 알림 확인
                alerts = self._check_alerts(health_status)
                if alerts:
                    self._process_alerts(alerts, health_status)
                
                # 콜백 실행
                for callback in self.callbacks:
                    try:
                        callback(health_status)
                    except Exception as e:
                        logger.error(f"Health monitor callback error: {e}")
                
                # 다음 확인까지 대기
                elapsed = time.time() - start_time
                sleep_time = max(0, self.config['check_interval'] - elapsed)
                
                logger.debug(f"Health check completed in {elapsed:.2f}s, sleeping {sleep_time:.1f}s")
                time.sleep(sleep_time)
                
            except Exception as e:
                logger.error(f"Health monitor error: {e}")
                time.sleep(60)  # 에러 발생 시 1분 대기
    
    def _add_to_history(self, health_status: Dict[str, Any]):
        """상태 히스토리에 추가"""
        # 간소화된 상태 정보만 저장
        summary = {
            'timestamp': health_status['timestamp'],
            'overall_status': health_status['overall_status'],
            'critical_issues_count': len(health_status['critical_issues']),
            'warnings_count': len(health_status['warnings']),
            'checks_summary': {}
        }
        
        # 각 체크 결과 요약
        for check_name, check_result in health_status.get('checks', {}).items():
            summary['checks_summary'][check_name] = check_result.get('status', 'unknown')
        
        self.health_history.append(summary)
        
        # 오래된 히스토리 정리
        cutoff_time = time.time() - (self.config['health_retention_days'] * 24 * 3600)
        self.health_history = [
            entry for entry in self.health_history 
            if entry['timestamp'] >= cutoff_time
        ]
    
    def _check_alerts(self, health_status: Dict[str, Any]) -> List[Dict[str, Any]]:
        """알림 조건 확인"""
        alerts = []
        thresholds = self.config['alert_thresholds']
        
        # 전체 시스템 상태 확인
        overall_status = health_status['overall_status']
        if overall_status == 'critical':
            alerts.append({
                'type': 'system_critical',
                'severity': 'critical',
                'message': f'System status is critical: {len(health_status["critical_issues"])} critical issues',
                'details': health_status['critical_issues'][:5]  # 상위 5개만
            })
        
        # 개별 체크 결과 확인
        checks = health_status.get('checks', {})
        
        # 스토리지 확인
        storage_check = checks.get('storage', {})
        if storage_check.get('status') == 'critical_error':
            storage_details = storage_check.get('details', {})
            disk_space = storage_details.get('disk_space', {})
            free_gb = disk_space.get('free_gb', 0)
            
            if free_gb < thresholds['disk_space_gb']:
                alerts.append({
                    'type': 'low_disk_space',
                    'severity': 'critical',
                    'message': f'Low disk space: {free_gb:.1f}GB remaining',
                    'details': disk_space
                })
        
        # FFmpeg 확인
        ffmpeg_check = checks.get('ffmpeg', {})
        if ffmpeg_check.get('status') == 'critical_error':
            alerts.append({
                'type': 'ffmpeg_unavailable',
                'severity': 'critical',
                'message': 'FFmpeg is not available or not working',
                'details': ffmpeg_check.get('issues', [])
            })
        
        # TTS 서비스 확인
        tts_check = checks.get('tts_service', {})
        tts_details = tts_check.get('details', {})
        if tts_details.get('service_status') == 'not_accessible':
            alerts.append({
                'type': 'tts_service_down',
                'severity': 'warning',
                'message': 'TTS service is not accessible',
                'details': {'error': tts_details.get('service_error', 'Unknown error')}
            })
        
        # GPU 가속 상태 확인
        gpu_check = checks.get('gpu', {})
        if gpu_check.get('status') == 'warning':
            gpu_details = gpu_check.get('details', {})
            if not gpu_details.get('working_hw_encoders', []):
                alerts.append({
                    'type': 'gpu_acceleration_unavailable',
                    'severity': 'info',
                    'message': 'GPU hardware acceleration not available, using CPU encoding',
                    'details': gpu_details
                })
        
        # 알림 쿨다운 확인
        alerts = self._filter_alerts_by_cooldown(alerts)
        
        return alerts
    
    def _filter_alerts_by_cooldown(self, alerts: List[Dict[str, Any]]) -> List[Dict[str, Any]]:
        """쿨다운 시간을 고려하여 알림 필터링"""
        cooldown_minutes = self.config['alert_cooldown_minutes']
        current_time = time.time()
        filtered_alerts = []
        
        for alert in alerts:
            alert_key = f"{alert['type']}:{alert['severity']}"
            
            # 최근 알림 히스토리에서 동일한 알림 찾기
            recent_alert = None
            for hist_alert in reversed(self.alert_history):
                if hist_alert['key'] == alert_key:
                    recent_alert = hist_alert
                    break
            
            # 쿨다운 확인
            if recent_alert is None:
                # 처음 발생하는 알림
                filtered_alerts.append(alert)
            else:
                time_diff = current_time - recent_alert['timestamp']
                if time_diff > (cooldown_minutes * 60):
                    # 쿨다운 시간이 지남
                    filtered_alerts.append(alert)
                else:
                    logger.debug(f"Alert {alert_key} is in cooldown ({time_diff/60:.1f} minutes)")
        
        return filtered_alerts
    
    def _process_alerts(self, alerts: List[Dict[str, Any]], health_status: Dict[str, Any]):
        """알림 처리"""
        for alert in alerts:
            alert_key = f"{alert['type']}:{alert['severity']}"
            
            # 알림 히스토리에 추가
            self.alert_history.append({
                'key': alert_key,
                'timestamp': time.time(),
                'alert': alert
            })
            
            logger.warning(f"ALERT [{alert['severity'].upper()}] {alert['message']}")
            
            # 이메일 알림
            if self.config['alerts']['email']['enabled']:
                self._send_email_alert(alert, health_status)
            
            # 웹훅 알림
            if self.config['alerts']['webhook']['enabled']:
                self._send_webhook_alert(alert, health_status)
        
        # 알림 히스토리 정리 (24시간만 보관)
        cutoff_time = time.time() - (24 * 3600)
        self.alert_history = [
            entry for entry in self.alert_history 
            if entry['timestamp'] >= cutoff_time
        ]
    
    def _send_email_alert(self, alert: Dict[str, Any], health_status: Dict[str, Any]):
        """이메일 알림 발송"""
        try:
            email_config = self.config['alerts']['email']
            
            # 메시지 구성
            msg = MIMEMultipart()
            msg['From'] = email_config['username']
            msg['To'] = ', '.join(email_config['recipients'])
            msg['Subject'] = f"[{alert['severity'].upper()}] System Health Alert"
            
            # 메시지 본문
            body = self._format_alert_message(alert, health_status)
            msg.attach(MIMEText(body, 'plain', 'utf-8'))
            
            # SMTP 연결 및 발송
            with smtplib.SMTP(email_config['smtp_server'], email_config['smtp_port']) as server:
                server.starttls()
                server.login(email_config['username'], email_config['password'])
                server.send_message(msg)
            
            logger.info(f"Email alert sent for {alert['type']}")
            
        except Exception as e:
            logger.error(f"Failed to send email alert: {e}")
    
    def _send_webhook_alert(self, alert: Dict[str, Any], health_status: Dict[str, Any]):
        """웹훅 알림 발송"""
        try:
            import requests
            
            webhook_config = self.config['alerts']['webhook']
            
            payload = {
                'timestamp': datetime.now().isoformat(),
                'alert': alert,
                'system_status': {
                    'overall_status': health_status['overall_status'],
                    'critical_issues_count': len(health_status['critical_issues']),
                    'warnings_count': len(health_status['warnings'])
                }
            }
            
            response = requests.post(
                webhook_config['url'],
                json=payload,
                headers=webhook_config.get('headers', {}),
                timeout=30
            )
            
            response.raise_for_status()
            logger.info(f"Webhook alert sent for {alert['type']}")
            
        except Exception as e:
            logger.error(f"Failed to send webhook alert: {e}")
    
    def _format_alert_message(self, alert: Dict[str, Any], health_status: Dict[str, Any]) -> str:
        """알림 메시지 포맷팅"""
        lines = [
            f"=== System Health Alert ===",
            f"Time: {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}",
            f"Severity: {alert['severity'].upper()}",
            f"Type: {alert['type']}",
            f"Message: {alert['message']}",
            ""
        ]
        
        if alert.get('details'):
            lines.append("Details:")
            if isinstance(alert['details'], list):
                for detail in alert['details']:
                    lines.append(f"  - {detail}")
            elif isinstance(alert['details'], dict):
                for key, value in alert['details'].items():
                    lines.append(f"  {key}: {value}")
            else:
                lines.append(f"  {alert['details']}")
            lines.append("")
        
        lines.extend([
            f"Overall System Status: {health_status['overall_status'].upper()}",
            f"Critical Issues: {len(health_status['critical_issues'])}",
            f"Warnings: {len(health_status['warnings'])}",
            "",
            "For more details, check the system logs."
        ])
        
        return "\n".join(lines)
    
    def generate_health_report(self, hours: int = 24) -> Dict[str, Any]:
        """상태 리포트 생성"""
        history = self.get_health_history(hours)
        current_status = self.last_check or self.get_current_status()
        
        # 통계 계산
        if history:
            status_counts = {}
            for entry in history:
                status = entry['overall_status']
                status_counts[status] = status_counts.get(status, 0) + 1
            
            avg_critical = sum(entry['critical_issues_count'] for entry in history) / len(history)
            avg_warnings = sum(entry['warnings_count'] for entry in history) / len(history)
        else:
            status_counts = {}
            avg_critical = 0
            avg_warnings = 0
        
        # 최근 알림
        recent_alerts = [
            entry for entry in self.alert_history 
            if entry['timestamp'] >= (time.time() - hours * 3600)
        ]
        
        return {
            'report_period_hours': hours,
            'generated_at': time.time(),
            'current_status': current_status['overall_status'],
            'history_summary': {
                'total_checks': len(history),
                'status_distribution': status_counts,
                'average_critical_issues': round(avg_critical, 2),
                'average_warnings': round(avg_warnings, 2)
            },
            'recent_alerts': {
                'total': len(recent_alerts),
                'by_type': self._count_alerts_by_type(recent_alerts),
                'by_severity': self._count_alerts_by_severity(recent_alerts)
            },
            'current_issues': {
                'critical': current_status.get('critical_issues', []),
                'warnings': current_status.get('warnings', [])[:10]  # 상위 10개만
            }
        }
    
    def _count_alerts_by_type(self, alerts: List[Dict[str, Any]]) -> Dict[str, int]:
        """알림을 타입별로 집계"""
        counts = {}
        for alert_entry in alerts:
            alert_type = alert_entry['alert']['type']
            counts[alert_type] = counts.get(alert_type, 0) + 1
        return counts
    
    def _count_alerts_by_severity(self, alerts: List[Dict[str, Any]]) -> Dict[str, int]:
        """알림을 심각도별로 집계"""
        counts = {}
        for alert_entry in alerts:
            severity = alert_entry['alert']['severity']
            counts[severity] = counts.get(severity, 0) + 1
        return counts

def save_health_report(monitor: HealthMonitor, output_path: str = None) -> str:
    """상태 리포트를 파일로 저장"""
    if output_path is None:
        output_path = f"health_report_{int(time.time())}.json"
    
    report = monitor.generate_health_report()
    
    with open(output_path, 'w', encoding='utf-8') as f:
        json.dump(report, f, indent=2, ensure_ascii=False, default=str)
    
    return output_path

if __name__ == "__main__":
    import argparse
    
    parser = argparse.ArgumentParser(description='Health Monitor')
    parser.add_argument('--config', '-c', help='Configuration file path')
    parser.add_argument('--daemon', '-d', action='store_true', help='Run as daemon')
    parser.add_argument('--report', '-r', action='store_true', help='Generate report and exit')
    parser.add_argument('--hours', type=int, default=24, help='Report period in hours')
    
    args = parser.parse_args()
    
    # 로깅 설정
    logging.basicConfig(
        level=logging.INFO,
        format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
    )
    
    # 설정 로드
    config = None
    if args.config and Path(args.config).exists():
        with open(args.config, 'r') as f:
            config = json.load(f)
    
    monitor = HealthMonitor(config)
    
    if args.report:
        # 리포트 생성 후 종료
        report_path = save_health_report(monitor)
        print(f"Health report saved to: {report_path}")
        
        report = monitor.generate_health_report(args.hours)
        print(f"\nCurrent Status: {report['current_status'].upper()}")
        print(f"Recent Alerts: {report['recent_alerts']['total']}")
        
    elif args.daemon:
        # 데몬 모드 실행
        try:
            monitor.start_monitoring()
            logger.info("Health monitor started. Press Ctrl+C to stop.")
            
            while True:
                time.sleep(1)
                
        except KeyboardInterrupt:
            logger.info("Shutting down health monitor...")
            monitor.stop_monitoring()
            
    else:
        # 단일 체크 후 종료
        status = monitor.get_current_status()
        print(f"System Status: {status['overall_status'].upper()}")
        print(f"Critical Issues: {len(status['critical_issues'])}")
        print(f"Warnings: {len(status['warnings'])}")
        
        if status['critical_issues']:
            print("\nCritical Issues:")
            for issue in status['critical_issues'][:5]:
                print(f"  - {issue}")
        
        exit(0 if status['overall_status'] != 'critical' else 1)
