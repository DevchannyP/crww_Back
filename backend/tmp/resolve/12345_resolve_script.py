#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""DaVinci Resolve 자동화 스크립트"""
# 생성일: 2026-01-14T23:01:56.8689472
# 세션 ID: 12345

import sys
import os
from pathlib import Path
try:
    import DaVinciResolveScript as dvr_script
except ImportError:
    print('DaVinci Resolve API를 찾을 수 없습니다.')
    sys.exit(1)

def create_project():
    """DaVinci Resolve 프로젝트 생성 및 구성"""
    try:
        # DaVinci Resolve 연결
        resolve = dvr_script.scriptapp('Resolve')
        if not resolve:
            print('DaVinci Resolve에 연결할 수 없습니다.')
            return False

        # 프로젝트 생성
        project_manager = resolve.GetProjectManager()
        project_name = 'Cat_20260114_12345'
        project = project_manager.CreateProject(project_name)
        if not project:
            project = project_manager.LoadProject(project_name)
        if not project:
            print(f'프로젝트 생성/로드 실패: {project_name}')
            return False

        # 프로젝트 설정
        project.SetSetting('timelineResolutionWidth', '1080')
        project.SetSetting('timelineResolutionHeight', '1920')
        project.SetSetting('timelineFrameRate', '30')
        # 미디어 풀 및 타임라인 생성
        media_pool = project.GetMediaPool()
        root_folder = media_pool.GetRootFolder()
        timeline = media_pool.CreateEmptyTimeline('Title_Timeline')
        if not timeline:
            print('타임라인 생성 실패')
            return False

        # 미디어 임포트
        media_files = []
        if os.path.exists('C:/videos/sample.mp4'):
            media_files.append('C:/videos/sample.mp4')
        
        if media_files:
            imported_clips = media_pool.ImportMedia(media_files)
            print(f'임포트된 클립 수: {len(imported_clips) if imported_clips else 0}')
        else:
            print('임포트할 미디어 파일이 없습니다.')
            return False

        # 타임라인에 클립 배치
        project.SetCurrentTimeline(timeline)
        try:
            timeline.SetTrackCount('video', 2)
            timeline.SetTrackCount('audio', 4)
        except Exception as _:
            pass
        # 메인 비디오 클립 추가
        video_clips = [clip for clip in imported_clips if clip.GetClipProperty('File Path').endswith('.mp4') or clip.GetClipProperty('File Path').endswith('.mov')]
        if video_clips:
            timeline.InsertGeneratorIntoTimeline('Solid Color', 'Video 1', 0)
            media_pool.AppendToTimeline(video_clips[:1])
            print('메인 비디오 클립 추가 완료')

        # 자막 임포트
        subtitle_path = 'C:/videos/sample.srt'
        if os.path.exists(subtitle_path):
            try:
                timeline.ImportSubtitle(subtitle_path, 0)
                print('자막 임포트 완료')
            except Exception as e:
                print(f'자막 임포트 실패: {e}')

        # 씬별 효과 적용
        # 씬 1 - 타이틀 추가
        try:
            title_text = '{title}'
            # 간단한 텍스트 클립 추가 (실제 구현에서는 Fusion 타이틀 사용)
            timeline.InsertGeneratorIntoTimeline('Text', 'Video 2', 0)
            print(f'타이틀 추가: {title_text}')
        except Exception as e:
            print(f'타이틀 추가 실패: {e}')

        # 렌더 설정
        render_settings = {
            'TargetDir': os.path.abspath('tmp/renders/12345'),
            'CustomName': 'out_12345.mp4',
            'Format': 'mp4',
            'Codec': 'h264'
        }
        
        # 렌더 디렉토리 생성
        os.makedirs(render_settings['TargetDir'], exist_ok=True)
        
        # 렌더 설정 적용
        project.SetRenderSettings(render_settings)
        print('렌더 설정 완료')

        # 렌더 큐에 추가 (실제 렌더는 수동으로 시작)
        project.AddRenderJob()
        print('렌더 작업이 큐에 추가되었습니다.')
        
        # 자동 렌더 시작 (주석 해제하여 활성화)
        # project.StartRendering()
        # print('렌더 시작됨')

        # 프로젝트 DRP 내보내기
        try:
            export_dir = os.path.abspath('tmp/resolve_exports/12345')
            os.makedirs(export_dir, exist_ok=True)
            project_manager.ExportProject(project.GetName(), os.path.join(export_dir, project.GetName() + '.drp'))
            print('프로젝트 DRP 내보내기 완료')
        except Exception as e:
            print('DRP 내보내기 실패:', e)
        print(f'✅ DaVinci Resolve 프로젝트 생성 완료: {project_name}')
        return True

    except Exception as e:
        print(f'❌ DaVinci Resolve 프로젝트 생성 실패: {e}')
        import traceback
        traceback.print_exc()
        return False

if __name__ == '__main__':
    print('🚀 DaVinci Resolve 자동화 스크립트 실행 시작...')
    success = create_project()
    if success:
        print('🎉 스크립트 실행 완료!')
        sys.exit(0)
    else:
        print('❌ 스크립트 실행 실패')
        sys.exit(1)
