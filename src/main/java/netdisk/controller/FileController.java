package netdisk.controller;

import netdisk.dao.FileDAO;
import netdisk.dao.UserDAO;
import netdisk.dao.ShareDAO;
import netdisk.model.File;
import netdisk.model.User;
import netdisk.model.Share;
import netdisk.util.ConfigUtil;
import netdisk.util.ResponseUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;

import java.io.*;
import java.net.URLDecoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.util.*;

public class FileController implements HttpHandler {
    private FileDAO fileDAO = new FileDAO();
    private UserDAO userDAO = new UserDAO();
    private ShareDAO shareDAO = new ShareDAO();
    private Properties config;
    private String uploadDir;

    public FileController() throws IOException {
        this.config = ConfigUtil.loadConfig();
        this.uploadDir = config.getProperty("upload.dir");
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();

        // Set CORS headers
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, userId");

        if (method.equals("OPTIONS")) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }

        try {
            String path = exchange.getRequestURI().getPath();
            
            // 检查是否是文件夹下载请求（可能通过分享码访问，不需要userId）
            if (method.equals("GET") && path.equals("/api/files/download-folder")) {
                String query = exchange.getRequestURI().getQuery();
                Map<String, String> params = parseQueryString(query);
                
                // 如果有shareCode参数，则不需要userId
                if (params.containsKey("shareCode")) {
                    handleDownloadFolder(exchange, 0); // userId=0表示通过分享码访问
                    return;
                }
            }
            
            // 优先从请求头获取userId，如果没有则从查询参数获取
            String userIdStr = exchange.getRequestHeaders().getFirst("userId");
            if (userIdStr == null || userIdStr.isEmpty()) {
                String query = exchange.getRequestURI().getQuery();
                if (query != null) {
                    Map<String, String> params = parseQueryString(query);
                    userIdStr = params.get("userId");
                }
            }
            
            int userId = Integer.parseInt(userIdStr);
            
            if (method.equals("GET")) {
                // 检查是否是文件夹下载请求
                if (path.equals("/api/files/download-folder")) {
                    handleDownloadFolder(exchange, userId);
                }
                // 检查是否是获取单个文件信息的请求
                else {
                    String query = exchange.getRequestURI().getQuery();
                    if (query != null && query.contains("getByPath=true")) {
                        handleGetFileByPath(exchange, userId);
                    } else {
                        handleGetFiles(exchange, userId);
                    }
                }
            } else if (method.equals("POST")) {
                // Check if it's a folder creation, folder upload, file move, or rename request
                String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
                if (contentType != null && contentType.equals("application/json")) {
                    if (path.endsWith("/move")) {
                        handleMoveFile(exchange, userId);
                    } else if (path.endsWith("/rename")) {
                        handleRenameFile(exchange, userId);
                    } else {
                        handleCreateFolder(exchange, userId);
                    }
                } else if (path.endsWith("/folder")) {
                    handleUploadFolder(exchange, userId);
                } else {
                    handleUploadFile(exchange, userId);
                }
            } else if (method.equals("DELETE")) {
                handleDeleteFile(exchange, userId);
        } else {
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("success", "false");
            errorResponse.put("message", "方法不允许");
            ResponseUtil.sendJSONResponse(exchange, 405, errorResponse);
        }
    } catch (NumberFormatException e) {
        Map<String, String> errorResponse = new HashMap<>();
        errorResponse.put("success", "false");
        errorResponse.put("message", "无效的用户ID");
        ResponseUtil.sendJSONResponse(exchange, 400, errorResponse);
    } catch (Exception e) {
        e.printStackTrace();
        Map<String, String> errorResponse = new HashMap<>();
        errorResponse.put("success", "false");
        errorResponse.put("message", "服务器内部错误: " + e.getMessage());
        ResponseUtil.sendJSONResponse(exchange, 500, errorResponse);
    }
    }

    private void handleGetFiles(HttpExchange exchange, int userId) throws IOException {
        try {
            // 获取文件夹路径参数
            String query = exchange.getRequestURI().getQuery();
            String folderPath = "/";
            if (query != null) {
                Map<String, String> params = parseQueryString(query);
                folderPath = params.getOrDefault("path", "/");
            }
            
            List<File> files;
            if (folderPath.equals("/")) {
                // 获取根目录下的文件
                files = fileDAO.getFilesByUserId(userId);
            } else {
                // 获取指定文件夹下的文件
                files = fileDAO.getFilesInFolder(userId, folderPath);
            }
            
            // 获取所有文件的ID列表，并检查哪些文件已分享
            List<Integer> fileIds = new ArrayList<>();
            for (File file : files) {
                fileIds.add(file.getId());
            }
            
            // 获取已分享的文件ID列表
            List<Integer> sharedFileIds = new ArrayList<>();
            if (!fileIds.isEmpty()) {
                try {
                    for (Integer fileId : fileIds) {
                        Share validShare = shareDAO.getValidShareByFileId(fileId);
                        if (validShare != null) {
                            sharedFileIds.add(fileId);
                        }
                    }
                } catch (SQLException e) {
                    e.printStackTrace();
                    // 如果查询分享状态失败，继续执行但不设置分享状态
                }
            }
            
            String downloadUrl = config.getProperty("download.url", "http://localhost:8081/files/");
            
            // Create response with download URLs
            List<Map<String, Object>> responseFiles = new ArrayList<>();
            for (File file : files) {
                Map<String, Object> fileMap = new HashMap<>();
                fileMap.put("id", file.getId());
                fileMap.put("userId", file.getUserId());
                fileMap.put("fileName", file.getFileName());
                fileMap.put("filePath", file.getFilePath());
                fileMap.put("fileType", file.getFileType());
                fileMap.put("fileSize", file.getFileSize());
                fileMap.put("uploadTime", file.getUploadTime());
                fileMap.put("isDirectory", file.isDirectory());
                fileMap.put("parentPath", file.getParentPath());
                
                // 修复：为下载链接添加用户ID目录结构
                fileMap.put("downloadUrl", downloadUrl + file.getUserId() + "/" + file.getFilePath());
                
                // 添加是否已分享的状态
                fileMap.put("isShared", sharedFileIds.contains(file.getId()));
                responseFiles.add(fileMap);
            }
            
            ResponseUtil.sendSuccessResponse(exchange, responseFiles);
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "获取文件失败");
        }
    }
    
    private void handleGetFileByPath(HttpExchange exchange, int userId) throws IOException {
        try {
            // 获取文件路径参数
            String query = exchange.getRequestURI().getQuery();
            Map<String, String> params = parseQueryString(query);
            String filePath = params.get("path");
            
            if (filePath == null) {
                ResponseUtil.sendErrorResponse(exchange, 400, "文件路径不能为空");
                return;
            }
            
            // 根据路径获取文件信息
            File file = fileDAO.getFileByPath(userId, filePath);
            if (file == null) {
                ResponseUtil.sendErrorResponse(exchange, 404, "文件未找到");
                return;
            }
            
            String downloadUrl = config.getProperty("download.url", "http://localhost:8081/files/");
            
            // 创建响应
            Map<String, Object> fileMap = new HashMap<>();
            fileMap.put("id", file.getId());
            fileMap.put("userId", file.getUserId());
            fileMap.put("fileName", file.getFileName());
            fileMap.put("filePath", file.getFilePath());
            fileMap.put("fileType", file.getFileType());
            fileMap.put("fileSize", file.getFileSize());
            fileMap.put("uploadTime", file.getUploadTime());
            fileMap.put("isDirectory", file.isDirectory());
            fileMap.put("parentPath", file.getParentPath());
            
            // 修复：为下载链接添加用户ID目录结构
            fileMap.put("downloadUrl", downloadUrl + file.getUserId() + "/" + file.getFilePath());
            
            ResponseUtil.sendSuccessResponse(exchange, fileMap);
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "获取文件信息失败");
        }
    }

    // 辅助方法：处理文件名冲突，返回唯一文件名
    private String getUniqueFileName(String directoryPath, String originalFileName) {
        java.io.File directory = new java.io.File(directoryPath);
        if (!directory.exists()) {
            return originalFileName;
        }

        String baseName;
        String extension;
        int dotIndex = originalFileName.lastIndexOf('.');
        if (dotIndex == -1) {
            baseName = originalFileName;
            extension = "";
        } else {
            baseName = originalFileName.substring(0, dotIndex);
            extension = originalFileName.substring(dotIndex);
        }

        String candidateName = originalFileName;
        int counter = 1;
        while (new java.io.File(directoryPath + candidateName).exists()) {
            candidateName = baseName + "(" + counter + ")" + extension;
            counter++;
        }

        return candidateName;
    }

    private void handleUploadFile(HttpExchange exchange, int userId) throws IOException {
        try {
            User user = userDAO.getUserById(userId);
            if (user == null) {
                ResponseUtil.sendErrorResponse(exchange, 404, "用户未找到");
                return;
            }

            // Parse multipart/form-data
            Map<String, Object> formData = parseMultipartFormData(exchange);
            String tempFilePath = (String) formData.get("tempFilePath");
            String fileName = (String) formData.get("fileName");
            
            // 安全地获取文件大小，处理可能的类型转换
            Object fileSizeObj = formData.get("fileSize");
            long fileSize;
            if (fileSizeObj instanceof Long) {
                fileSize = (Long) fileSizeObj;
            } else if (fileSizeObj instanceof Integer) {
                fileSize = ((Integer) fileSizeObj).longValue();
            } else if (fileSizeObj instanceof String) {
                try {
                    fileSize = Long.parseLong((String) fileSizeObj);
                } catch (NumberFormatException e) {
                    ResponseUtil.sendErrorResponse(exchange, 400, "无效的文件大小: " + fileSizeObj);
                    return;
                }
            } else {
                ResponseUtil.sendErrorResponse(exchange, 400, "无效的文件大小类型: " + (fileSizeObj != null ? fileSizeObj.getClass().getName() : "null"));
                return;
            }
            
            String parentPath = (String) formData.getOrDefault("parentPath", "/");

            if (tempFilePath == null || fileName == null) {
                ResponseUtil.sendErrorResponse(exchange, 400, "未上传文件");
                return;
            }

            java.io.File tempFile = new java.io.File(tempFilePath);

            // Check disk quota using real quota (group quota + purchased quota)
            long realQuota = netdisk.util.QuotaUtil.calculateRealQuota(user);
            if (user.getUsedSpace() + fileSize > realQuota) {
                tempFile.delete();
                Map<String, String> errorResponse = new HashMap<>();
                errorResponse.put("success", "false");
                errorResponse.put("message", "磁盘配额已超出");
                ResponseUtil.sendJSONResponse(exchange, 400, errorResponse);
                return;
            }

            // Create user upload directory if it doesn't exist
            String userUploadDir = uploadDir + userId + "/";
            java.io.File uploadDirectory = new java.io.File(userUploadDir);
            if (!uploadDirectory.exists()) {
                uploadDirectory.mkdirs();
            }

            // Save file to user's upload directory
            String uniqueFileName = getUniqueFileName(userUploadDir, fileName);
            String filePath = userUploadDir + uniqueFileName;

            java.io.File destFile = new java.io.File(filePath);
            Files.move(tempFile.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING);

            // Update database
            File file = new File();
            file.setUserId(userId);
            file.setFileName(fileName);
            file.setFilePath(uniqueFileName);
            file.setFileType(uniqueFileName.contains(".") ? uniqueFileName.substring(uniqueFileName.lastIndexOf(".") + 1) : "");
            file.setFileSize(fileSize);
            file.setUploadTime(System.currentTimeMillis());
            file.setDirectory(false);
            file.setParentPath(parentPath);
            fileDAO.addFile(file);

            // Update user used space
            userDAO.updateUserUsedSpace(userId, fileSize);

            ResponseUtil.sendSuccessResponse(exchange, "File uploaded successfully");
        } catch (Exception e) {
            e.printStackTrace();
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("success", "false");
            errorResponse.put("message", "文件重命名失败: " + e.getMessage());
            ResponseUtil.sendJSONResponse(exchange, 500, errorResponse);
        }
    }

    private void handleCreateFolder(HttpExchange exchange, int userId) throws IOException {
        try {
            User user = userDAO.getUserById(userId);
            if (user == null) {
                ResponseUtil.sendErrorResponse(exchange, 404, "用户未找到");
                return;
            }

            // Read request body
            InputStream inputStream = exchange.getRequestBody();
            String requestBody = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
            inputStream.close();

            // Parse JSON
            Gson gson = new Gson();
            Map<String, String> folderData = gson.fromJson(requestBody, Map.class);
            String folderName = folderData.get("folderName");
            String parentPath = folderData.getOrDefault("parentPath", "/");

            if (folderName == null || folderName.isEmpty()) {
                ResponseUtil.sendErrorResponse(exchange, 400, "文件夹名称不能为空");
                return;
            }

            // Create user upload directory if it doesn't exist
            String userUploadDir = uploadDir + userId + "/";
            java.io.File userDir = new java.io.File(userUploadDir);
            if (!userDir.exists()) {
                userDir.mkdirs();
            }
            
            // Get unique folder name to avoid conflicts
            String uniqueFolderName = getUniqueFileName(userUploadDir, folderName);
            String folderPath = userUploadDir + uniqueFolderName;

            // Create folder in user's upload directory
            java.io.File folder = new java.io.File(folderPath);
            if (!folder.mkdirs()) {
                Map<String, String> errorResponse = new HashMap<>();
                errorResponse.put("success", "false");
                errorResponse.put("message", "创建文件夹失败");
                ResponseUtil.sendJSONResponse(exchange, 500, errorResponse);
                return;
            }

            // Update database
            File file = new File();
            file.setUserId(userId);
            file.setFileName(folderName);
            // 构建完整的文件路径，基于父路径
            String fullFilePath = parentPath.equals("/") ? "/" + uniqueFolderName : parentPath + "/" + uniqueFolderName;
            file.setFilePath(fullFilePath);
            file.setFileType("folder");
            file.setFileSize(0);
            file.setUploadTime(System.currentTimeMillis());
            file.setDirectory(true);
            file.setParentPath(parentPath);
            fileDAO.addFile(file);

            ResponseUtil.sendSuccessResponse(exchange, "Folder created successfully");
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "创建文件夹失败");
        }
    }

    private void handleDeleteFile(HttpExchange exchange, int userId) throws IOException {
        try {
            String query = exchange.getRequestURI().getQuery();
            Map<String, String> params = parseQueryString(query);
            int fileId = Integer.parseInt(params.get("id"));

            // Check if file exists and belongs to user
            File file = fileDAO.getFileById(fileId);
            if (file == null || file.getUserId() != userId) {
                ResponseUtil.sendErrorResponse(exchange, 404, "文件未找到");
                return;
            }

            // 计算要删除的所有文件的总大小
            long totalDeletedSize = calculateTotalFileSize(file);

            // Delete file from disk
            // 构建用户上传目录
            String userUploadDir = uploadDir + userId + "/";
            java.io.File diskFile = new java.io.File(userUploadDir + file.getFilePath());
            
            // 确保路径正确，对于目录需要确保没有末尾的斜杠问题
            String fullPath = userUploadDir + file.getFilePath();
            if (file.isDirectory() && !fullPath.endsWith("/")) {
                fullPath = fullPath + "/";
            }
            diskFile = new java.io.File(fullPath);
            
            if (diskFile.exists()) {
                if (file.isDirectory()) {
                    // Delete directory recursively
                    System.out.println("删除目录: " + fullPath);
                    deleteDirectory(diskFile);
                } else {
                    System.out.println("删除文件: " + fullPath);
                    diskFile.delete();
                }
            } else {
                // 如果文件不存在，记录日志以便调试
                System.out.println("文件不存在: " + fullPath);
            }

            // Delete file from database (这会递归删除目录下的所有内容)
            fileDAO.deleteFile(fileId);

            // Update user used space with total deleted size
            userDAO.updateUserUsedSpace(userId, -totalDeletedSize);

            Map<String, String> response = new HashMap<>();
                response.put("success", "true");
                response.put("message", "File deleted successfully");
                ResponseUtil.sendJSONResponse(exchange, 200, response);
        } catch (Exception e) {
            e.printStackTrace();
            Map<String, String> errorResponse = new HashMap<>();
                errorResponse.put("success", "false");
                errorResponse.put("message", "删除文件失败");
                ResponseUtil.sendJSONResponse(exchange, 500, errorResponse);
        }
    }
    
    /**
     * 计算文件及其所有子文件的总大小
     */
    private long calculateTotalFileSize(File file) throws SQLException {
        if (!file.isDirectory()) {
            return file.getFileSize();
        }
        
        // 如果是目录，递归计算所有子文件的大小
        long totalSize = 0;
        List<File> childFiles = fileDAO.getFilesInFolder(file.getUserId(), file.getFilePath());
        
        for (File childFile : childFiles) {
            totalSize += calculateTotalFileSize(childFile);
        }
        
        return totalSize;
    }
    
    // 处理文件移动请求
    private void handleMoveFile(HttpExchange exchange, int userId) throws IOException {
        try {
            // 读取请求体
            InputStream inputStream = exchange.getRequestBody();
            StringBuilder requestBody = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    requestBody.append(line);
                }
            }
            
            // 解析JSON请求体
            Gson gson = new Gson();
            com.google.gson.JsonObject jsonObject = gson.fromJson(requestBody.toString(), com.google.gson.JsonObject.class);
            int fileId = jsonObject.get("fileId").getAsInt();
            com.google.gson.JsonElement targetFolderIdElement = jsonObject.get("targetFolderId");
            Integer targetFolderId = targetFolderIdElement.isJsonNull() ? null : targetFolderIdElement.getAsInt();
            
            // 获取要移动的文件
            File fileToMove = fileDAO.getFileById(fileId);
            if (fileToMove == null) {
                ResponseUtil.sendErrorResponse(exchange, 404, "文件未找到");
                return;
            }
            
            // 检查文件是否属于当前用户
            if (fileToMove.getUserId() != userId) {
                Map<String, String> errorResponse = new HashMap<>();
                errorResponse.put("success", "false");
                errorResponse.put("message", "无权操作此文件");
                ResponseUtil.sendJSONResponse(exchange, 403, errorResponse);
                return;
            }
            
            // 检查目标文件夹是否存在并属于当前用户
            String newParentPath;
            String targetFolderPath = "/";
            if (targetFolderId == null) {
                // 移动到根目录
                newParentPath = "/";
            } else {
                File targetFolder = fileDAO.getFileById(targetFolderId);
                if (targetFolder == null || !targetFolder.isDirectory()) {
                    Map<String, String> errorResponse = new HashMap<>();
                    errorResponse.put("success", "false");
                    errorResponse.put("message", "目标文件夹未找到");
                    ResponseUtil.sendJSONResponse(exchange, 404, errorResponse);
                    return;
                }
                if (targetFolder.getUserId() != userId) {
                    Map<String, String> errorResponse = new HashMap<>();
                    errorResponse.put("success", "false");
                    errorResponse.put("message", "无权访问目标文件夹");
                    ResponseUtil.sendJSONResponse(exchange, 403, errorResponse);
                    return;
                }
                if (targetFolder.getId() == fileToMove.getId()) {
                    Map<String, String> errorResponse = new HashMap<>();
                    errorResponse.put("success", "false");
                    errorResponse.put("message", "不能将文件移动到自身");
                    ResponseUtil.sendJSONResponse(exchange, 400, errorResponse);
                    return;
                }
                newParentPath = targetFolder.getFilePath();
                targetFolderPath = newParentPath;
            }
            
            // 构建用户上传目录
            String userUploadDir = uploadDir + userId + "/";
            
            // 构建源文件/文件夹的完整路径
            java.nio.file.Path sourcePath = java.nio.file.Paths.get(userUploadDir + fileToMove.getFilePath());
            
            // 构建目标文件/文件夹的完整路径
            String newFilePath;
            if (targetFolderPath.equals("/")) {
                // 如果移动到根目录，新路径就是文件名
                newFilePath = fileToMove.getFileName();
            } else {
                // 否则，新路径是目标文件夹路径 + "/" + 文件名
                newFilePath = targetFolderPath + "/" + fileToMove.getFileName();
            }
            
            // 检查目标路径是否存在，如果存在则生成唯一文件名/文件夹名
            java.nio.file.Path targetPath = java.nio.file.Paths.get(userUploadDir + newFilePath);
            if (Files.exists(targetPath)) {
                String targetDirPath = targetFolderPath.equals("/") ? userUploadDir : userUploadDir + targetFolderPath;
                String uniqueName = getUniqueFileName(targetDirPath, fileToMove.getFileName());
                
                if (targetFolderPath.equals("/")) {
                    newFilePath = uniqueName;
                } else {
                    newFilePath = targetFolderPath + "/" + uniqueName;
                }
                
                targetPath = java.nio.file.Paths.get(userUploadDir + newFilePath);
            }
            
            // 移动实际文件/文件夹
            if (Files.exists(sourcePath)) {
                // 确保目标目录存在
                Files.createDirectories(targetPath.getParent());
                // 移动文件/文件夹
                Files.move(sourcePath, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }
            
            // 更新文件的filePath
            String oldFilePath = fileToMove.getFilePath();
            fileToMove.setFilePath(newFilePath);
            
            // 更新数据库中的文件路径和父目录路径
            fileDAO.updateFilePath(fileId, newFilePath, newParentPath);
            
            // 如果是文件夹，递归更新该文件夹下所有文件和子文件夹的路径
            if (fileToMove.isDirectory()) {
                // 调用递归方法更新所有层级的子文件路径
                updateChildFilePaths(userId, oldFilePath, newFilePath);
            }
            
                Map<String, String> response = new HashMap<>();
                response.put("success", "true");
                response.put("message", "文件移动成功");
                ResponseUtil.sendJSONResponse(exchange, 200, response);
        } catch (Exception e) {
            e.printStackTrace();
            Map<String, String> errorResponse = new HashMap<>();
                errorResponse.put("success", "false");
                errorResponse.put("message", "文件移动失败");
                ResponseUtil.sendJSONResponse(exchange, 500, errorResponse);
        }
    }
    
    // 辅助方法：删除目录
    private void deleteDirectory(java.io.File dir) throws IOException {
        if (!dir.exists()) {
            System.out.println("目录不存在: " + dir.getAbsolutePath());
            return;
        }
        
        java.io.File[] files = dir.listFiles();
        if (files != null) {
            System.out.println("正在删除目录内容: " + dir.getAbsolutePath() + ", 文件数量: " + files.length);
            for (java.io.File file : files) {
                if (file.isDirectory()) {
                    // 递归删除子目录
                    deleteDirectory(file);
                } else {
                    // 删除文件
                    boolean deleted = file.delete();
                    System.out.println("删除文件: " + file.getAbsolutePath() + ", 结果: " + deleted);
                }
            }
        }
        
        // 删除空目录
        boolean deleted = dir.delete();
        System.out.println("删除目录: " + dir.getAbsolutePath() + ", 结果: " + deleted);
    }
    
    // 处理文件重命名请求
    private void handleRenameFile(HttpExchange exchange, int userId) throws IOException {
        try {
            // 读取请求体
            InputStream is = exchange.getRequestBody();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                }
            }
            
            // 解析JSON请求
            Gson gson = new Gson();
            Type type = new TypeToken<Map<String, Object>>(){}.getType();
            Map<String, Object> requestData = gson.fromJson(sb.toString(), type);
            
            // 处理不同类型的值
            String fileIdStr = String.valueOf(requestData.get("fileId"));
            String newName = String.valueOf(requestData.get("newName"));
            if (fileIdStr == null || newName == null || newName.trim().isEmpty()) {
                Map<String, String> errorResponse = new HashMap<>();
                errorResponse.put("success", "false");
                errorResponse.put("message", "缺少必要参数：fileId或newName");
                ResponseUtil.sendJSONResponse(exchange, 400, errorResponse);
                return;
            }
            
            int fileId = Integer.parseInt(fileIdStr);
            
            // 验证文件存在且属于当前用户
            File file = fileDAO.getFileById(fileId);
            if (file == null || file.getUserId() != userId) {
                Map<String, String> errorResponse = new HashMap<>();
                errorResponse.put("success", "false");
                errorResponse.put("message", "文件不存在或无权访问");
                ResponseUtil.sendJSONResponse(exchange, 404, errorResponse);
                return;
            }
            
            // 构建用户上传目录
            String userUploadDir = uploadDir + userId + "/";
            
            // 获取原文件路径
            String oldFilePath = userUploadDir + file.getFilePath();
            
            // 从file_path中解析父路径
            String filePath = file.getFilePath();
            String parentPath;
            // 确定父路径
            int lastSlashIndex = filePath.lastIndexOf('/');
            if (lastSlashIndex == -1) {
                // 根目录下的文件
                parentPath = "/";
            } else {
                // 子目录下的文件
                parentPath = filePath.substring(0, lastSlashIndex);
            }
            
            // 如果是目录，还需要更新其所有子文件的路径
            if (file.isDirectory()) {
                // 确保新的目录名唯一
                String uniqueNewDirName = getUniqueFileName(userUploadDir + parentPath, newName);
                String newDirPath = userUploadDir + parentPath + "/" + uniqueNewDirName;
                
                // 计算新的文件夹路径，确保根目录下的文件夹路径格式正确
                String oldFolderPath = file.getFilePath();
                String newFolderPath = parentPath.equals("/") ? uniqueNewDirName : parentPath + "/" + uniqueNewDirName;
                
                try {
                    // 重命名实际目录
                    java.io.File oldDir = new java.io.File(oldFilePath);
                    java.io.File newDir = new java.io.File(newDirPath);
                    
                    if (oldDir.exists()) {
                        boolean renamed = oldDir.renameTo(newDir);
                        if (!renamed) {
                            // 如果renameTo失败，尝试使用Files.move
                            try {
                                java.nio.file.Files.move(oldDir.toPath(), newDir.toPath(), StandardCopyOption.REPLACE_EXISTING);
                            } catch (IOException e) {
                                Map<String, String> errorResponse = new HashMap<>();
                                errorResponse.put("success", "false");
                                errorResponse.put("message", "重命名文件夹失败: " + e.getMessage());
                                ResponseUtil.sendJSONResponse(exchange, 500, errorResponse);
                                return;
                            }
                        }
                    }
                    
                    // 更新数据库中的文件夹路径
                    fileDAO.updateFilePath(fileId, newFolderPath, parentPath);
                    
                    // 递归更新所有子文件的路径
                    updateChildFilePaths(userId, oldFolderPath, newFolderPath);
                    
                    Map<String, String> response = new HashMap<>();
                    response.put("success", "true");
                    response.put("message", "文件夹重命名成功");
                    ResponseUtil.sendJSONResponse(exchange, 200, response);
                } catch (Exception e) {
                    e.printStackTrace();
                    Map<String, String> errorResponse = new HashMap<>();
                    errorResponse.put("success", "false");
                    errorResponse.put("message", "重命名文件夹失败: " + e.getMessage());
                    ResponseUtil.sendJSONResponse(exchange, 500, errorResponse);
                }
            } else {
                // 处理普通文件重命名
                String parentDirPath = new java.io.File(oldFilePath).getParent();
                
                // 确保新的文件名唯一
                String uniqueNewFileName = getUniqueFileName(parentDirPath + "/", newName);
                String newFilePath = parentDirPath + "/" + uniqueNewFileName;
                
                try {
                    // 重命名实际文件
                    java.io.File oldFile = new java.io.File(oldFilePath);
                    java.io.File newFile = new java.io.File(newFilePath);
                    
                    if (oldFile.exists()) {
                        boolean renamed = oldFile.renameTo(newFile);
                        if (!renamed) {
                            // 如果renameTo失败，尝试使用Files.move
                            try {
                                java.nio.file.Files.move(oldFile.toPath(), newFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                            } catch (IOException e) {
                                Map<String, String> errorResponse = new HashMap<>();
                                errorResponse.put("success", "false");
                                errorResponse.put("message", "重命名文件失败: " + e.getMessage());
                                ResponseUtil.sendJSONResponse(exchange, 500, errorResponse);
                                return;
                            }
                        }
                    }
                    
                    // 更新数据库中的文件名
                    fileDAO.updateFileName(fileId, uniqueNewFileName);
                    
                    Map<String, String> response = new HashMap<>();
                    response.put("success", "true");
                    response.put("message", "文件重命名成功");
                    ResponseUtil.sendJSONResponse(exchange, 200, response);
                } catch (Exception e) {
                    e.printStackTrace();
                    Map<String, String> errorResponse = new HashMap<>();
                    errorResponse.put("success", "false");
                    errorResponse.put("message", "重命名文件失败: " + e.getMessage());
                    ResponseUtil.sendJSONResponse(exchange, 500, errorResponse);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("success", "false");
            errorResponse.put("message", "文件重命名失败: " + e.getMessage());
            ResponseUtil.sendJSONResponse(exchange, 500, errorResponse);
        }
    }
    
    // 递归更新子文件路径
    private void updateChildFilePaths(int userId, String oldParentPath, String newParentPath) throws SQLException {
        // 获取指定父路径下的所有文件
        List<File> childFiles = fileDAO.getFilesInFolder(userId, oldParentPath);
        
        for (File childFile : childFiles) {
            String oldChildPath = childFile.getFilePath();
            String newChildPath;
            
            // 替换旧的父路径为新的父路径
            if (oldChildPath.startsWith(oldParentPath + "/")) {
                newChildPath = oldChildPath.replaceFirst("^" + java.util.regex.Pattern.quote(oldParentPath + "/"), newParentPath + "/");
            } else if (oldParentPath.equals("/") && !newParentPath.equals("/")) {
                // 如果原父路径是根目录("/")，新路径不是根目录
                newChildPath = newParentPath + "/" + oldChildPath;
            } else if (!oldParentPath.equals("/") && newParentPath.equals("/")) {
                // 如果原父路径不是根目录，新路径是根目录
                // 这种情况理论上不应该发生，但为了完整性处理
                newChildPath = oldChildPath.replaceFirst("^" + java.util.regex.Pattern.quote(oldParentPath + "/"), "/");
            } else {
                // 一般情况：直接替换
                newChildPath = oldChildPath.replace(oldParentPath, newParentPath);
            }
            
            // 更新数据库中的文件路径
            fileDAO.updateFilePath(childFile.getId(), newChildPath, newParentPath);
            
            // 如果是子目录，递归更新其子文件路径
            if (childFile.isDirectory()) {
                updateChildFilePaths(userId, oldChildPath, newChildPath);
            }
        }
    }
    

    
    private void handleUploadFolder(HttpExchange exchange, int userId) throws IOException {
        try {
            User user = userDAO.getUserById(userId);
            if (user == null) {
                ResponseUtil.sendErrorResponse(exchange, 404, "用户未找到");
                return;
            }

            // Parse multipart form data with multiple files
            Map<String, Object> formData = parseMultipartFormDataForFolder(exchange);
            List<String> tempFilePaths = (List<String>) formData.get("tempFilePath");
            List<String> fileNames = (List<String>) formData.get("fileName");
            
            // 安全地处理文件大小列表，处理可能的类型转换
            Object fileSizeObj = formData.get("fileSize");
            List<Long> fileSizes;
            if (fileSizeObj instanceof List) {
                List<?> rawFileSizes = (List<?>) fileSizeObj;
                fileSizes = new ArrayList<>();
                for (Object obj : rawFileSizes) {
                    if (obj instanceof Long) {
                        fileSizes.add((Long) obj);
                    } else if (obj instanceof Integer) {
                        fileSizes.add(((Integer) obj).longValue());
                    } else if (obj instanceof String) {
                        try {
                            fileSizes.add(Long.parseLong((String) obj));
                        } catch (NumberFormatException e) {
                            ResponseUtil.sendErrorResponse(exchange, 400, "无效的文件大小: " + obj);
                            return;
                        }
                    } else {
                        ResponseUtil.sendErrorResponse(exchange, 400, "无效的文件大小类型: " + (obj != null ? obj.getClass().getName() : "null"));
                        return;
                    }
                }
            } else {
                ResponseUtil.sendErrorResponse(exchange, 400, "文件大小数据格式错误");
                return;
            }
            
            String parentPath = (String) formData.getOrDefault("parentPath", "/");

            if (tempFilePaths == null || fileNames == null || tempFilePaths.isEmpty()) {
                ResponseUtil.sendErrorResponse(exchange, 400, "未上传文件夹内容");
                return;
            }

            // Calculate total file size
            long totalSize = 0;
            for (Long size : fileSizes) {
                totalSize += size;
            }

            // Check disk quota
            long realQuota = netdisk.util.QuotaUtil.calculateRealQuota(user);
            if (user.getUsedSpace() + totalSize > realQuota) {
                // Clean up temp files
                for (String tempPath : tempFilePaths) {
                    new java.io.File(tempPath).delete();
                }
                ResponseUtil.sendErrorResponse(exchange, 400, "磁盘配额已超出");
                return;
            }

            // Get folder name from the first file's path
            String firstFileName = fileNames.get(0);
            String folderName = firstFileName.split("/")[0];
            
            // Create user upload directory if it doesn't exist
            String userUploadDir = uploadDir + userId + "/";
            java.io.File uploadDirectory = new java.io.File(userUploadDir);
            if (!uploadDirectory.exists()) {
                uploadDirectory.mkdirs();
            }
            
            // Get unique folder name to avoid conflicts
            String uniqueFolderName = getUniqueFileName(userUploadDir, folderName);
            String folderPath = userUploadDir + uniqueFolderName + "/";

            // Create folder in upload directory
            java.io.File folder = new java.io.File(folderPath);
            if (!folder.mkdirs()) {
                // Clean up temp files
                for (String tempPath : tempFilePaths) {
                    new java.io.File(tempPath).delete();
                }
                ResponseUtil.sendErrorResponse(exchange, 500, "创建文件夹失败");
                return;
            }

            // Save all files to the folder and create subfolder records
            long totalUploadedSize = 0;
            
            // Track created folders to avoid duplicates
            Set<String> createdFolders = new HashSet<>();
            createdFolders.add(uniqueFolderName);
            
            for (int i = 0; i < tempFilePaths.size(); i++) {
                String tempFilePath = tempFilePaths.get(i);
                String fileName = fileNames.get(i);
                long fileSize = fileSizes.get(i);

                java.io.File tempFile = new java.io.File(tempFilePath);
                String relativeFilePath = fileName.substring(folderName.length());
                String filePath = folderPath + relativeFilePath;

                // Create parent directories if needed
                java.io.File destFile = new java.io.File(filePath);
                if (!destFile.getParentFile().exists()) {
                    destFile.getParentFile().mkdirs();
                }

                // Move the file using Files.copy to ensure proper encoding
                Files.move(tempFile.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                totalUploadedSize += fileSize;

                // Process nested folders
                String[] pathParts = relativeFilePath.split("/");
                StringBuilder currentPath = new StringBuilder(uniqueFolderName);
                String currentParentPath = uniqueFolderName;
                
                // Create database records for all subfolders
                for (int j = 0; j < pathParts.length - 1; j++) {
                    String folderPart = pathParts[j];
                    if (folderPart.isEmpty()) continue;
                    
                    currentPath.append("/").append(folderPart);
                    String fullFolderPath = currentPath.toString();
                    
                    // Only create if not already created
                    if (!createdFolders.contains(fullFolderPath)) {
                        File subFolderRecord = new File();
                        subFolderRecord.setUserId(userId);
                        subFolderRecord.setFileName(folderPart);
                        subFolderRecord.setFilePath(fullFolderPath);
                        subFolderRecord.setFileType("folder");
                        subFolderRecord.setFileSize(0);
                        subFolderRecord.setUploadTime(System.currentTimeMillis());
                        subFolderRecord.setDirectory(true);
                        subFolderRecord.setParentPath(currentParentPath);
                        fileDAO.addFile(subFolderRecord);
                        
                        createdFolders.add(fullFolderPath);
                    }
                    
                    currentParentPath = fullFolderPath;
                }

                // Update database with file record
                File file = new File();
                file.setUserId(userId);
                file.setFileName(new java.io.File(fileName).getName());
                file.setFilePath(uniqueFolderName + relativeFilePath);
                file.setFileType(fileName.substring(fileName.lastIndexOf(".") + 1));
                file.setFileSize(fileSize);
                file.setUploadTime(System.currentTimeMillis());
                file.setDirectory(false);
                file.setParentPath(currentParentPath);
                fileDAO.addFile(file);
            }

            // Create folder record in database
            File folderRecord = new File();
            folderRecord.setUserId(userId);
            folderRecord.setFileName(folderName);
            folderRecord.setFilePath(uniqueFolderName);
            folderRecord.setFileType("folder");
            folderRecord.setFileSize(0);
            folderRecord.setUploadTime(System.currentTimeMillis());
            folderRecord.setDirectory(true);
            folderRecord.setParentPath(parentPath);
            fileDAO.addFile(folderRecord);

            // Update user used space
            userDAO.updateUserUsedSpace(userId, totalUploadedSize);

            ResponseUtil.sendSuccessResponse(exchange, "Folder uploaded successfully");
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "文件夹上传失败");
        }
    }
    
    // 通用的多部分表单数据解析方法（修复二进制文件损坏问题）
    private Map<String, Object> parseMultipartFormDataInternal(HttpExchange exchange, boolean multipleFiles, Charset charset) throws IOException {
        Map<String, Object> formData = new HashMap<>();
        InputStream inputStream = exchange.getRequestBody();

        // Read boundary
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.contains("boundary=")) {
            throw new IOException("Invalid Content-Type: missing boundary");
        }
        String boundary = contentType.split("boundary=")[1];
        byte[] boundaryBytes = ("--" + boundary).getBytes(StandardCharsets.US_ASCII);
        // Read the entire request body as bytes
        byte[] requestBody = inputStream.readAllBytes();

        // 多文件和单文件处理的集合准备
        List<String> tempFilePaths = multipleFiles ? new ArrayList<>() : null;
        List<String> fileNames = multipleFiles ? new ArrayList<>() : null;
        List<Long> fileSizes = multipleFiles ? new ArrayList<>() : null;
        
        String singleTempFilePath = null;
        String singleFileName = null;
        long singleFileSize = 0;
        Map<String, String> textFields = new HashMap<>();

        // 解析 multipart 数据
        int pos = 0;
        while (pos < requestBody.length) {
            // 查找下一个 boundary
            int boundaryStart = indexOf(requestBody, boundaryBytes, pos);
            if (boundaryStart == -1) break;
            
            // 跳过 boundary 和 CRLF
            pos = boundaryStart + boundaryBytes.length;
            if (pos + 2 <= requestBody.length && requestBody[pos] == '\r' && requestBody[pos + 1] == '\n') {
                pos += 2;
            } else if (pos + 2 <= requestBody.length && requestBody[pos] == '-' && requestBody[pos + 1] == '-') {
                // 结束标记
                break;
            }
            
            // 查找 headers 结束位置（\r\n\r\n）
            byte[] headerEndMarker = "\r\n\r\n".getBytes(StandardCharsets.US_ASCII);
            int headerEnd = indexOf(requestBody, headerEndMarker, pos);
            if (headerEnd == -1) break;
            
            // 提取 headers
            String headers = new String(requestBody, pos, headerEnd - pos, StandardCharsets.UTF_8);
            pos = headerEnd + 4; // 跳过 \r\n\r\n
            
            // 查找下一个 boundary 的位置
            int nextBoundary = indexOf(requestBody, boundaryBytes, pos);
            if (nextBoundary == -1) break;
            
            // 文件内容在当前位置到下一个 boundary 之间（需要去掉末尾的 \r\n）
            int contentEnd = nextBoundary - 2; // 去掉 \r\n
            if (contentEnd < pos) contentEnd = nextBoundary;
            
            // 提取字段名
            String fieldName = null;
            if (headers.contains("name=\"")) {
                int nameStart = headers.indexOf("name=\"") + 6;
                int nameEnd = headers.indexOf("\"", nameStart);
                if (nameEnd > nameStart) {
                    fieldName = headers.substring(nameStart, nameEnd);
                }
            }
            
            // 检查是否是文件字段
            if (headers.contains("filename=\"")) {
                // 提取文件名
                int fileNameStart = headers.indexOf("filename=\"") + 10;
                int fileNameEnd = headers.indexOf("\"", fileNameStart);
                String fileName = null;
                if (fileNameEnd > fileNameStart) {
                    fileName = headers.substring(fileNameStart, fileNameEnd);
                    if (fileName != null && !fileName.isEmpty()) {
                        fileName = URLDecoder.decode(fileName, StandardCharsets.UTF_8);
                    }
                }
                
                // 提取文件内容（二进制安全）
                int contentLength = contentEnd - pos;
                byte[] fileBytes = new byte[contentLength];
                System.arraycopy(requestBody, pos, fileBytes, 0, contentLength);
                
                // 创建临时文件
                java.io.File tempFile = java.io.File.createTempFile("upload", ".tmp");
                try (FileOutputStream fos = new FileOutputStream(tempFile)) {
                    fos.write(fileBytes);
                }
                
                long fileSize = tempFile.length();
                
                if (multipleFiles) {
                    // 在文件夹上传中，我们期望处理用户指定的文件名（包含路径信息）
                    // 这些是通过FormData.append('fileNames', ...)发送的，而不是从文件头获取的
                    // 但实际上传的文件信息仍从multipart header中获取
                    // 我们需要先检查当前字段是不是通过append('fileNames', ...)发送的
                    // 由于multipart格式的限制，我们直接使用从header解析得到的信息
                    // 但需要确保这些信息是正确的
                    tempFilePaths.add(tempFile.getAbsolutePath());
                    fileNames.add(fileName); // 这里获取的是file.webkitRelativePath
                    fileSizes.add(fileSize);
                } else {
                    singleTempFilePath = tempFile.getAbsolutePath();
                    singleFileName = fileName;
                    singleFileSize = fileSize;
                }
            } else if (fieldName != null) {
                // 文本字段 - 在multipleFiles和singleFile模式下都处理
                int contentLength = contentEnd - pos;
                String textValue = new String(requestBody, pos, contentLength, StandardCharsets.UTF_8);
                
                if (multipleFiles) {
                    // 对于多文件模式，我们需要特殊处理文本字段
                    // 将文本字段存储在formData map中，而不是textFields
                    if ("parentPath".equals(fieldName)) {
                        formData.put(fieldName, textValue.trim());
                    }
                } else {
                    textFields.put(fieldName, textValue.trim());
                }
            }
            
            pos = nextBoundary;
        }

        if (multipleFiles) {
            formData.put("tempFilePath", tempFilePaths);
            formData.put("fileName", fileNames);
            formData.put("fileSize", fileSizes);
        } else {
            singleFileName = textFields.getOrDefault("fileName", singleFileName);
            
            if (singleTempFilePath != null && singleFileName != null) {
                formData.put("tempFilePath", singleTempFilePath);
                formData.put("fileName", singleFileName);
                formData.put("fileSize", singleFileSize);
            }
            
            formData.putAll(textFields);
        }
        return formData;
    }
    
    // 辅助方法：在字节数组中查找子数组
    private int indexOf(byte[] array, byte[] target, int start) {
        if (target.length == 0) return start;
        
        outer:
        for (int i = start; i <= array.length - target.length; i++) {
            for (int j = 0; j < target.length; j++) {
                if (array[i + j] != target[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }
    // 处理多文件上传（文件夹）的包装方法
    private Map<String, Object> parseMultipartFormDataForFolder(HttpExchange exchange) throws IOException {
        // 现在前端直接将路径信息作为文件名发送，所以我们可以使用标准的解析逻辑
        Map<String, Object> formData = parseMultipartFormDataInternal(exchange, true, StandardCharsets.UTF_8);
        return formData;
    }

    // 处理单文件上传的包装方法
    private Map<String, Object> parseMultipartFormData(HttpExchange exchange) throws IOException {
        return parseMultipartFormDataInternal(exchange, false, StandardCharsets.ISO_8859_1);
    }

    // 处理文件夹下载请求
    private void handleDownloadFolder(HttpExchange exchange, int userId) throws IOException {
        java.io.File zipFile = null;
        
        try {
            // 解析查询参数
            String query = exchange.getRequestURI().getQuery();
            Map<String, String> params = parseQueryString(query);
            
            // 检查是否是通过分享码下载
            String shareCode = params.get("shareCode");
            File folder = null;
            int actualUserId = userId;
            
            if (shareCode != null && !shareCode.isEmpty()) {
                // 通过分享码下载
                System.out.println("通过分享码下载文件夹: " + shareCode);
                
                try {
                    Share share = shareDAO.getShareByCode(shareCode);
                    if (share == null) {
                        ResponseUtil.sendErrorResponse(exchange, 404, "分享不存在");
                        return;
                    }
                    
                    // 检查分享是否过期
                    if (share.getExpireTime() != null && share.getExpireTime() < System.currentTimeMillis()) {
                        ResponseUtil.sendErrorResponse(exchange, 410, "分享已过期");
                        return;
                    }
                    
                    // 获取文件夹信息
                    folder = fileDAO.getFileById(share.getFileId());
                    if (folder == null || !folder.isDirectory()) {
                        ResponseUtil.sendErrorResponse(exchange, 404, "文件夹不存在");
                        return;
                    }
                    
                    actualUserId = folder.getUserId();
                    
                } catch (SQLException e) {
                    System.out.println("数据库错误: " + e.getMessage());
                    e.printStackTrace();
                    ResponseUtil.sendErrorResponse(exchange, 500, "数据库错误");
                    return;
                }
            } else {
                // 普通下载（需要用户ID）
                String folderPath = params.get("path") != null ? params.get("path") : "/";
                System.out.println("开始处理文件夹下载请求: 用户ID=" + userId + ", 文件夹路径=" + folderPath);
                
                // 获取文件夹信息
                try {
                    folder = fileDAO.getFileByPath(userId, folderPath);
                } catch (SQLException e) {
                    System.out.println("数据库错误: " + e.getMessage());
                    e.printStackTrace();
                    ResponseUtil.sendErrorResponse(exchange, 500, "数据库错误");
                    return;
                }
                
                if (folder == null || !folder.isDirectory()) {
                    System.out.println("文件夹不存在或不是目录: " + folderPath);
                    ResponseUtil.sendErrorResponse(exchange, 404, "文件夹不存在");
                    return;
                }
            }

            // 构建完整的文件夹路径
            String userUploadDir = uploadDir + actualUserId + "/";
            java.io.File directory = new java.io.File(userUploadDir + folder.getFilePath());
            
            if (!directory.exists() || !directory.isDirectory()) {
                System.out.println("文件夹在磁盘上不存在或不是目录: " + directory.getAbsolutePath());
                ResponseUtil.sendErrorResponse(exchange, 404, "文件夹不存在");
                return;
            }

            // 生成UUID作为zip文件标识
            String uuid = UUID.randomUUID().toString();
            String zipFileName = uuid + ".zip";
            
            // 创建用户下载目录（如果不存在）
            java.io.File userDir = new java.io.File(userUploadDir);
            if (!userDir.exists()) {
                System.out.println("创建用户上传目录: " + userUploadDir);
                userDir.mkdirs();
            }
            
            // 创建zip文件
            zipFile = new java.io.File(userUploadDir, zipFileName);
            
            System.out.println("开始压缩文件夹到: " + zipFile.getAbsolutePath());
            
            // 压缩文件夹到临时zip文件
            try (java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(
                    new FileOutputStream(zipFile))) {
                
                // 使用文件夹名称作为zip内的根目录
                zipDirectory(directory, folder.getFileName(), zos);
            }
            
            System.out.println("文件夹压缩完成，文件大小: " + zipFile.length() + " 字节");
            
            // 重定向到下载链接 - 通过uploads路由访问zip文件
            String redirectUrl = "/uploads/" + actualUserId + "/" + zipFileName;
            exchange.getResponseHeaders().set("Location", redirectUrl);
            exchange.sendResponseHeaders(302, -1);
            
            System.out.println("重定向到下载链接: " + redirectUrl);
            
            // 注意：zip文件会在24小时后被定时任务自动清理
        } catch (IOException e) {
            System.out.println("文件处理错误: " + e.getMessage());
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "文件处理错误: " + e.getMessage());
        } catch (Exception e) {
            System.out.println("未知错误: " + e.getMessage());
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "服务器内部错误: " + e.getMessage());
        } finally {
            // zip文件会在24小时后被定时任务自动清理
            if (zipFile != null && zipFile.exists()) {
                System.out.println("临时zip文件已创建: " + zipFile.getAbsolutePath() + ", 将在24小时后自动清理");
            }
        }
    }
    
    // 压缩目录为ZIP文件
    private void zipDirectory(java.io.File folder, String folderName, java.util.zip.ZipOutputStream zos) throws IOException {
        java.io.File[] files = folder.listFiles();
        if (files == null) return;
        
        for (java.io.File file : files) {
            if (file.isDirectory()) {
                zipDirectory(file, folderName + "/" + file.getName(), zos);
            } else {
                // 添加文件到ZIP
                java.util.zip.ZipEntry zipEntry = new java.util.zip.ZipEntry(folderName + "/" + file.getName());
                zos.putNextEntry(zipEntry);
                
                // 写入文件内容
                try (FileInputStream fis = new FileInputStream(file)) {
                    byte[] buffer = new byte[4096];
                    int bytesRead;
                    while ((bytesRead = fis.read(buffer)) != -1) {
                        zos.write(buffer, 0, bytesRead);
                    }
                }
                zos.closeEntry();
            }
        }
    }

    private Map<String, String> parseQueryString(String query) {
        Map<String, String> params = new HashMap<>();
        if (query != null) {
            String[] pairs = query.split("&");
            for (String pair : pairs) {
                String[] keyValue = pair.split("=");
                if (keyValue.length == 2) {
                    params.put(keyValue[0], URLDecoder.decode(keyValue[1], StandardCharsets.UTF_8));
                }
            }
        }
        return params;
    }
}

