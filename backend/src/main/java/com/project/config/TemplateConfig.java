package com.project.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app")
@org.springframework.boot.context.properties.EnableConfigurationProperties
public class TemplateConfig {
    
    private Paths paths = new Paths();
    private Tts tts = new Tts();
    private Security security = new Security();
    
    public static class Paths {
        private String base = System.getProperty("user.home") + "/CRAWLING-SAAS/data/";
        private String jobs = base + "jobs/";
        private String ttsOut = base + "tts/";
        private String resolve = base + "resolve/";
        private String python = "python";
        
        // getters and setters
        public String getBase() { return base; }
        public void setBase(String base) { this.base = base; }
        public String getJobs() { return jobs; }
        public void setJobs(String jobs) { this.jobs = jobs; }
        public String getTtsOut() { return ttsOut; }
        public void setTtsOut(String ttsOut) { this.ttsOut = ttsOut; }
        public String getResolve() { return resolve; }
        public void setResolve(String resolve) { this.resolve = resolve; }
        public String getPython() { return python; }
        public void setPython(String python) { this.python = python; }
    }
    
    public static class Tts {
        private String script = "C:\\pch\\crawling-saas\\CRAWLING-SAAS\\tools\\tts\\melotts_synth.py";
        private String defaultTemplate = "C:\\pch\\crawling-saas\\CRAWLING-SAAS\\tools\\tts\\default-ko.yaml";
        
        public String getScript() { return script; }
        public void setScript(String script) { this.script = script; }
        public String getDefaultTemplate() { return defaultTemplate; }
        public void setDefaultTemplate(String defaultTemplate) { this.defaultTemplate = defaultTemplate; }
    }
    
    public static class Security {
        private Cors cors = new Cors();
        
        public static class Cors {
            private String allowedOrigins = "http://localhost:3000";
            
            public String getAllowedOrigins() { return allowedOrigins; }
            public void setAllowedOrigins(String allowedOrigins) { this.allowedOrigins = allowedOrigins; }
        }
        
        public Cors getCors() { return cors; }
        public void setCors(Cors cors) { this.cors = cors; }
    }
    
    public Paths getPaths() { return paths; }
    public void setPaths(Paths paths) { this.paths = paths; }
    public Tts getTts() { return tts; }
    public void setTts(Tts tts) { this.tts = tts; }
    public Security getSecurity() { return security; }
    public void setSecurity(Security security) { this.security = security; }
}