package com.project.modules.automation.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="reddit_posts")
public class RedditPostEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
  private String title;
  private String postUrl;
  @Column(length=2000) private String selfText;
  private String category; // Comedy, Gaming, Animals, Sports, News, Others
  private String subreddit;
  private Boolean hasVideo;
  private String downloadPath;
  private String transcriptPath;
  private Instant createdAt = Instant.now();
  
  // 확장 필드들
  private String redditId;
  private String author;
  private Long redditCreatedUtc;
  private Integer score;
  private Integer numComments;
  private Double upvoteRatio;
  private String sortType;
  private String timePeriod;
  private Integer videoDuration;
  private Integer videoWidth;
  private Integer videoHeight;
  private String videoUrl;
  @Column(columnDefinition="LONGTEXT") private String commentsJson; // 댓글 정보를 JSON으로 저장
  @Column(columnDefinition="LONGTEXT") private String commentAnalysisJson; // 댓글 분석 결과 (별점, 감정분석, 키워드)
  private String folderDate; // YYYYMMDD 형태로 다운로드된 날짜
  @Column(length=3000) private String gptGeneratedScript; // GPT가 생성한 대본
  
  // 새로운 필드들
  private Integer ups; // upvotes 수
  private Integer downs; // downvotes 수
  @Column(columnDefinition="LONGTEXT") private String awardsJson; // 어워드 정보를 JSON으로 저장
  private String linkFlairText; // 게시물 플레어
  @Column(length=2000) private String koreanSummary; // 한국어 요약
  
  // TTS/STT 파이프라인 관련 필드들
  private String ttsEnhancedPath; // TTS가 적용된 향상된 비디오 경로
  @Column(length=3000) private String davinciScript; // DaVinci Resolve 프로젝트 스크립트
  private String subtitlePath; // 생성된 자막 파일 경로
  private Boolean ttsProcessed = false; // TTS/STT 처리 완료 여부
  
  // 편집 자동화 관련 필드들
  private String finalEditedPath; // 최종 편집 완료된 비디오 경로
  private Boolean editingCompleted = false; // 편집 완료 여부
  private String editingOptions; // 편집 옵션 (JSON)
  private String finalVideoMetadata; // 최종 비디오 메타데이터 (JSON)
  
  // 파일 경로 관련 필드들
  private String videoPath; // 비디오 파일 경로
  private String audioPath; // 오디오 파일 경로
  private String thumbnailPath; // 썸네일 파일 경로

  public Long getId(){return id;} public void setId(Long id){this.id=id;}
  public String getTitle(){return title;} public void setTitle(String title){this.title=title;}
  public String getPostUrl(){return postUrl;} public void setPostUrl(String postUrl){this.postUrl=postUrl;}
  public String getSelfText(){return selfText;} public void setSelfText(String selfText){this.selfText=selfText;}
  public String getCategory(){return category;} public void setCategory(String category){this.category=category;}
  public String getSubreddit(){return subreddit;} public void setSubreddit(String subreddit){this.subreddit=subreddit;}
  public Boolean getHasVideo(){return hasVideo;} public void setHasVideo(Boolean hasVideo){this.hasVideo=hasVideo;}
  public String getDownloadPath(){return downloadPath;} public void setDownloadPath(String downloadPath){this.downloadPath=downloadPath;}
  public String getTranscriptPath(){return transcriptPath;} public void setTranscriptPath(String transcriptPath){this.transcriptPath=transcriptPath;}
  public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant createdAt){this.createdAt=createdAt;}
  
  // 확장 필드 getters/setters
  public String getRedditId(){return redditId;} public void setRedditId(String redditId){this.redditId=redditId;}
  public String getAuthor(){return author;} public void setAuthor(String author){this.author=author;}
  public Long getRedditCreatedUtc(){return redditCreatedUtc;} public void setRedditCreatedUtc(Long redditCreatedUtc){this.redditCreatedUtc=redditCreatedUtc;}
  public Integer getScore(){return score;} public void setScore(Integer score){this.score=score;}
  public Integer getNumComments(){return numComments;} public void setNumComments(Integer numComments){this.numComments=numComments;}
  public Double getUpvoteRatio(){return upvoteRatio;} public void setUpvoteRatio(Double upvoteRatio){this.upvoteRatio=upvoteRatio;}
  public String getSortType(){return sortType;} public void setSortType(String sortType){this.sortType=sortType;}
  public String getTimePeriod(){return timePeriod;} public void setTimePeriod(String timePeriod){this.timePeriod=timePeriod;}
  public Integer getVideoDuration(){return videoDuration;} public void setVideoDuration(Integer videoDuration){this.videoDuration=videoDuration;}
  public Integer getVideoWidth(){return videoWidth;} public void setVideoWidth(Integer videoWidth){this.videoWidth=videoWidth;}
  public Integer getVideoHeight(){return videoHeight;} public void setVideoHeight(Integer videoHeight){this.videoHeight=videoHeight;}
  public String getVideoUrl(){return videoUrl;} public void setVideoUrl(String videoUrl){this.videoUrl=videoUrl;}
  public String getCommentsJson(){return commentsJson;} public void setCommentsJson(String commentsJson){this.commentsJson=commentsJson;}
  public String getCommentAnalysisJson(){return commentAnalysisJson;} public void setCommentAnalysisJson(String commentAnalysisJson){this.commentAnalysisJson=commentAnalysisJson;}
  public String getFolderDate(){return folderDate;} public void setFolderDate(String folderDate){this.folderDate=folderDate;}
  public String getGptGeneratedScript(){return gptGeneratedScript;} public void setGptGeneratedScript(String gptGeneratedScript){this.gptGeneratedScript=gptGeneratedScript;}
  
  // 새로운 필드들 getter/setter
  public Integer getUps(){return ups;} public void setUps(Integer ups){this.ups=ups;}
  public Integer getDowns(){return downs;} public void setDowns(Integer downs){this.downs=downs;}
  public String getAwardsJson(){return awardsJson;} public void setAwardsJson(String awardsJson){this.awardsJson=awardsJson;}
  public String getLinkFlairText(){return linkFlairText;} public void setLinkFlairText(String linkFlairText){this.linkFlairText=linkFlairText;}
  public String getKoreanSummary(){return koreanSummary;} public void setKoreanSummary(String koreanSummary){this.koreanSummary=koreanSummary;}
  
  // TTS/STT 파이프라인 필드들 getter/setter
  public String getTtsEnhancedPath(){return ttsEnhancedPath;} public void setTtsEnhancedPath(String ttsEnhancedPath){this.ttsEnhancedPath=ttsEnhancedPath;}
  public String getDavinciScript(){return davinciScript;} public void setDavinciScript(String davinciScript){this.davinciScript=davinciScript;}
  public String getSubtitlePath(){return subtitlePath;} public void setSubtitlePath(String subtitlePath){this.subtitlePath=subtitlePath;}
  public Boolean getTtsProcessed(){return ttsProcessed;} public void setTtsProcessed(Boolean ttsProcessed){this.ttsProcessed=ttsProcessed;}
  
  // 편집 자동화 필드들 getter/setter
  public String getFinalEditedPath(){return finalEditedPath;} public void setFinalEditedPath(String finalEditedPath){this.finalEditedPath=finalEditedPath;}
  public Boolean getEditingCompleted(){return editingCompleted;} public void setEditingCompleted(Boolean editingCompleted){this.editingCompleted=editingCompleted;}
  public String getEditingOptions(){return editingOptions;} public void setEditingOptions(String editingOptions){this.editingOptions=editingOptions;}
  public String getFinalVideoMetadata(){return finalVideoMetadata;} public void setFinalVideoMetadata(String finalVideoMetadata){this.finalVideoMetadata=finalVideoMetadata;}
  
  // 파일 경로 필드들 getter/setter
  public String getVideoPath(){return videoPath;} public void setVideoPath(String videoPath){this.videoPath=videoPath;}
  public String getAudioPath(){return audioPath;} public void setAudioPath(String audioPath){this.audioPath=audioPath;}
  public String getThumbnailPath(){return thumbnailPath;} public void setThumbnailPath(String thumbnailPath){this.thumbnailPath=thumbnailPath;}
}