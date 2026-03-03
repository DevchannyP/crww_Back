package com.project.modules.automation.app.utils;

import org.springframework.stereotype.Service;
import java.io.*;

@Service
public class WhisperSTTService {

    public String transcribeAudio(String filePath) {
        try {
            // Python 실행 파일과 스크립트 경로 설정
            String pythonExecutable = System.getProperty("python.path", "python");
            String scriptPath = "backend/src/main/resources/python/whisper_transcribe.py";
            
            // 스크립트 파일이 존재하는지 확인
            File scriptFile = new File(scriptPath);
            if (!scriptFile.exists()) {
                // 현재 디렉토리 기준으로 다시 시도
                scriptPath = "src/main/resources/python/whisper_transcribe.py";
                scriptFile = new File(scriptPath);
                if (!scriptFile.exists()) {
                    System.out.println("❌ Whisper 스크립트를 찾을 수 없습니다: " + scriptPath);
                    return null;
                }
            }
            
            ProcessBuilder pb = new ProcessBuilder(pythonExecutable, scriptPath, filePath);
            pb.redirectErrorStream(true);
            
            // 작업 디렉토리를 프로젝트 루트로 설정
            pb.directory(new File("."));

            Process process = pb.start();
            StringBuilder transcript = new StringBuilder();
            StringBuilder errorOutput = new StringBuilder();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("❌") || line.startsWith("⚠️") || line.contains("Error") || line.contains("Exception")) {
                        errorOutput.append(line).append("\n");
                    } else if (!line.startsWith("🔄") && !line.startsWith("🎵") && !line.startsWith("✅")) {
                        // 실제 transcript 내용만 추가 (이모지 로그 제외)
                        transcript.append(line).append("\n");
                    }
                    System.out.println("Whisper: " + line);
                }
            }

            int exitCode = process.waitFor();
            if (exitCode == 0) {
                String result = transcript.toString().trim();
                if (!result.isEmpty()) {
                    System.out.println("✅ STT 변환 완료: " + filePath);
                    return result;
                } else {
                    System.out.println("⚠️ STT 변환 결과가 비어있습니다: " + filePath);
                    return "";
                }
            } else {
                System.out.println("❌ STT 변환 실패 (코드: " + exitCode + "): " + filePath);
                if (errorOutput.length() > 0) {
                    System.out.println("오류 내용: " + errorOutput.toString());
                }
                return null;
            }
        } catch (Exception e) {
            System.out.println("❌ WhisperSTTService 실행 중 예외 발생: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }
}