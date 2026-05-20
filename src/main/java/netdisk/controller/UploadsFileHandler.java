package netdisk.controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;
import java.util.logging.Level;

public class UploadsFileHandler implements HttpHandler {
    private static final Logger LOGGER = Logger.getLogger(UploadsFileHandler.class.getName());

    // 使用绝对路径并确保正确的Windows路径格式
    private static final String UPLOADS_DIR = System.getProperty("user.dir") + "\\uploads\\";
    private static final Map<String, String> MIME_TYPES = new HashMap<>();

    static {
        // Initialize MIME types
        MIME_TYPES.put(".html", "text/html");
        MIME_TYPES.put(".css", "text/css");
        MIME_TYPES.put(".js", "text/javascript");
        MIME_TYPES.put(".json", "application/json");
        MIME_TYPES.put(".png", "image/png");
        MIME_TYPES.put(".jpg", "image/jpeg");
        MIME_TYPES.put(".gif", "image/gif");
        MIME_TYPES.put(".svg", "image/svg+xml");
        MIME_TYPES.put(".ico", "image/x-icon");
        MIME_TYPES.put(".txt", "text/plain");
        MIME_TYPES.put(".pdf", "application/pdf");
        MIME_TYPES.put(".doc", "application/msword");
        MIME_TYPES.put(".docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        MIME_TYPES.put(".xls", "application/vnd.ms-excel");
        MIME_TYPES.put(".xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        MIME_TYPES.put(".zip", "application/zip");
        MIME_TYPES.put(".rar", "application/x-rar-compressed");
        MIME_TYPES.put(".7z", "application/x-7z-compressed");
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            LOGGER.info("Request path: " + path);

            // 安全处理路径，避免路径遍历攻击
            if (path == null || !path.startsWith("/uploads/")) {
                LOGGER.warning("Invalid path: " + path);
                exchange.sendResponseHeaders(400, -1);
                return;
            }

            // Remove leading /uploads/ to get the actual file path
            String filePath = path.substring(9); // Skip /uploads/ prefix
            // Convert to Windows path separators
            filePath = filePath.replace('/', '\\');
            
            // 构建完整文件路径
            Path file = Paths.get(UPLOADS_DIR + filePath);
            LOGGER.info("Full file path: " + file.toAbsolutePath().toString());

        if (Files.exists(file) && !Files.isDirectory(file)) {
            // Determine MIME type
            String contentType = getContentType(filePath);
            exchange.getResponseHeaders().set("Content-Type", contentType);
            
            // Set headers to allow direct file access
            exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
            
            // For doc files and other documents, set Content-Disposition to inline for better browser handling
            String fileName = file.getFileName().toString();
            if (fileName.endsWith(".doc") || fileName.endsWith(".docx") || fileName.endsWith(".pdf")) {
                exchange.getResponseHeaders().set("Content-Disposition", "inline; filename=" + fileName);
            }

            // 确保中文文件名正确处理
            String encodedFileName = file.getFileName().toString();
            exchange.getResponseHeaders().set("Content-Disposition", 
                "inline; filename*=UTF-8''" + java.net.URLEncoder.encode(encodedFileName, "UTF-8"));
            
            // 使用缓冲方式发送文件，避免一次性加载大文件到内存
            long fileSize = Files.size(file);
            exchange.sendResponseHeaders(200, fileSize);
            
            try (OutputStream os = exchange.getResponseBody();
                 java.io.InputStream is = Files.newInputStream(file)) {
                byte[] buffer = new byte[8192]; // 8KB buffer
                int bytesRead;
                while ((bytesRead = is.read(buffer)) != -1) {
                    os.write(buffer, 0, bytesRead);
                }
                os.flush();
                LOGGER.info("File sent successfully: " + filePath + " (size: " + fileSize + " bytes)");
            }
        } else {
            // File not found
            LOGGER.warning("File not found: " + file.toString());
            exchange.sendResponseHeaders(404, -1);
        }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error handling request: " + e.getMessage(), e);
            exchange.sendResponseHeaders(500, -1);
        }
    }

    private String getContentType(String filePath) {
        // Get file extension
        int lastDotIndex = filePath.lastIndexOf('.');
        if (lastDotIndex == -1) {
            return "application/octet-stream";
        }

        String extension = filePath.substring(lastDotIndex).toLowerCase();
        return MIME_TYPES.getOrDefault(extension, "application/octet-stream");
    }
}