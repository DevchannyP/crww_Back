package com.project.config;

import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

@Configuration
public class DatabaseConfig {

    @PostConstruct
    public void initializeDatabase() {
        // 데이터베이스 디렉토리 생성
        String userHome = System.getProperty("user.home");
        String dbPath = userHome + "/CRAWLING-SAAS/data";
        
        try {
            Files.createDirectories(Paths.get(dbPath));
            System.out.println("🗄️  H2 파일 데이터베이스 디렉토리 초기화: " + dbPath);
        } catch (IOException e) {
            System.err.println("데이터베이스 디렉토리 생성 실패: " + e.getMessage());
        }
    }
}