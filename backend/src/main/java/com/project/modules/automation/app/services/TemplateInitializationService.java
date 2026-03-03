package com.project.modules.automation.app.services;

import com.project.modules.automation.adapter.persistence.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Service;

@Service
public class TemplateInitializationService implements CommandLineRunner {

    private final ScriptTemplateJpaRepository scriptTemplateRepo;
    private final TtsTemplateJpaRepository ttsTemplateRepo;
    private final VideoTemplateJpaRepository videoTemplateRepo;

    public TemplateInitializationService(
            ScriptTemplateJpaRepository scriptTemplateRepo,
            TtsTemplateJpaRepository ttsTemplateRepo,
            VideoTemplateJpaRepository videoTemplateRepo) {
        this.scriptTemplateRepo = scriptTemplateRepo;
        this.ttsTemplateRepo = ttsTemplateRepo;
        this.videoTemplateRepo = videoTemplateRepo;
    }

    @Override
    public void run(String... args) throws Exception {
        initializeDefaultTemplates();
    }

    private void initializeDefaultTemplates() {
        System.out.println("템플릿 시스템 초기화 중...");

        // Script Templates 초기화
        initializeScriptTemplates();
        
        // TTS Templates 초기화
        initializeTtsTemplates();
        
        // Video Templates 초기화
        initializeVideoTemplates();

        System.out.println("템플릿 시스템 초기화 완료!");
    }

    private void initializeScriptTemplates() {
        if (scriptTemplateRepo.count() == 0) {
            System.out.println("기본 스크립트 템플릿 생성 중...");

            // 코믹 숏폼 템플릿
            ScriptTemplateEntity comicShort = new ScriptTemplateEntity();
            comicShort.setName("comic-short");
            comicShort.setStyle("comic");
            comicShort.setLength("short");
            comicShort.setTargetAudience("20-34 코미디 팬");
            comicShort.setDescription("코믹하고 재미있는 숏폼 영상을 위한 스크립트 템플릿");
            comicShort.setGuidance("""
                당신은 코믹 숏폼 영상 스크립트 작성 전문가입니다.
                
                주어진 입력을 바탕으로 다음 구조의 스크립트를 생성하세요:
                1. 인트로 (후킹 2문장)
                2. 전개 (3개 장면 전개)
                3. 반전 (코믹 트위스트)
                4. 결말 (CTA + 다음편 예고)
                
                톤: 친근하고 유머러스
                길이: 60-90초 분량
                금지어: 욕설, 정치적 표현
                """);
            comicShort.setSamplePayloadJson("""
                {
                  "meta": { "videoId": "abc123", "style": "comic", "length": "short" },
                  "sources": { 
                    "title": "이 영상 제목", 
                    "summary": "요약 5~7줄", 
                    "topComments": [{ "text": "댓글1", "sentiment": "positive", "score": 0.91 }] 
                  },
                  "constraints": { "forbidden": ["금칙어1"], "targetAudience": "20-34 코미디 팬" }
                }
                """);

            scriptTemplateRepo.save(comicShort);

            // 뉴스 롱폼 템플릿
            ScriptTemplateEntity newsLong = new ScriptTemplateEntity();
            newsLong.setName("news-long");
            newsLong.setStyle("news");
            newsLong.setLength("long");
            newsLong.setTargetAudience("25-50 시사관심층");
            newsLong.setDescription("정보 전달형 뉴스 롱폼 영상을 위한 스크립트 템플릿");
            newsLong.setGuidance("""
                당신은 뉴스 해설 영상 스크립트 작성 전문가입니다.
                
                주어진 입력을 바탕으로 다음 구조의 스크립트를 생성하세요:
                1. 개요 (핵심 내용 요약)
                2. 배경 설명
                3. 상세 분석
                4. 영향 및 전망
                5. 마무리 (핵심 재요약)
                
                톤: 객관적이고 신뢰성 있는
                길이: 5-8분 분량
                """);
            newsLong.setSamplePayloadJson("""
                {
                  "meta": { "videoId": "news456", "style": "news", "length": "long" },
                  "sources": { 
                    "title": "뉴스 제목", 
                    "summary": "뉴스 요약", 
                    "topComments": [] 
                  },
                  "constraints": { "forbidden": ["편향적 표현"], "targetAudience": "25-50 시사관심층" }
                }
                """);

            scriptTemplateRepo.save(newsLong);

            // YouTube 쇼츠 바이럴 템플릿
            ScriptTemplateEntity youtubeShorts = new ScriptTemplateEntity();
            youtubeShorts.setName("youtube-shorts-viral");
            youtubeShorts.setStyle("viral");
            youtubeShorts.setLength("short");
            youtubeShorts.setTargetAudience("10-30 소셜미디어 유저");
            youtubeShorts.setDescription("유튜브 쇼츠용 바이럴 콘텐츠 스크립트 템플릿");
            youtubeShorts.setGuidance("""
                다음 Reddit 콘텐츠를 30-60초 분량의 매력적인 YouTube Shorts 대본으로 작성해주세요.

                요구사항:
                1. 첫 3초 안에 시청자의 관심을 끌 수 있는 강력한 훅(Hook) 만들기
                2. 핵심 스토리를 명확하고 간결하게 전달  
                3. 감정적 몰입을 유도하는 스토리텔링
                4. 마지막에 구독/좋아요를 자연스럽게 유도
                5. 자막용으로 적합한 짧은 문장 구조

                형식: [시간] 내레이션 내용
                톤앤매너: 친근하고 재미있게, 과장법 적절히 활용
                """);
            youtubeShorts.setSamplePayloadJson("""
                {
                  "meta": { "videoId": "shorts789", "style": "viral", "length": "short" },
                  "sources": { 
                    "title": "제목", 
                    "summary": "요약", 
                    "topComments": [{"text": "댓글", "sentiment": "positive"}]
                  },
                  "constraints": { "forbidden": ["부적절한 표현"], "targetAudience": "10-30 소셜미디어 유저" }
                }
                """);
            scriptTemplateRepo.save(youtubeShorts);

            // 교육용 콘텐츠 템플릿  
            ScriptTemplateEntity educational = new ScriptTemplateEntity();
            educational.setName("educational-content");
            educational.setStyle("educational");
            educational.setLength("medium");
            educational.setTargetAudience("학생 및 직장인");
            educational.setDescription("정보 전달 중심의 교육적 콘텐츠 대본 템플릿");
            educational.setGuidance("""
                다음 Reddit 콘텐츠의 내용을 교육적 가치가 높은 콘텐츠로 재구성해주세요.

                요구사항:
                1. 명확한 학습 목표 제시
                2. 단계별 설명과 예시 포함
                3. 시청자의 이해를 돕는 질문과 답변 형식
                4. 핵심 포인트 정리
                5. 실생활 적용 방법 제시

                구조:
                - 인트로 (문제 제기)
                - 본론 (해결 과정)  
                - 결론 (핵심 요약 및 적용)
                """);
            educational.setSamplePayloadJson("""
                {
                  "meta": { "videoId": "edu123", "style": "educational", "length": "medium" },
                  "sources": { 
                    "title": "제목", 
                    "summary": "요약",
                    "topComments": []
                  },
                  "constraints": { "forbidden": [], "targetAudience": "학생 및 직장인" }
                }
                """);
            scriptTemplateRepo.save(educational);

            // 스토리텔링 대본 템플릿
            ScriptTemplateEntity storytelling = new ScriptTemplateEntity();
            storytelling.setName("story-narrative");
            storytelling.setStyle("narrative");
            storytelling.setLength("long");
            storytelling.setTargetAudience("스토리 애호가");
            storytelling.setDescription("몰입감 있는 내러티브 중심 대본 템플릿");
            storytelling.setGuidance("""
                다음 Reddit 콘텐츠를 몰입감 있는 스토리로 재구성해주세요.

                요구사항:
                1. 영화적 구성 (발단-전개-위기-절정-결말)
                2. 생생한 묘사와 감정 표현
                3. 등장인물의 심리 상태 묘사
                4. 긴장감과 호기심 유발
                5. 교훈이나 메시지 전달

                스타일: 소설적 문체, 감성적 어조, 몰입형 서술
                """);
            storytelling.setSamplePayloadJson("""
                {
                  "meta": { "videoId": "story456", "style": "narrative", "length": "long" },
                  "sources": { 
                    "title": "제목", 
                    "summary": "요약",
                    "topComments": []
                  },
                  "constraints": { "forbidden": [], "targetAudience": "스토리 애호가" }
                }
                """);
            scriptTemplateRepo.save(storytelling);

            // 리액션 코멘터리 템플릿
            ScriptTemplateEntity reaction = new ScriptTemplateEntity();
            reaction.setName("reaction-commentary");
            reaction.setStyle("commentary");
            reaction.setLength("medium");
            reaction.setTargetAudience("반응형 콘텐츠 시청자");
            reaction.setDescription("진행자의 반응과 코멘트 중심 대본 템플릿");
            reaction.setGuidance("""
                다음 Reddit 콘텐츠에 대한 리액션 코멘터리 대본을 작성해주세요.

                요구사항:
                1. 자연스러운 첫 반응과 감정 표현
                2. 내용에 대한 분석과 해석
                3. 개인적 경험이나 의견 추가
                4. 시청자와의 소통 ("여러분은 어떻게 생각하세요?", "댓글로 알려주세요" 등)
                5. 유머러스한 코멘트와 적절한 농담

                톤: 친구와 대화하는 듯한 편안하고 자연스러운 말투
                """);
            reaction.setSamplePayloadJson("""
                {
                  "meta": { "videoId": "react789", "style": "commentary", "length": "medium" },
                  "sources": { 
                    "title": "제목", 
                    "summary": "요약",
                    "topComments": []
                  },
                  "constraints": { "forbidden": [], "targetAudience": "반응형 콘텐츠 시청자" }
                }
                """);
            scriptTemplateRepo.save(reaction);

            System.out.println("스크립트 템플릿 6개 생성 완료");
        }
    }

    private void initializeTtsTemplates() {
        if (ttsTemplateRepo.count() == 0) {
            System.out.println("기본 TTS 템플릿 생성 중...");

            // MeloTTS 한국어 표준 여성
            TtsTemplateEntity meloKoFemale = new TtsTemplateEntity();
            meloKoFemale.setName("melo_ko_standard_f");
            meloKoFemale.setDescription("MeloTTS 한국어 표준 여성 목소리 (빠른 작업용)");
            meloKoFemale.setVoicePreset("melo:ko_standard_f");
            meloKoFemale.setLanguage("ko");
            meloKoFemale.setGender("female");
            meloKoFemale.setSampleRate(24000);
            meloKoFemale.setSpeed(1.02);
            meloKoFemale.setPitch(0.0);
            meloKoFemale.setNormalizeLufs(-16);
            meloKoFemale.setYamlConfig("""
                engine: "melo"
                voice: "ko_standard_f"
                sample_rate: 24000
                normalize_lufs: -16
                speed: 1.02
                pitch: 0.0
                language: "ko"
                gender: "female"
                enable_preprocessing: true
                """);
            ttsTemplateRepo.save(meloKoFemale);

            // MeloTTS 한국어 표준 남성
            TtsTemplateEntity meloKoMale = new TtsTemplateEntity();
            meloKoMale.setName("melo_ko_standard_m");
            meloKoMale.setDescription("MeloTTS 한국어 표준 남성 목소리 (뉴스/해설용)");
            meloKoMale.setVoicePreset("melo:ko_standard_m");
            meloKoMale.setLanguage("ko");
            meloKoMale.setGender("male");
            meloKoMale.setSampleRate(24000);
            meloKoMale.setSpeed(1.0);
            meloKoMale.setPitch(-0.1);
            meloKoMale.setNormalizeLufs(-16);
            meloKoMale.setYamlConfig("""
                engine: "melo"
                voice: "ko_standard_m"
                sample_rate: 24000
                normalize_lufs: -16
                speed: 1.0
                pitch: -0.1
                language: "ko"
                gender: "male"
                enable_preprocessing: true
                """);
            ttsTemplateRepo.save(meloKoMale);

            // OpenVoice V2 한국어 감정 여성 - 차분함
            TtsTemplateEntity openvoiceKFemaleCalm = new TtsTemplateEntity();
            openvoiceKFemaleCalm.setName("openvoice_k_female_calm");
            openvoiceKFemaleCalm.setDescription("OpenVoice V2 한국어 여성 차분한 목소리 (클로닝/감정 표현)");
            openvoiceKFemaleCalm.setVoicePreset("openvoice:k-female-a:calm");
            openvoiceKFemaleCalm.setLanguage("ko");
            openvoiceKFemaleCalm.setGender("female");
            openvoiceKFemaleCalm.setSampleRate(24000);
            openvoiceKFemaleCalm.setSpeed(1.0);
            openvoiceKFemaleCalm.setPitch(0.0);
            openvoiceKFemaleCalm.setNormalizeLufs(-16);
            openvoiceKFemaleCalm.setYamlConfig("""
                engine: "openvoice"
                voice: "k-female-a"
                style: "calm"
                sample_rate: 24000
                normalize_lufs: -16
                speed: 1.0
                pitch: 0.0
                language: "ko"
                gender: "female"
                enable_preprocessing: true
                """);
            ttsTemplateRepo.save(openvoiceKFemaleCalm);

            // OpenVoice V2 한국어 감정 여성 - 밝음
            TtsTemplateEntity openvoiceKFemaleHappy = new TtsTemplateEntity();
            openvoiceKFemaleHappy.setName("openvoice_k_female_happy");
            openvoiceKFemaleHappy.setDescription("OpenVoice V2 한국어 여성 밝은 목소리 (코미디/유튜브)");
            openvoiceKFemaleHappy.setVoicePreset("openvoice:k-female-a:happy");
            openvoiceKFemaleHappy.setLanguage("ko");
            openvoiceKFemaleHappy.setGender("female");
            openvoiceKFemaleHappy.setSampleRate(24000);
            openvoiceKFemaleHappy.setSpeed(1.0);
            openvoiceKFemaleHappy.setPitch(0.0);
            openvoiceKFemaleHappy.setNormalizeLufs(-16);
            openvoiceKFemaleHappy.setYamlConfig("""
                engine: "openvoice"
                voice: "k-female-a"
                style: "happy"
                sample_rate: 24000
                normalize_lufs: -16
                speed: 1.0
                pitch: 0.0
                language: "ko"
                gender: "female"
                enable_preprocessing: true
                """);
            ttsTemplateRepo.save(openvoiceKFemaleHappy);

            // OpenVoice V2 한국어 남성
            TtsTemplateEntity openvoiceKMale = new TtsTemplateEntity();
            openvoiceKMale.setName("openvoice_k_male_calm");
            openvoiceKMale.setDescription("OpenVoice V2 한국어 남성 차분한 목소리 (전문적/설명)");
            openvoiceKMale.setVoicePreset("openvoice:k-male-a:calm");
            openvoiceKMale.setLanguage("ko");
            openvoiceKMale.setGender("male");
            openvoiceKMale.setSampleRate(24000);
            openvoiceKMale.setSpeed(1.0);
            openvoiceKMale.setPitch(0.0);
            openvoiceKMale.setNormalizeLufs(-16);
            openvoiceKMale.setYamlConfig("""
                engine: "openvoice"
                voice: "k-male-a"
                style: "calm"
                sample_rate: 24000
                normalize_lufs: -16
                speed: 1.0
                pitch: 0.0
                language: "ko"
                gender: "male"
                enable_preprocessing: true
                """);
            ttsTemplateRepo.save(openvoiceKMale);

            System.out.println("Korean TTS 템플릿 5개 생성 완료 (MeloTTS 2개 + OpenVoice V2 3개)");
        }
    }

    private void initializeVideoTemplates() {
        System.out.println("비디오 템플릿 초기화 중...");
        
        // 각 템플릿을 개별적으로 확인하여 중복 생성 방지
        createVideoTemplateIfNotExists("youtube_1080p_standard");
        createVideoTemplateIfNotExists("youtube_shorts_comic");
        createVideoTemplateIfNotExists("instagram_square_1080");
        createVideoTemplateIfNotExists("tiktok_vertical_1080");
        
        System.out.println("비디오 템플릿 초기화 완료");
    }
    
    private void createVideoTemplateIfNotExists(String templateName) {
        if (videoTemplateRepo.existsByName(templateName)) {
            System.out.println("비디오 템플릿 이미 존재함: " + templateName);
            return;
        }
        
        try {
            if ("youtube_1080p_standard".equals(templateName)) {
                System.out.println("기본 비디오 템플릿 생성 중: " + templateName);
                
                // YouTube 1080p 표준
                VideoTemplateEntity youtubeStandard = new VideoTemplateEntity();
                youtubeStandard.setName("youtube_1080p_standard");
                youtubeStandard.setDescription("YouTube 1080p 표준 템플릿");
                youtubeStandard.setResolution("1080p");
                youtubeStandard.setPlatform("youtube");
                youtubeStandard.setAspectRatio("16:9");
                youtubeStandard.setTargetDuration(300);
                youtubeStandard.setRenderPreset("YouTube_1080p");
                youtubeStandard.setCodecPreset("H264");
                youtubeStandard.setBitrate(8000);
                youtubeStandard.setHasSubtitles(true);
                youtubeStandard.setFontFamily("Pretendard");
                youtubeStandard.setFontSize(48);
                youtubeStandard.setCaptionStyle("bottom");
                youtubeStandard.setTemplateJson("""
                    {
                      "name": "youtube_1080p_standard",
                      "structure": ["intro", "body", "outro"],
                      "subtitles": true,
                      "renderPreset": "YouTube_1080p",
                      "overlay": {
                        "captions": {
                          "font": "Pretendard",
                          "size": 48,
                          "position": "bottom",
                          "color": "#FFFFFF",
                          "background": "rgba(0,0,0,0.7)"
                        }
                      },
                      "audio": {
                        "ducking": true,
                        "backgroundMusic": true,
                        "musicVolume": 0.3
                      }
                    }
                    """);
                    
                videoTemplateRepo.save(youtubeStandard);
                System.out.println("비디오 템플릿 생성 완료: " + templateName);
                
            } else if ("youtube_shorts_comic".equals(templateName)) {
                System.out.println("기본 비디오 템플릿 생성 중: " + templateName);
                
                // YouTube Shorts 코믹
                VideoTemplateEntity youtubeShortsComic = new VideoTemplateEntity();
                youtubeShortsComic.setName("youtube_shorts_comic");
                youtubeShortsComic.setDescription("YouTube Shorts 코믹 템플릿");
                youtubeShortsComic.setResolution("1080p");
                youtubeShortsComic.setPlatform("youtube_shorts");
                youtubeShortsComic.setAspectRatio("9:16");
                youtubeShortsComic.setTargetDuration(60);
                youtubeShortsComic.setRenderPreset("YouTube_Shorts");
                youtubeShortsComic.setCodecPreset("H264");
                youtubeShortsComic.setBitrate(12000);
                youtubeShortsComic.setHasSubtitles(true);
                youtubeShortsComic.setFontFamily("Pretendard");
                youtubeShortsComic.setFontSize(64);
                youtubeShortsComic.setCaptionStyle("center");
                youtubeShortsComic.setTemplateJson("""
                    {
                      "name": "youtube_shorts_comic",
                      "structure": ["hook", "body", "twist", "cta"],
                      "subtitles": true,
                      "renderPreset": "YouTube_Shorts",
                      "overlay": {
                        "captions": {
                          "font": "Pretendard",
                          "size": 64,
                          "position": "center",
                          "color": "#FFFFFF",
                          "background": "rgba(0,0,0,0.8)",
                          "animation": "typewriter"
                        },
                        "effects": ["zoom", "transitions"]
                      },
                      "audio": {
                        "ducking": true,
                        "sfx": true,
                        "energeticMusic": true
                      }
                    }
                    """);
                    
                videoTemplateRepo.save(youtubeShortsComic);
                System.out.println("비디오 템플릿 생성 완료: " + templateName);

            } else if ("instagram_square_1080".equals(templateName)) {
                System.out.println("기본 비디오 템플릿 생성: " + templateName);
                VideoTemplateEntity instaSquare = new VideoTemplateEntity();
                instaSquare.setName("instagram_square_1080");
                instaSquare.setDescription("Instagram 1:1 1080x1080 템플릿");
                instaSquare.setResolution("1080x1080");
                instaSquare.setPlatform("instagram");
                instaSquare.setAspectRatio("1:1");
                instaSquare.setTargetDuration(90);
                instaSquare.setRenderPreset("Instagram_Square");
                instaSquare.setCodecPreset("H264");
                instaSquare.setBitrate(8000);
                instaSquare.setHasSubtitles(true);
                instaSquare.setFontFamily("Noto Sans KR");
                instaSquare.setFontSize(56);
                instaSquare.setCaptionStyle("center");
                instaSquare.setTemplateJson("""
                  {
                    "name": "instagram_square_1080",
                    "structure": ["intro", "body", "outro"],
                    "subtitles": true,
                    "renderPreset": "Instagram_Square",
                    "overlay": { "captions": { "font": "Noto Sans KR", "size": 56, "position": "center", "color": "#FFF", "background": "rgba(0,0,0,0.6)" } },
                    "audio": { "ducking": true, "musicVolume": 0.25 }
                  }
                """);
                videoTemplateRepo.save(instaSquare);
                System.out.println("비디오 템플릿 생성 완료: " + templateName);

            } else if ("tiktok_vertical_1080".equals(templateName)) {
                System.out.println("기본 비디오 템플릿 생성: " + templateName);
                VideoTemplateEntity tiktok = new VideoTemplateEntity();
                tiktok.setName("tiktok_vertical_1080");
                tiktok.setDescription("TikTok 9:16 1080x1920 템플릿");
                tiktok.setResolution("1080x1920");
                tiktok.setPlatform("tiktok");
                tiktok.setAspectRatio("9:16");
                tiktok.setTargetDuration(60);
                tiktok.setRenderPreset("TikTok_Vertical");
                tiktok.setCodecPreset("H264");
                tiktok.setBitrate(10000);
                tiktok.setHasSubtitles(true);
                tiktok.setFontFamily("Noto Sans KR");
                tiktok.setFontSize(64);
                tiktok.setCaptionStyle("bottom");
                tiktok.setTemplateJson("""
                  {
                    "name": "tiktok_vertical_1080",
                    "structure": ["hook", "body", "cta"],
                    "subtitles": true,
                    "renderPreset": "TikTok_Vertical",
                    "overlay": { "captions": { "font": "Noto Sans KR", "size": 64, "position": "bottom", "color": "#FFF", "background": "rgba(0,0,0,0.5)" } },
                    "audio": { "ducking": true, "energeticMusic": true }
                  }
                """);
                videoTemplateRepo.save(tiktok);
                System.out.println("비디오 템플릿 생성 완료: " + templateName);
            }
            
        } catch (Exception e) {
            System.err.println("비디오 템플릿 생성 실패: " + templateName + ", 오류: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
