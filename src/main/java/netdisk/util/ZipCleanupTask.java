package netdisk.util;

import java.io.File;
import java.io.IOException;
import java.util.Properties;
import java.util.Timer;
import java.util.TimerTask;

/**
 * ZIP文件清理任务
 * 定期清理24小时前生成的临时ZIP文件
 */
public class ZipCleanupTask {
    private static final long CLEANUP_INTERVAL = 60 * 60 * 1000; // 每小时执行一次
    private static final long FILE_MAX_AGE = 24 * 60 * 60 * 1000; // 24小时
    private Timer timer;
    private String uploadDir;
    
    public ZipCleanupTask() throws IOException {
        Properties config = ConfigUtil.loadConfig();
        this.uploadDir = config.getProperty("upload.dir");
    }
    
    /**
     * 启动清理任务
     */
    public void start() {
        timer = new Timer("ZipCleanupTask", true);
        timer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                cleanupOldZipFiles();
            }
        }, CLEANUP_INTERVAL, CLEANUP_INTERVAL);
        
        System.out.println("ZIP文件清理任务已启动，每小时执行一次");
    }
    
    /**
     * 停止清理任务
     */
    public void stop() {
        if (timer != null) {
            timer.cancel();
            System.out.println("ZIP文件清理任务已停止");
        }
    }
    
    /**
     * 清理过期的ZIP文件
     */
    private void cleanupOldZipFiles() {
        try {
            File uploadDirectory = new File(uploadDir);
            if (!uploadDirectory.exists() || !uploadDirectory.isDirectory()) {
                return;
            }
            
            long currentTime = System.currentTimeMillis();
            int deletedCount = 0;
            
            // 遍历所有用户目录
            File[] userDirs = uploadDirectory.listFiles();
            if (userDirs != null) {
                for (File userDir : userDirs) {
                    if (userDir.isDirectory()) {
                        // 查找用户目录下的ZIP文件
                        File[] files = userDir.listFiles((dir, name) -> 
                            name.toLowerCase().endsWith(".zip") && 
                            name.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.zip")
                        );
                        
                        if (files != null) {
                            for (File zipFile : files) {
                                // 检查文件年龄
                                long fileAge = currentTime - zipFile.lastModified();
                                if (fileAge > FILE_MAX_AGE) {
                                    if (zipFile.delete()) {
                                        deletedCount++;
                                        System.out.println("已删除过期ZIP文件: " + zipFile.getAbsolutePath());
                                    } else {
                                        System.err.println("无法删除ZIP文件: " + zipFile.getAbsolutePath());
                                    }
                                }
                            }
                        }
                    }
                }
            }
            
            if (deletedCount > 0) {
                System.out.println("ZIP清理任务完成，共删除 " + deletedCount + " 个过期文件");
            }
        } catch (Exception e) {
            System.err.println("ZIP清理任务执行失败: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
