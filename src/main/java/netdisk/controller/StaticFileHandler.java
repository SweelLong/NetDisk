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

public class StaticFileHandler implements HttpHandler {
    private static final String WEBAPP_DIR = "webapp/";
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
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();

        // Special handling for favicon.ico - serve from root directory
        if (path.equals("/favicon.ico")) {
            Path file = Paths.get("favicon.ico");
            if (Files.exists(file) && !Files.isDirectory(file)) {
                exchange.getResponseHeaders().set("Content-Type", "image/x-icon");
                byte[] content = Files.readAllBytes(file);
                exchange.sendResponseHeaders(200, content.length);
                OutputStream os = exchange.getResponseBody();
                os.write(content);
                os.close();
                return;
            }
        }
        // Default to index.html if root path is requested
        else if (path.equals("/")) {
            path = "/index.html";
        }
        // Map /share and /share/ to share/index.html
        else if (path.equals("/share") || path.equals("/share/")) {
            path = "/share/index.html";
        }
        // Special handling for share links - only rewrite if it's just /share/{shareCode} (no file extension)
        else if (path.startsWith("/share/") && !path.contains(".")) {
            path = "/share.html";
        }

        // Remove leading slash
        String filePath = WEBAPP_DIR + path.substring(1);
        Path file = Paths.get(filePath);

        if (Files.exists(file) && !Files.isDirectory(file)) {
            // Determine MIME type
            String contentType = getContentType(filePath);
            exchange.getResponseHeaders().set("Content-Type", contentType);

            // Send file
            byte[] content = Files.readAllBytes(file);
            exchange.sendResponseHeaders(200, content.length);
            OutputStream os = exchange.getResponseBody();
            os.write(content);
            os.close();
        } else {
            // File not found
            exchange.sendResponseHeaders(404, -1);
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
