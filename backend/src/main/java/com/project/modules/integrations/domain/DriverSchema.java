package com.project.modules.integrations.domain;
import java.util.List; import java.util.Map;
public class DriverSchema {
  public String $id; public String name; public Map<String, Object> auth; public List<Field> fields; public Block healthcheck; public Block test;
  public static class Field { public String key; public String label; public String type; public boolean required; public String def; public String help; }
  public static class Block { public List<RecipeStep> recipe; }
  public static class RecipeStep { public String name; public Request request; public Expect expect; }
  public static class Request { public String method; public String url; public Map<String,String> headers; public Object body; }
  public static class Expect { public int status; public List<String> headers; }
}