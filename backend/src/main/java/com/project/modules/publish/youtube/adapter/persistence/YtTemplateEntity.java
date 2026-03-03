package com.project.modules.publish.youtube.adapter.persistence;

import jakarta.persistence.*;

@Entity @Table(name="yt_templates")
public class YtTemplateEntity {
  @Id private String id;
  private String version;
  private Boolean released;
  @Column(length=4000) private String labelsJson;
  @Column(length=4000) private String schemaJson;
  @Column(length=8000) private String documentRaw; // YAML or JSON
  private String documentFormat;
  private String changelog;
  public String getId(){return id;} public void setId(String id){this.id=id;}
  public String getVersion(){return version;} public void setVersion(String version){this.version=version;}
  public Boolean getReleased(){return released;} public void setReleased(Boolean released){this.released=released;}
  public String getLabelsJson(){return labelsJson;} public void setLabelsJson(String labelsJson){this.labelsJson=labelsJson;}
  public String getSchemaJson(){return schemaJson;} public void setSchemaJson(String schemaJson){this.schemaJson=schemaJson;}
  public String getDocumentRaw(){return documentRaw;} public void setDocumentRaw(String documentRaw){this.documentRaw=documentRaw;}
  public String getDocumentFormat(){return documentFormat;} public void setDocumentFormat(String documentFormat){this.documentFormat=documentFormat;}
  public String getChangelog(){return changelog;} public void setChangelog(String changelog){this.changelog=changelog;}
}