package netdisk.controller;

import netdisk.dao.FileDAO;
import netdisk.model.File;
import netdisk.util.ConfigUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.util.Properties;

public class FileDownloadController implements HttpHandler {
    private FileDAO fileDAO = new FileDAO();
    private String uploadDir;

    public FileDownloadController() throws IOException {
        Properties config = ConfigUtil.loadConfig();
        this.uploadDir = config.getProperty("upload.dir");
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();

        if (!method.equals("GET")) {
            exchange.sendResponseHeaders(405, -1);
            return;
        }

        try {
            String path = exchange.getRequestURI().getPath();
            // Get the full file path from URL (remove leading /files/)
            String filePath = path.substring(7); // Skip /files/ prefix
            filePath = URLDecoder.decode(filePath, "UTF-8");

            // Get file from database
            File dbFile = fileDAO.getFileByFilePath(filePath);
            if (dbFile == null) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }
            
            // Use the full file path from database which includes user ID directory
            java.io.File file = new java.io.File(uploadDir + dbFile.getUserId() + "/" + dbFile.getFilePath());

            if (file.exists()) {
                // Set response headers
                exchange.getResponseHeaders().set("Content-Type", "application/octet-stream");
                // Encode Chinese filename for Content-Disposition header
                String encodedFileName = String.format("attachment; filename*=UTF-8''%s", java.net.URLEncoder.encode(dbFile.getFileName(), "UTF-8"));
                exchange.getResponseHeaders().set("Content-Disposition", encodedFileName);
                exchange.getResponseHeaders().set("Content-Length", String.valueOf(file.length()));
                exchange.sendResponseHeaders(200, file.length());

                // Send file content
                OutputStream os = exchange.getResponseBody();
                FileInputStream fis = new FileInputStream(file);
                byte[] buffer = new byte[4096];
                int bytesRead;
                while ((bytesRead = fis.read(buffer)) != -1) {
                    os.write(buffer, 0, bytesRead);
                }
                fis.close();
                os.close();
            } else {
                exchange.sendResponseHeaders(404, -1);
            }
        } catch (Exception e) {
            e.printStackTrace();
            exchange.sendResponseHeaders(500, -1);
        }
    }
}

