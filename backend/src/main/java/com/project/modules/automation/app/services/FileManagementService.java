package com.project.modules.automation.app.services;

import com.project.modules.automation.app.utils.RateLimiter;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * 파일 관리 전용 서비스 - 트랜잭션과 분리된 파일 처리
 */
@Service
public class FileManagementService {
    
    private final RateLimiter rateLimiter;
    private final AutomationConfigService configService;
    
    public FileManagementService(RateLimiter rateLimiter, AutomationConfigService configService) {
        this.rateLimiter = rateLimiter;
        this.configService = configService;
    }

    // --- Backward-compat helpers for orchestrator integration ---
    public java.nio.file.Path ensureDirectoryExists(java.nio.file.Path path) {
        try {
            java.nio.file.Files.createDirectories(path);
        } catch (java.io.IOException ignored) {
        }
        return path;
    }

    public void moveFile(java.nio.file.Path source, java.nio.file.Path target) throws java.io.IOException {
        // Delegate to existing safe mover with backup semantics
        moveFileWithBackup(source.toString(), target.toString());
    }
    
    /**
     * 파일을 안전하게 이동 (원자적 연산)
     */
    public Map<String, Object> moveFilesSafely(Map<String, String> filesToMove) {
        return moveFilesSafelyForBookmark(filesToMove, "default");
    }
    
    /**
     * 파일을 안전하게 이동 (원자적 연산) - 북마크 전용 (순서 보장)
     */
    public Map<String, Object> moveFilesSafelyForBookmark(Map<String, String> filesToMove, String userId) {
        // 순서 보장을 위해 LinkedHashMap
        Map<String, String> movedPaths = new LinkedHashMap<>();
        List<String> failedMoves = new ArrayList<>();
        List<String> successfulMoves = new ArrayList<>();
        
        // 북마크 전용 Rate Limiting 적용 (더 관대한 제한)
        if (!rateLimiter.tryAcquireBookmarkOperation(userId)) {
            return Map.of("success", false,
                          "message", "북마크 처리 속도 제한 - 잠시 후 다시 시도해주세요 (사용자별 제한: 50개/10초)",
                          "movedPaths", movedPaths);
        }
        
        try {
            // 사전 검증
            for (Map.Entry<String, String> entry : filesToMove.entrySet()) {
                if (!validateFileMove(entry.getKey(), entry.getValue())) {
                    failedMoves.add(entry.getKey() + " -> " + entry.getValue());
                }
            }
            if (!failedMoves.isEmpty()) {
                return Map.of("success", false,
                              "message", "파일 이동 사전 검증 실패: " + String.join(", ", failedMoves),
                              "movedPaths", movedPaths);
            }

            // 실제 이동
            for (Map.Entry<String, String> entry : filesToMove.entrySet()) {
                String sourcePath = entry.getKey();
                String targetPath = entry.getValue();
                try {
                    if (moveFileWithBackup(sourcePath, targetPath)) {
                        movedPaths.put(sourcePath, targetPath);
                        successfulMoves.add(sourcePath);
                    } else {
                        failedMoves.add(sourcePath);
                    }
                } catch (Exception e) {
                    failedMoves.add(sourcePath);
                }
            }

            if (failedMoves.isEmpty()) {
                return Map.of("success", true,
                              "message", "모든 파일 이동 완료 - " + movedPaths.size() + "개 파일",
                              "movedPaths", movedPaths,
                              "movedCount", movedPaths.size());
            } else {
                // ✅ 부분 성공도 success=true로 처리하면, 상위 서비스가 북마크를 생성할 수 있습니다.
                boolean anySuccess = !movedPaths.isEmpty();
                return Map.of("success", anySuccess,
                              "message", String.format("파일 이동 부분 완료 - 성공: %d개, 실패: %d개",
                                      movedPaths.size(), failedMoves.size()),
                              "movedPaths", movedPaths,
                              "failedFiles", failedMoves,
                              "movedCount", movedPaths.size());
            }
            
        } catch (Exception e) {
            rollbackFileMovements(movedPaths);
            return Map.of("success", false,
                          "message", "파일 이동 실패: " + e.getMessage(),
                          "movedPaths", new LinkedHashMap<String, String>());
        }
    }
    
    /**
     * 파일 이동 가능성 사전 검증
     */
    private boolean validateFileMove(String sourcePath, String targetPath) {
        try {
            Path source = Paths.get(sourcePath);
            Path target = Paths.get(targetPath);
            
            // 원본 파일 존재 확인
            if (!Files.exists(source)) {
                System.err.println("⚠️ 원본 파일이 존재하지 않음: " + sourcePath);
                return false;
            }
            
            // 원본 파일 읽기 권한 확인
            if (!Files.isReadable(source)) {
                System.err.println("⚠️ 원본 파일 읽기 권한 없음: " + sourcePath);
                return false;
            }
            
            // 대상 디렉토리 생성 가능성 확인
            Path targetParent = target.getParent();
            if (targetParent != null && !Files.exists(targetParent)) {
                try {
                    Files.createDirectories(targetParent);
                } catch (IOException e) {
                    System.err.println("⚠️ 대상 디렉토리 생성 실패: " + targetParent);
                    return false;
                }
            }
            
            // 대상 파일이 이미 존재하는 경우 덮어쓰기 가능 확인
            if (Files.exists(target) && !Files.isWritable(target)) {
                System.err.println("⚠️ 대상 파일 덮어쓰기 권한 없음: " + targetPath);
                return false;
            }
            
            return true;
            
        } catch (Exception e) {
            System.err.println("⚠️ 파일 이동 검증 실패: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 백업을 생성한 후 파일 이동
     */
    private boolean moveFileWithBackup(String sourcePath, String targetPath) {
        try {
            Path source = Paths.get(sourcePath);
            Path target = Paths.get(targetPath);
            
            // 대상 파일이 이미 존재하면 백업 생성
            if (Files.exists(target)) {
                String backupPath = targetPath + ".backup." + System.currentTimeMillis();
                Files.copy(target, Paths.get(backupPath), StandardCopyOption.REPLACE_EXISTING);
                System.out.println("📁 기존 파일 백업 생성: " + backupPath);
            }
            
            // 원자적 파일 이동
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            
            return true;
            
        } catch (AtomicMoveNotSupportedException e) {
            // 원자적 이동이 지원되지 않는 경우 일반 이동으로 대체
            try {
                Path source = Paths.get(sourcePath);
                Path target = Paths.get(targetPath);
                Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
                System.out.println("⚠️ 비원자적 파일 이동 사용: " + sourcePath);
                return true;
            } catch (IOException ex) {
                System.err.println("❌ 파일 이동 실패: " + ex.getMessage());
                return false;
            }
        } catch (IOException e) {
            System.err.println("❌ 파일 이동 실패: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 파일 이동 롤백 (보상 트랜잭션)
     */
    private void rollbackFileMovements(Map<String, String> movedPaths) {
        System.out.println("🔄 파일 이동 롤백 시작...");
        
        for (Map.Entry<String, String> entry : movedPaths.entrySet()) {
            String originalPath = entry.getKey();
            String currentPath = entry.getValue();
            
            try {
                Path current = Paths.get(currentPath);
                Path original = Paths.get(originalPath);
                
                if (Files.exists(current)) {
                    // 원본 디렉토리가 없으면 생성
                    Path originalParent = original.getParent();
                    if (originalParent != null && !Files.exists(originalParent)) {
                        Files.createDirectories(originalParent);
                    }
                    
                    Files.move(current, original, StandardCopyOption.REPLACE_EXISTING);
                    System.out.println("✅ 롤백 완료: " + currentPath + " -> " + originalPath);
                }
            } catch (Exception e) {
                System.err.println("❌ 롤백 실패: " + currentPath + " - " + e.getMessage());
            }
        }
    }
    
    /**
     * 찜하기 해제 시 파일들을 원래 위치로 복원
     */
    public Map<String, Object> restoreFilesFromBookmarkFolder(Map<String, String> filesToRestore, String userId) {
        Map<String, String> restoredPaths = new LinkedHashMap<>();
        List<String> failedRestores = new ArrayList<>();
        List<String> successfulRestores = new ArrayList<>();
        
        // 북마크 전용 Rate Limiting 적용
        if (!rateLimiter.tryAcquireBookmarkOperation(userId)) {
            return Map.of("success", false,
                          "message", "북마크 해제 속도 제한 - 잠시 후 다시 시도해주세요",
                          "restoredPaths", restoredPaths);
        }
        
        try {
            System.out.println("🔄 파일 복원 시작 - " + filesToRestore.size() + "개 파일");
            
            // 사전 검증
            for (Map.Entry<String, String> entry : filesToRestore.entrySet()) {
                String bookmarkPath = entry.getKey(); // 현재 찜하기 폴더의 파일 위치
                String originalPath = entry.getValue(); // 복원할 원래 위치
                
                if (!validateFileRestore(bookmarkPath, originalPath)) {
                    failedRestores.add(bookmarkPath + " -> " + originalPath);
                }
            }
            
            if (!failedRestores.isEmpty()) {
                System.out.println("⚠️ 파일 복원 사전 검증 실패: " + failedRestores.size() + "개");
                return Map.of("success", false,
                              "message", "파일 복원 사전 검증 실패: " + String.join(", ", failedRestores),
                              "restoredPaths", restoredPaths);
            }

            // 실제 복원
            for (Map.Entry<String, String> entry : filesToRestore.entrySet()) {
                String bookmarkPath = entry.getKey();
                String originalPath = entry.getValue();
                
                try {
                    if (restoreFileFromBookmark(bookmarkPath, originalPath)) {
                        restoredPaths.put(bookmarkPath, originalPath);
                        successfulRestores.add(bookmarkPath);
                        System.out.println("✅ 파일 복원 성공: " + bookmarkPath + " -> " + originalPath);
                    } else {
                        failedRestores.add(bookmarkPath);
                        System.out.println("❌ 파일 복원 실패: " + bookmarkPath);
                    }
                } catch (Exception e) {
                    failedRestores.add(bookmarkPath);
                    System.err.println("❌ 파일 복원 예외: " + bookmarkPath + " - " + e.getMessage());
                }
            }

            if (failedRestores.isEmpty()) {
                System.out.println("🎉 모든 파일 복원 완료 - " + restoredPaths.size() + "개 파일");
                return Map.of("success", true,
                              "message", "모든 파일 복원 완료 - " + restoredPaths.size() + "개 파일",
                              "restoredPaths", restoredPaths,
                              "restoredCount", restoredPaths.size());
            } else {
                boolean anySuccess = !restoredPaths.isEmpty();
                System.out.println("⚠️ 파일 복원 부분 완료 - 성공: " + restoredPaths.size() + "개, 실패: " + failedRestores.size() + "개");
                return Map.of("success", anySuccess,
                              "message", String.format("파일 복원 부분 완료 - 성공: %d개, 실패: %d개",
                                      restoredPaths.size(), failedRestores.size()),
                              "restoredPaths", restoredPaths,
                              "failedFiles", failedRestores,
                              "restoredCount", restoredPaths.size());
            }
            
        } catch (Exception e) {
            System.err.println("❌ 파일 복원 중 예외 발생: " + e.getMessage());
            e.printStackTrace();
            return Map.of("success", false,
                          "message", "파일 복원 실패: " + e.getMessage(),
                          "restoredPaths", new LinkedHashMap<String, String>(),
                          "restoredCount", 0);
        }
    }
    
    /**
     * 파일 복원 가능성 사전 검증
     */
    private boolean validateFileRestore(String bookmarkPath, String originalPath) {
        try {
            Path bookmark = Paths.get(bookmarkPath);
            Path original = Paths.get(originalPath);
            
            // 찜하기 폴더의 파일 존재 확인
            if (!Files.exists(bookmark)) {
                System.err.println("⚠️ 찜하기 폴더에 파일이 존재하지 않음: " + bookmarkPath);
                return false;
            }
            
            // 찜하기 폴더의 파일 읽기 권한 확인
            if (!Files.isReadable(bookmark)) {
                System.err.println("⚠️ 찜하기 폴더 파일 읽기 권한 없음: " + bookmarkPath);
                return false;
            }
            
            // 원래 위치의 디렉토리 생성 가능성 확인
            Path originalParent = original.getParent();
            if (originalParent != null && !Files.exists(originalParent)) {
                try {
                    Files.createDirectories(originalParent);
                    System.out.println("📁 원래 디렉토리 생성: " + originalParent);
                } catch (IOException e) {
                    System.err.println("⚠️ 원래 디렉토리 생성 실패: " + originalParent);
                    return false;
                }
            }
            
            // 원래 위치에 파일이 이미 존재하는 경우 덮어쓰기 가능 확인
            if (Files.exists(original) && !Files.isWritable(original)) {
                System.err.println("⚠️ 원래 위치 파일 덮어쓰기 권한 없음: " + originalPath);
                return false;
            }
            
            return true;
            
        } catch (Exception e) {
            System.err.println("⚠️ 파일 복원 검증 실패: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 찜하기 폴더에서 원래 위치로 파일 복원
     */
    private boolean restoreFileFromBookmark(String bookmarkPath, String originalPath) {
        try {
            Path bookmark = Paths.get(bookmarkPath);
            Path original = Paths.get(originalPath);
            
            // 원래 위치에 파일이 이미 존재하면 백업 생성
            if (Files.exists(original)) {
                String backupPath = originalPath + ".restored_backup." + System.currentTimeMillis();
                Files.copy(original, Paths.get(backupPath), StandardCopyOption.REPLACE_EXISTING);
                System.out.println("📁 기존 파일 백업 생성: " + backupPath);
            }
            
            // 원자적 파일 이동 (찜하기 폴더 -> 원래 위치)
            Files.move(bookmark, original, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            
            return true;
            
        } catch (AtomicMoveNotSupportedException e) {
            // 원자적 이동이 지원되지 않는 경우 일반 이동으로 대체
            try {
                Path bookmark = Paths.get(bookmarkPath);
                Path original = Paths.get(originalPath);
                Files.move(bookmark, original, StandardCopyOption.REPLACE_EXISTING);
                System.out.println("⚠️ 비원자적 파일 복원 사용: " + bookmarkPath);
                return true;
            } catch (IOException ex) {
                System.err.println("❌ 파일 복원 실패: " + ex.getMessage());
                return false;
            }
        } catch (IOException e) {
            System.err.println("❌ 파일 복원 실패: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 파일 시스템 정리 (비동기)
     */
    @Async("fileProcessingExecutor")
    public CompletableFuture<Void> cleanupOldBackupFiles(String directoryPath, int daysOld) {
        return CompletableFuture.runAsync(() -> {
            try {
                Path dir = Paths.get(directoryPath);
                if (!Files.exists(dir)) {
                    return;
                }
                
                long cutoffTime = System.currentTimeMillis() - (daysOld * 24L * 60 * 60 * 1000);
                
                Files.walk(dir)
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().contains(".backup."))
                    .filter(path -> {
                        try {
                            return Files.getLastModifiedTime(path).toMillis() < cutoffTime;
                        } catch (IOException e) {
                            return false;
                        }
                    })
                    .forEach(path -> {
                        try {
                            Files.delete(path);
                            System.out.println("🗑️ 오래된 백업 파일 삭제: " + path);
                        } catch (IOException e) {
                            System.err.println("⚠️ 백업 파일 삭제 실패: " + path + " - " + e.getMessage());
                        }
                    });
                    
            } catch (Exception e) {
                System.err.println("❌ 백업 파일 정리 실패: " + e.getMessage());
            }
        });
    }
}
