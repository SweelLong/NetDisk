package netdisk.util;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.locks.ReentrantLock;

public class LogUtil {
    // 日志级别枚举
    public enum LogLevel {
        DEBUG,
        INFO,
        WARN,
        ERROR
    }

    // 默认日志级别
    private static LogLevel currentLevel = LogLevel.INFO;
    // 日志目录
    private static final String LOG_DIR = "logs";
    // 日期格式化
    private static final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
    // 文件日期格式化
    private static final SimpleDateFormat fileDateFormat = new SimpleDateFormat("yyyy-MM-dd");
    // 线程安全锁
    private static final ReentrantLock lock = new ReentrantLock();
    // 当前日志文件日期
    private static String currentLogDate = fileDateFormat.format(new Date());
    // 当前日志文件路径
    private static String currentLogFilePath = null;

    static {
        // 确保日志目录存在
        File dir = new File(LOG_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        // 初始化日志文件路径
        updateLogFilePath();
    }

    /**
     * 更新日志文件路径
     */
    private static void updateLogFilePath() {
        currentLogFilePath = LOG_DIR + "/netdisk-" + currentLogDate + ".log";
    }

    /**
     * 设置日志级别
     */
    public static void setLogLevel(LogLevel level) {
        currentLevel = level;
    }

    /**
     * 调试级别日志
     */
    public static void debug(String message) {
        log(LogLevel.DEBUG, message, null);
    }

    /**
     * 信息级别日志
     */
    public static void info(String message) {
        log(LogLevel.INFO, message, null);
    }

    /**
     * 警告级别日志
     */
    public static void warn(String message) {
        log(LogLevel.WARN, message, null);
    }

    /**
     * 错误级别日志
     */
    public static void error(String message) {
        log(LogLevel.ERROR, message, null);
    }

    /**
     * 错误级别日志（带异常）
     */
    public static void error(String message, Throwable throwable) {
        log(LogLevel.ERROR, message, throwable);
    }

    /**
     * 核心日志方法
     */
    private static void log(LogLevel level, String message, Throwable throwable) {
        // 检查日志级别
        if (level.ordinal() < currentLevel.ordinal()) {
            return;
        }

        Date now = new Date();
        String timestamp = dateFormat.format(now);
        String threadName = Thread.currentThread().getName();
        String levelStr = level.name();
        
        // 构建日志消息
        StringBuilder logBuilder = new StringBuilder();
        logBuilder.append(timestamp) // 时间戳
                .append(" [")
                .append(threadName)   // 线程名
                .append("] [")
                .append(levelStr)     // 日志级别
                .append("] ")
                .append(message);      // 日志内容

        // 添加异常信息
        String fullMessage = logBuilder.toString();
        String consoleMessage = fullMessage;
        String fileMessage = fullMessage;
        
        if (throwable != null) {
            String stackTrace = getStackTrace(throwable);
            consoleMessage += "\n" + stackTrace;
            fileMessage += "\n" + stackTrace;
        }

        // 输出到控制台
        if (level == LogLevel.ERROR) {
            System.err.println(consoleMessage);
        } else {
            System.out.println(consoleMessage);
        }

        // 输出到文件
        writeToLogFile(fileMessage);
    }

    /**
     * 将日志写入文件
     */
    private static void writeToLogFile(String message) {
        lock.lock();
        try {
            // 检查是否需要切换日志文件
            String today = fileDateFormat.format(new Date());
            if (!today.equals(currentLogDate)) {
                currentLogDate = today;
                updateLogFilePath();
            }

            // 写入文件
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(currentLogFilePath, true))) {
                writer.write(message);
                writer.newLine();
            }
        } catch (IOException e) {
            // 如果日志文件写入失败，输出到控制台
            System.err.println("Failed to write to log file: " + e.getMessage());
        } finally {
            lock.unlock();
        }
    }

    /**
     * 获取异常堆栈信息
     */
    private static String getStackTrace(Throwable throwable) {
        StringBuilder sb = new StringBuilder();
        sb.append(throwable.toString()).append("\n");
        for (StackTraceElement element : throwable.getStackTrace()) {
            sb.append("\t").append(element.toString()).append("\n");
        }
        Throwable cause = throwable.getCause();
        if (cause != null) {
            sb.append("Caused by: ").append(getStackTrace(cause));
        }
        return sb.toString();
    }
}
