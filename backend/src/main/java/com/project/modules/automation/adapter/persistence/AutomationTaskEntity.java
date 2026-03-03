package com.project.modules.automation.adapter.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="automation_tasks")
public class AutomationTaskEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
  private String taskType; // REDDIT_CRAWLING, VIDEO_PROCESSING, TTS_GENERATION
  private String status; // PENDING, RUNNING, COMPLETED, FAILED
  private String category; // Comedy, Gaming, Animals, Sports, News, Others
  private String inputData; // JSON data
  private String outputPath;
  private String errorMessage;
  private Integer progress; // 0-100
  private Instant createdAt = Instant.now();
  private Instant updatedAt = Instant.now();

  public Long getId(){return id;} public void setId(Long id){this.id=id;}
  public String getTaskType(){return taskType;} public void setTaskType(String taskType){this.taskType=taskType;}
  public String getStatus(){return status;} public void setStatus(String status){this.status=status;}
  public String getCategory(){return category;} public void setCategory(String category){this.category=category;}
  public String getInputData(){return inputData;} public void setInputData(String inputData){this.inputData=inputData;}
  public String getOutputPath(){return outputPath;} public void setOutputPath(String outputPath){this.outputPath=outputPath;}
  public String getErrorMessage(){return errorMessage;} public void setErrorMessage(String errorMessage){this.errorMessage=errorMessage;}
  public Integer getProgress(){return progress;} public void setProgress(Integer progress){this.progress=progress;}
  public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant createdAt){this.createdAt=createdAt;}
  public Instant getUpdatedAt(){return updatedAt;} public void setUpdatedAt(Instant updatedAt){this.updatedAt=updatedAt;}
}