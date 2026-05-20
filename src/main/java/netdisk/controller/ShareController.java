package netdisk.controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import netdisk.dao.ShareDAO;
import netdisk.dao.FileDAO;
import netdisk.dao.UserDAO;
import netdisk.model.Share;
import netdisk.model.File;
import netdisk.model.User;
import netdisk.util.ResponseUtil;

import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import netdisk.util.DBUtil;

public class ShareController implements HttpHandler {
    private ShareDAO shareDAO = new ShareDAO();
    private FileDAO fileDAO = new FileDAO();
    private UserDAO userDAO = new UserDAO();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        
        // 处理分享页面访问
        if (path.startsWith("/share/")) {
            try {
                String shareCode = path.substring(7); // 提取分享码
                // 直接跳转到分享页面，让前端处理
                String redirectUrl = "/share.html?shareCode=" + shareCode;
                exchange.getResponseHeaders().set("Location", redirectUrl);
                exchange.sendResponseHeaders(302, -1);
            } catch (Exception e) {
                ResponseUtil.sendErrorResponse(exchange, 500, "内部服务器错误");
            }
            return;
        }
        
        // 处理API请求
        if (path.startsWith("/api/share/")) {
            String[] pathParts = path.split("/");
            if (pathParts.length < 4) {
                ResponseUtil.sendErrorResponse(exchange, 400, "无效的路径");
                return;
            }
            
            String action = pathParts[3];
            
            try {
                switch (action) {
                    case "download":
                        handleDownloadShare(exchange);
                        break;
                    case "info":
                        handleGetShareInfo(exchange);
                        break;
                    case "verify":
                        handleVerifyPassword(exchange);
                        break;
                    case "create":
                        handleCreateShare(exchange);
                        break;
                    case "check":
                        handleCheckShare(exchange);
                        break;
                    case "delete":
                        handleDeleteShare(exchange);
                        break;
                    case "save":
                        handleSaveToMyDisk(exchange);
                        break;
                    case "search":
                        handleSearch(exchange);
                        break;
                    case "public":
                        handleGetPublicShares(exchange);
                        break;
                    default:
                        ResponseUtil.sendErrorResponse(exchange, 404, "未知操作: " + action);
                }
            } catch (Exception e) {
                e.printStackTrace();
                ResponseUtil.sendErrorResponse(exchange, 500, "内部服务器错误: " + e.getMessage());
            }
        }
    }
    
    // 检查文件是否已有分享
    private void handleCheckShare(HttpExchange exchange) throws SQLException, IOException {
        Map<String, String> params = parseQueryParameters(exchange);
        String fileIdStr = params.get("fileId");
        
        if (fileIdStr == null || fileIdStr.isEmpty()) {
            ResponseUtil.sendErrorResponse(exchange, 400, "文件ID不能为空");
            return;
        }
        
        try {
            int fileId = Integer.parseInt(fileIdStr);
            Share share = shareDAO.getValidShareByFileId(fileId);
            
            System.out.println("检查分享状态: fileId=" + fileId + ", 找到分享=" + (share != null));
            
            Map<String, Object> result = new HashMap<>();
            if (share != null) {
                // 找到有效的分享
                System.out.println("已有分享: shareCode=" + share.getShareCode());
                result.put("hasShare", true);
                
                // 获取文件信息
                File file = fileDAO.getFileById(fileId);
                if (file != null) {
                    Map<String, Object> shareData = new HashMap<>();
                    shareData.put("shareCode", share.getShareCode());
                    shareData.put("shareLink", "/share/" + share.getShareCode());
                    shareData.put("hasPassword", share.getPassword() != null && !share.getPassword().isEmpty());
                    shareData.put("createTime", share.getCreateTime());
                    shareData.put("expireTime", share.getExpireTime());
                    shareData.put("fileName", file.getFileName());
                    shareData.put("fileId", fileId);
                    shareData.put("allowSearch", share.isAllowSearch()); // 添加是否允许搜索的字段
                    
                    result.put("shareData", shareData);
                }
            } else {
                // 没有找到分享
                System.out.println("未找到分享");
                result.put("hasShare", false);
            }
            
            ResponseUtil.sendSuccessResponse(exchange, result);
        } catch (NumberFormatException e) {
            ResponseUtil.sendErrorResponse(exchange, 400, "无效的文件ID");
        }
    }

    private void handleDownloadShare(HttpExchange exchange) throws SQLException, IOException {
        // 从路径中提取分享码
        String path = exchange.getRequestURI().getPath();
        String shareCode = null;
        
        // 从路径中提取分享码 /api/share/download/{shareCode}
        String[] pathParts = path.split("/");
        if (pathParts.length >= 5) {
            shareCode = pathParts[4];
        }
        
        if (shareCode == null || shareCode.isEmpty()) {
            ResponseUtil.sendErrorResponse(exchange, 400, "分享码不能为空");
            return;
        }
        
        // 通过分享码获取分享信息
        Share share = shareDAO.getShareByCode(shareCode);
        if (share == null) {
            ResponseUtil.sendErrorResponse(exchange, 404, "分享不存在");
            return;
        }
        
        // 检查分享是否过期
        if (share.getExpireTime() != null && share.getExpireTime() < System.currentTimeMillis()) {
            ResponseUtil.sendErrorResponse(exchange, 400, "分享已过期");
            return;
        }
        
        // 增加下载次数
        shareDAO.incrementDownloadCount(share.getId());
        
        // 获取文件信息
        File file = fileDAO.getFileById(share.getFileId());
        if (file == null) {
            ResponseUtil.sendErrorResponse(exchange, 404, "文件不存在");
            return;
        }
        
        // 关键修改：文件直接通过uploads路由下载
        if (!share.isFolder()) {
            // 普通文件下载，直接跳转到uploads路由
            String userId = String.valueOf(file.getUserId());
            String filePath = file.getFilePath().replace("\\", "/");
            
            // 构建uploads路径
            String redirectUrl = "/uploads/" + userId + "/" + URLEncoder.encode(filePath, "UTF-8");
            
            exchange.getResponseHeaders().set("Location", redirectUrl);
            exchange.sendResponseHeaders(302, -1);
        } else {
            // 文件夹下载，生成ZIP并通过uploads路由下载
            String redirectUrl = "/api/files/download-folder?shareCode=" + shareCode;
            exchange.getResponseHeaders().set("Location", redirectUrl);
            exchange.sendResponseHeaders(302, -1);
        }
    }

    private void handleGetShareInfo(HttpExchange exchange) throws SQLException, IOException {
        // 实现获取分享信息的逻辑
        String path = exchange.getRequestURI().getPath();
        String shareCode = null;
        
        // 从路径中提取分享码 /api/share/info/{shareCode}
        String[] pathParts = path.split("/");
        if (pathParts.length >= 5) {
            shareCode = pathParts[4];
        }
        
        // 如果路径中没有，尝试从查询参数获取
        if (shareCode == null || shareCode.isEmpty()) {
            Map<String, String> params = parseQueryParameters(exchange);
            shareCode = params.get("shareCode");
        }
        
        System.out.println("获取分享信息: shareCode=" + shareCode);
        
        if (shareCode == null || shareCode.isEmpty()) {
            ResponseUtil.sendErrorResponse(exchange, 400, "分享码不能为空");
            return;
        }

        Share share = shareDAO.getShareByCode(shareCode);
        if (share == null) {
            System.out.println("分享不存在");
            ResponseUtil.sendErrorResponse(exchange, 404, "分享不存在");
            return;
        }

        // 检查分享是否过期
        if (share.getExpireTime() != null && share.getExpireTime() < System.currentTimeMillis()) {
            System.out.println("分享已过期");
            ResponseUtil.sendErrorResponse(exchange, 410, "分享已过期");
            return;
        }

        // 获取文件信息
        File file = fileDAO.getFileById(share.getFileId());
        if (file == null) {
            System.out.println("文件不存在");
            ResponseUtil.sendErrorResponse(exchange, 404, "文件不存在");
            return;
        }

        System.out.println("文件信息: fileName=" + file.getFileName() + ", fileSize=" + file.getFileSize());
        
        // 检查是否需要密码
        if (share.getPassword() != null && !share.getPassword().isEmpty()) {
            // 需要密码的分享，返回错误信息提示需要密码
            System.out.println("需要密码验证");
            ResponseUtil.sendErrorResponse(exchange, 401, "该分享需要密码访问");
            return;
        }
        
        // 不需要密码，直接返回文件信息
        Map<String, Object> fileData = new HashMap<>();
        fileData.put("fileName", file.getFileName());
        fileData.put("fileSize", file.getFileSize());
        fileData.put("fileType", file.getFileType());
        fileData.put("isFolder", share.isFolder());
        fileData.put("downloadCount", share.getDownloadCount());
        fileData.put("createTime", share.getCreateTime());
        fileData.put("expireTime", share.getExpireTime());
        
        // 获取分享者信息
        try {
            User user = userDAO.getUserById(file.getUserId());
            if (user != null) {
                fileData.put("username", user.getUsername());
            }
        } catch (Exception e) {
            System.out.println("获取用户信息失败: " + e.getMessage());
        }
        
        System.out.println("返回文件数据: " + fileData);
        ResponseUtil.sendSuccessResponse(exchange, fileData);
    }

    private void handleVerifyPassword(HttpExchange exchange) throws SQLException, IOException {
        // 实现验证密码的逻辑
        Map<String, String> params = parsePostRequestBody(exchange);
        String shareCode = params.get("shareCode");
        String password = params.get("password");

        System.out.println("验证密码: shareCode=" + shareCode + ", password=" + (password != null ? "***" : "null"));

        if (shareCode == null || shareCode.isEmpty()) {
            ResponseUtil.sendErrorResponse(exchange, 400, "分享码不能为空");
            return;
        }

        Share share = shareDAO.getShareByCode(shareCode);
        if (share == null) {
            ResponseUtil.sendErrorResponse(exchange, 404, "分享不存在");
            return;
        }

        // 检查分享是否过期
        if (share.getExpireTime() != null && share.getExpireTime() < System.currentTimeMillis()) {
            ResponseUtil.sendErrorResponse(exchange, 400, "分享已过期");
            return;
        }

        if (share.getPassword() == null || share.getPassword().isEmpty()) {
            // 没有密码的分享，直接验证通过
            File file = fileDAO.getFileById(share.getFileId());
            if (file != null) {
                Map<String, Object> fileData = new HashMap<>();
                fileData.put("fileName", file.getFileName());
                fileData.put("fileSize", file.getFileSize());
                fileData.put("fileType", file.getFileType());
                fileData.put("isFolder", share.isFolder());
                fileData.put("downloadCount", share.getDownloadCount());
                fileData.put("createTime", share.getCreateTime());
                fileData.put("expireTime", share.getExpireTime());
                
                // 获取用户信息
                try {
                    User user = userDAO.getUserById(file.getUserId());
                    if (user != null) {
                        fileData.put("username", user.getUsername());
                    }
                } catch (Exception e) {
                    System.out.println("获取用户信息失败: " + e.getMessage());
                }
                
                ResponseUtil.sendSuccessResponse(exchange, fileData);
            } else {
                ResponseUtil.sendErrorResponse(exchange, 404, "文件不存在");
            }
        } else if (password != null && password.equals(share.getPassword())) {
            // 密码正确，获取文件信息
            System.out.println("密码验证成功");
            File file = fileDAO.getFileById(share.getFileId());
            if (file != null) {
                Map<String, Object> fileData = new HashMap<>();
                fileData.put("fileName", file.getFileName());
                fileData.put("fileSize", file.getFileSize());
                fileData.put("fileType", file.getFileType());
                fileData.put("isFolder", share.isFolder());
                fileData.put("downloadCount", share.getDownloadCount());
                fileData.put("createTime", share.getCreateTime());
                fileData.put("expireTime", share.getExpireTime());
                
                // 获取用户信息
                try {
                    User user = userDAO.getUserById(file.getUserId());
                    if (user != null) {
                        fileData.put("username", user.getUsername());
                    }
                } catch (Exception e) {
                    System.out.println("获取用户信息失败: " + e.getMessage());
                }
                
                ResponseUtil.sendSuccessResponse(exchange, fileData);
            } else {
                ResponseUtil.sendErrorResponse(exchange, 404, "文件不存在");
            }
        } else {
            // 密码错误
            System.out.println("密码验证失败");
            ResponseUtil.sendErrorResponse(exchange, 401, "密码错误");
        }
    }

    // 解析查询参数
    private Map<String, String> parseQueryParameters(HttpExchange exchange) throws UnsupportedEncodingException {
        Map<String, String> params = new HashMap<>();
        String query = exchange.getRequestURI().getQuery();
        if (query != null) {
            String[] pairs = query.split("&");
            for (String pair : pairs) {
                int idx = pair.indexOf("=");
                if (idx > 0) {
                    String key = URLDecoder.decode(pair.substring(0, idx), "UTF-8");
                    String value = URLDecoder.decode(pair.substring(idx + 1), "UTF-8");
                    params.put(key, value);
                }
            }
        }
        return params;
    }
    
    // 解析POST请求体
    private Map<String, String> parsePostRequestBody(HttpExchange exchange) throws IOException {
        Map<String, String> params = new HashMap<>();
        
        // 读取请求体
        if (exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            try (InputStream is = exchange.getRequestBody()) {
                String body = new String(is.readAllBytes(), "UTF-8");
                
                // 尝试解析为JSON
                try {
                    com.google.gson.JsonParser parser = new com.google.gson.JsonParser();
                    com.google.gson.JsonObject jsonObject = parser.parse(body).getAsJsonObject();
                    
                    for (Map.Entry<String, com.google.gson.JsonElement> entry : jsonObject.entrySet()) {
                        if (entry.getValue().isJsonPrimitive()) {
                            params.put(entry.getKey(), entry.getValue().getAsString());
                        }
                    }
                } catch (Exception e) {
                    // 如果不是JSON格式，尝试解析为普通表单数据
                    String[] pairs = body.split("&");
                    for (String pair : pairs) {
                        int idx = pair.indexOf("=");
                        if (idx > 0) {
                            String key = URLDecoder.decode(pair.substring(0, idx), "UTF-8");
                            String value = URLDecoder.decode(pair.substring(idx + 1), "UTF-8");
                            params.put(key, value);
                        }
                    }
                }
            }
        }
        
        return params;
    }
    
    // 生成分享码
    private String generateShareCode() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        StringBuilder code = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            int index = (int) (Math.random() * chars.length());
            code.append(chars.charAt(index));
        }
        return code.toString();
    }
    
    // 处理删除分享请求
    private void handleDeleteShare(HttpExchange exchange) throws SQLException, IOException {
        // 检查请求方法
        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            ResponseUtil.sendErrorResponse(exchange, 405, "方法不允许，只支持POST请求");
            return;
        }
        
        // 解析请求参数
        Map<String, String> params = parsePostRequestBody(exchange);
        
        // 获取文件ID
        String fileIdStr = params.get("fileId");
        if (fileIdStr == null || fileIdStr.isEmpty()) {
            ResponseUtil.sendErrorResponse(exchange, 400, "文件ID不能为空");
            return;
        }
        
        try {
            int fileId = Integer.parseInt(fileIdStr);
            
            // 删除该文件的所有分享记录
            boolean deleted = shareDAO.deleteShareByFileId(fileId);
            
            if (deleted) {
                Map<String, Object> result = new HashMap<>();
                result.put("success", true);
                result.put("message", "分享已取消");
                ResponseUtil.sendSuccessResponse(exchange, result);
            } else {
                ResponseUtil.sendErrorResponse(exchange, 404, "未找到该文件的分享记录");
            }
        } catch (NumberFormatException e) {
            ResponseUtil.sendErrorResponse(exchange, 400, "无效的文件ID");
        }
    }
    
    // 处理保存到我的网盘请求
    private void handleSaveToMyDisk(HttpExchange exchange) throws SQLException, IOException {
        // 检查请求方法
        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            ResponseUtil.sendErrorResponse(exchange, 405, "方法不允许，只支持POST请求");
            return;
        }
        
        // 解析请求参数
        Map<String, String> params = parsePostRequestBody(exchange);
        
        String shareCode = params.get("shareCode");
        String userIdStr = params.get("userId");
        
        if (shareCode == null || shareCode.isEmpty() || userIdStr == null || userIdStr.isEmpty()) {
            ResponseUtil.sendErrorResponse(exchange, 400, "分享码和用户ID不能为空");
            return;
        }
        
        try {
            int userId = Integer.parseInt(userIdStr);
            
            // 获取分享信息
            Share share = shareDAO.getShareByCode(shareCode);
            if (share == null) {
                ResponseUtil.sendErrorResponse(exchange, 404, "分享不存在");
                return;
            }
            
            // 检查分享是否过期
            if (share.getExpireTime() != null && share.getExpireTime() < System.currentTimeMillis()) {
                ResponseUtil.sendErrorResponse(exchange, 400, "分享已过期");
                return;
            }
            
            // 获取原文件信息
            File originalFile = fileDAO.getFileById(share.getFileId());
            if (originalFile == null) {
                ResponseUtil.sendErrorResponse(exchange, 404, "原文件不存在");
                return;
            }
            
            // 检查目标用户是否有足够空间
            // 计算用户当前已用空间
            List<File> userFiles = fileDAO.getFilesByUserId(userId);
            long usedSpace = 0;
            for (File f : userFiles) {
                usedSpace += f.getFileSize();
            }
            
            // 获取用户信息
            User user = userDAO.getUserById(userId);
            if (user == null) {
                ResponseUtil.sendErrorResponse(exchange, 404, "用户不存在");
                return;
            }
            
            // 检查空间是否足够
            long realQuota = netdisk.util.QuotaUtil.calculateRealQuota(user);
            if (usedSpace + originalFile.getFileSize() > realQuota) {
                ResponseUtil.sendErrorResponse(exchange, 400, "空间不足，无法保存文件");
                return;
            }
            
            // 创建新的文件记录，复制到目标用户
            File newFile = new File();
            newFile.setUserId(userId);
            newFile.setFileName(originalFile.getFileName());
            newFile.setFilePath(originalFile.getFilePath() + "_" + System.currentTimeMillis());
            newFile.setFileType(originalFile.getFileType());
            newFile.setFileSize(originalFile.getFileSize());
            newFile.setUploadTime(System.currentTimeMillis());
            newFile.setDirectory(originalFile.isDirectory());
            newFile.setParentPath("/"); // 默认保存在根目录
            
            // 复制文件到目标用户目录（实际上只是复制数据库记录，文件本身仍存在于原位置）
            // 在真实的实现中，这里应该复制实际的文件，但为了简化，我们只创建新记录
            // 实际上，我们需要复制原始文件到新用户目录
            java.nio.file.Path originalFilePath = java.nio.file.Paths.get("uploads", String.valueOf(originalFile.getUserId()), originalFile.getFilePath());
            java.nio.file.Path newFilePath = java.nio.file.Paths.get("uploads", String.valueOf(userId), newFile.getFilePath());
            
            // 确保目标目录存在
            java.nio.file.Files.createDirectories(newFilePath.getParent());
            
            // 复制文件
            java.nio.file.Files.copy(originalFilePath, newFilePath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            
            // 保存到数据库
            fileDAO.addFile(newFile);
            
            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("message", "文件已保存到您的网盘");
            result.put("fileId", newFile.getId());
            
            ResponseUtil.sendSuccessResponse(exchange, result);
        } catch (NumberFormatException e) {
            ResponseUtil.sendErrorResponse(exchange, 400, "无效的用户ID");
        } catch (Exception e) {
            ResponseUtil.sendErrorResponse(exchange, 500, "保存文件失败: " + e.getMessage());
        }
    }
    
    // 处理搜索请求
    private void handleSearch(HttpExchange exchange) throws SQLException, IOException {
        // 检查请求方法
        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            ResponseUtil.sendErrorResponse(exchange, 405, "方法不允许，只支持GET请求");
            return;
        }
        
        // 解析查询参数
        Map<String, String> params = parseQueryParameters(exchange);
        String keyword = params.get("keyword");
        
        if (keyword == null || keyword.isEmpty()) {
            ResponseUtil.sendErrorResponse(exchange, 400, "搜索关键词不能为空");
            return;
        }
        
        try {
            // 模糊搜索公开分享的文件
            List<Map<String, Object>> searchResults = performSearch(keyword);
            
            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("data", searchResults);
            result.put("count", searchResults.size());
            
            ResponseUtil.sendSuccessResponse(exchange, result);
        } catch (Exception e) {
            ResponseUtil.sendErrorResponse(exchange, 500, "搜索失败: " + e.getMessage());
        }
    }
    
    // 执行搜索
    private List<Map<String, Object>> performSearch(String keyword) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "SELECT s.*, f.file_name, f.file_size, f.file_type, f.upload_time, u.username " +
                    "FROM shares s " +
                    "JOIN files f ON s.file_id = f.id " +
                    "JOIN users u ON f.user_id = u.id " +
                    "WHERE s.allow_search = 1 AND f.file_name LIKE ? AND (s.expire_time IS NULL OR s.expire_time > ?) " +
                    "ORDER BY f.upload_time DESC";
        
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setString(1, "%" + keyword + "%");
        pstmt.setLong(2, System.currentTimeMillis());
        ResultSet rs = pstmt.executeQuery();
        
        List<Map<String, Object>> results = new ArrayList<>();
        
        while (rs.next()) {
            Map<String, Object> item = new HashMap<>();
            item.put("shareId", rs.getInt("id"));
            item.put("shareCode", rs.getString("share_code"));
            item.put("fileName", rs.getString("file_name"));
            item.put("fileSize", rs.getLong("file_size"));
            item.put("fileType", rs.getString("file_type"));
            item.put("uploadTime", rs.getLong("upload_time"));
            item.put("username", rs.getString("username"));
            item.put("downloadCount", rs.getInt("download_count"));
            item.put("allowSearch", rs.getBoolean("allow_search"));
            
            results.add(item);
        }
        
        rs.close();
        pstmt.close();
        
        return results;
    }
    
    // 处理获取所有公开分享请求
    private void handleGetPublicShares(HttpExchange exchange) throws SQLException, IOException {
        // 检查请求方法
        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            ResponseUtil.sendErrorResponse(exchange, 405, "方法不允许，只支持GET请求");
            return;
        }
        
        try {
            // 获取所有公开分享的资源
            List<Map<String, Object>> publicShares = getPublicShares();
            
            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("data", publicShares);
            result.put("count", publicShares.size());
            
            ResponseUtil.sendSuccessResponse(exchange, result);
        } catch (Exception e) {
            ResponseUtil.sendErrorResponse(exchange, 500, "获取公开资源失败: " + e.getMessage());
        }
    }
    
    // 获取所有公开分享的资源
    private List<Map<String, Object>> getPublicShares() throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "SELECT s.*, f.file_name, f.file_size, f.file_type, f.upload_time, u.username " +
                    "FROM shares s " +
                    "JOIN files f ON s.file_id = f.id " +
                    "JOIN users u ON f.user_id = u.id " +
                    "WHERE s.allow_search = 1 AND (s.expire_time IS NULL OR s.expire_time > ?) " +
                    "ORDER BY f.upload_time DESC";
        
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setLong(1, System.currentTimeMillis());
        ResultSet rs = pstmt.executeQuery();
        
        List<Map<String, Object>> results = new ArrayList<>();
        
        while (rs.next()) {
            Map<String, Object> item = new HashMap<>();
            item.put("shareId", rs.getInt("id"));
            item.put("shareCode", rs.getString("share_code"));
            item.put("fileName", rs.getString("file_name"));
            item.put("fileSize", rs.getLong("file_size"));
            item.put("fileType", rs.getString("file_type"));
            item.put("uploadTime", rs.getLong("upload_time"));
            item.put("username", rs.getString("username"));
            item.put("downloadCount", rs.getInt("download_count"));
            item.put("allowSearch", rs.getBoolean("allow_search"));
            
            results.add(item);
        }
        
        rs.close();
        pstmt.close();
        
        return results;
    }
    
    // 处理创建分享请求
    private void handleCreateShare(HttpExchange exchange) throws SQLException, IOException {
        // 检查请求方法
        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            ResponseUtil.sendErrorResponse(exchange, 405, "方法不允许，只支持POST请求");
            return;
        }
        
        // 解析请求参数
        Map<String, String> params = parsePostRequestBody(exchange);
        
        // 获取必要参数
        String fileIdStr = params.get("fileId");
        if (fileIdStr == null || fileIdStr.isEmpty()) {
            ResponseUtil.sendErrorResponse(exchange, 400, "文件ID不能为空");
            return;
        }
        
        int fileId;
        try {
            fileId = Integer.parseInt(fileIdStr);
        } catch (NumberFormatException e) {
            ResponseUtil.sendErrorResponse(exchange, 400, "无效的文件ID");
            return;
        }
        
        // 检查文件是否存在
        File file = fileDAO.getFileById(fileId);
        if (file == null) {
            ResponseUtil.sendErrorResponse(exchange, 404, "文件不存在");
            return;
        }
        
        // 先检查是否已有有效的分享
        Share existingValidShare = shareDAO.getValidShareByFileId(fileId);
        if (existingValidShare != null) {
            // 已有有效分享，直接返回现有分享信息
            System.out.println("文件已有分享: fileId=" + fileId + ", shareCode=" + existingValidShare.getShareCode());
            
            Map<String, Object> data = new HashMap<>();
            data.put("shareCode", existingValidShare.getShareCode());
            data.put("password", existingValidShare.getPassword());
            data.put("expireTime", existingValidShare.getExpireTime());
            data.put("existing", true); // 标记这是已存在的分享
            data.put("allowSearch", existingValidShare.isAllowSearch()); // 包含是否允许搜索的设置
            
            ResponseUtil.sendSuccessResponse(exchange, data);
            return;
        }
        
        // 获取其他参数
        String password = params.get("password");
        String expireOption = params.get("expireOption");
        String customExpireTime = params.get("customExpireTime");
        String allowSearchStr = params.get("allowSearch"); // 获取是否允许搜索的参数
        boolean allowSearch = "true".equals(allowSearchStr) || "1".equals(allowSearchStr); // 转换为布尔值
        
        // 计算过期时间
        Long expireTime = null;
        if (expireOption != null) {
            switch (expireOption) {
                case "1": // 1天
                    expireTime = System.currentTimeMillis() + 24 * 60 * 60 * 1000L;
                    break;
                case "7": // 7天
                    expireTime = System.currentTimeMillis() + 7 * 24 * 60 * 60 * 1000L;
                    break;
                case "30": // 30天
                    expireTime = System.currentTimeMillis() + 30 * 24 * 60 * 60 * 1000L;
                    break;
                case "custom":
                    if (customExpireTime != null && !customExpireTime.isEmpty()) {
                        try {
                            // 首先尝试解析为时间戳（可能是秒或毫秒）
                            long timestamp = Long.parseLong(customExpireTime);
                            
                            // 判断是秒级还是毫秒级时间戳
                            // 如果时间戳小于 10000000000（2286-11-20），则认为是秒级时间戳
                            if (timestamp < 10000000000L) {
                                // 秒级时间戳，转换为毫秒
                                expireTime = timestamp * 1000;
                            } else {
                                // 毫秒级时间戳
                                expireTime = timestamp;
                            }
                        } catch (NumberFormatException e) {
                            // 如果不是数字，尝试解析为ISO格式日期
                            try {
                                expireTime = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm").parse(customExpireTime).getTime();
                            } catch (Exception ex) {
                                ResponseUtil.sendErrorResponse(exchange, 400, "无效的自定义过期时间格式");
                                return;
                            }
                        }
                    }
                    break;
                // case "0" 或其他值表示永久有效
            }
        }
        
        // 生成唯一的分享码
        String shareCode;
        boolean isUnique = false;
        int maxAttempts = 10;
        int attempts = 0;
        
        do {
            shareCode = generateShareCode();
            // 检查分享码是否已存在
            Share existingShare = shareDAO.getShareByCode(shareCode);
            isUnique = (existingShare == null);
            attempts++;
        } while (!isUnique && attempts < maxAttempts);
        
        if (!isUnique) {
            ResponseUtil.sendErrorResponse(exchange, 500, "生成分享码失败，请重试");
            return;
        }
        
        // 创建分享记录
        Share share = new Share();
        share.setFileId(fileId);
        share.setShareCode(shareCode);
        share.setPassword(password);
        share.setCreateTime(System.currentTimeMillis());
        share.setExpireTime(expireTime);
        share.setFolder(file.isDirectory());
        share.setDownloadCount(0);
        share.setAllowSearch(allowSearch); // 设置是否允许搜索
        
        // 保存到数据库
        int shareId = shareDAO.createShare(share);
        
        System.out.println("创建分享成功: shareId=" + shareId + ", shareCode=" + shareCode + ", fileId=" + fileId);
        
        // 构建响应数据（不要再包装success和data，ResponseUtil会自动包装）
        Map<String, Object> data = new HashMap<>();
        data.put("shareCode", shareCode);
        data.put("password", password);
        data.put("expireTime", expireTime);
        data.put("allowSearch", allowSearch); // 包含是否允许搜索的设置
        data.put("existing", false); // 标记这是新创建的分享
        
        ResponseUtil.sendSuccessResponse(exchange, data);
    }
}