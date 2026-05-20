package netdisk.controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import netdisk.dao.FileDAO;
import netdisk.dao.UserDAO;
import netdisk.model.File;
import netdisk.model.User;
import netdisk.util.ResponseUtil;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

public class SyncTransferController implements HttpHandler {
    private FileDAO fileDAO = new FileDAO();
    private UserDAO userDAO = new UserDAO();
    
    // 存储临时传输信息
    private static final Map<String, SyncTransferInfo> pendingTransfers = new HashMap<>();
    
    // 同步传输信息类
    static class SyncTransferInfo {
        private String senderId;
        private String receiverId;
        private String fileName;
        private String filePath;
        private long fileSize;
        private String transferCode;
        private long createTime;
        
        public SyncTransferInfo(String senderId, String fileName, String filePath, long fileSize, String transferCode) {
            this.senderId = senderId;
            this.fileName = fileName;
            this.filePath = filePath;
            this.fileSize = fileSize;
            this.transferCode = transferCode;
            this.createTime = System.currentTimeMillis();
        }
        
        // Getters
        public String getSenderId() { return senderId; }
        public String getReceiverId() { return receiverId; }
        public String getFileName() { return fileName; }
        public String getFilePath() { return filePath; }
        public long getFileSize() { return fileSize; }
        public String getTransferCode() { return transferCode; }
        public long getCreateTime() { return createTime; }
        
        // Setters
        public void setReceiverId(String receiverId) { this.receiverId = receiverId; }
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        
        if (path.startsWith("/api/sync-transfer/")) {
            String[] pathParts = path.split("/");
            if (pathParts.length < 4) {
                ResponseUtil.sendErrorResponse(exchange, 400, "无效的路径");
                return;
            }
            
            String action = pathParts[3];
            
            try {
                switch (action) {
                    case "initiate":
                        handleInitiateTransfer(exchange);
                        break;
                    case "receive":
                        handleReceiveTransfer(exchange);
                        break;
                    case "confirm":
                        handleConfirmTransfer(exchange);
                        break;
                    case "status":
                        handleTransferStatus(exchange);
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
    
    // 发起同步传输
    private void handleInitiateTransfer(HttpExchange exchange) throws IOException, SQLException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            ResponseUtil.sendErrorResponse(exchange, 405, "方法不允许，只支持POST请求");
            return;
        }
        
        Map<String, String> params = parsePostRequestBody(exchange);
        String userId = params.get("userId");
        String fileIdStr = params.get("fileId");
        
        if (userId == null || userId.isEmpty() || fileIdStr == null || fileIdStr.isEmpty()) {
            ResponseUtil.sendErrorResponse(exchange, 400, "用户ID和文件ID不能为空");
            return;
        }
        
        try {
            int fileId = Integer.parseInt(fileIdStr);
            
            // 获取文件信息
            File file = fileDAO.getFileById(fileId);
            if (file == null) {
                ResponseUtil.sendErrorResponse(exchange, 404, "文件不存在");
                return;
            }
            
            // 检查用户权限
            if (file.getUserId() != Integer.parseInt(userId)) {
                ResponseUtil.sendErrorResponse(exchange, 403, "无权访问该文件");
                return;
            }
            
            // 生成传输码
            String transferCode = generateTransferCode();
            
            // 创建临时传输记录
            SyncTransferInfo transferInfo = new SyncTransferInfo(userId, file.getFileName(), 
                file.getFilePath(), file.getFileSize(), transferCode);
            
            // 存储到内存中
            pendingTransfers.put(transferCode, transferInfo);
            
            // 返回传输码
            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("transferCode", transferCode);
            result.put("fileName", file.getFileName());
            result.put("fileSize", file.getFileSize());
            
            ResponseUtil.sendSuccessResponse(exchange, result);
        } catch (NumberFormatException e) {
            ResponseUtil.sendErrorResponse(exchange, 400, "无效的用户ID或文件ID");
        }
    }
    
    // 接收同步传输
    private void handleReceiveTransfer(HttpExchange exchange) throws IOException, SQLException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            ResponseUtil.sendErrorResponse(exchange, 405, "方法不允许，只支持POST请求");
            return;
        }
        
        Map<String, String> params = parsePostRequestBody(exchange);
        String transferCode = params.get("transferCode");
        String receiverId = params.get("userId");
        
        if (transferCode == null || transferCode.isEmpty() || receiverId == null || receiverId.isEmpty()) {
            ResponseUtil.sendErrorResponse(exchange, 400, "传输码和接收者ID不能为空");
            return;
        }
        
        // 查找传输信息
        SyncTransferInfo transferInfo = pendingTransfers.get(transferCode);
        if (transferInfo == null) {
            ResponseUtil.sendErrorResponse(exchange, 404, "传输码不存在或已过期");
            return;
        }
        
        // 检查是否已超过有效期（30分钟）
        if (System.currentTimeMillis() - transferInfo.getCreateTime() > 30 * 60 * 1000) {
            pendingTransfers.remove(transferCode);
            ResponseUtil.sendErrorResponse(exchange, 404, "传输码已过期");
            return;
        }
        
        // 检查发送者和接收者是否是同一个人
        if (transferInfo.getSenderId().equals(receiverId)) {
            ResponseUtil.sendErrorResponse(exchange, 400, "不能传输给自己");
            return;
        }
        
        // 更新接收者ID
        transferInfo.setReceiverId(receiverId);
        
        // 检查接收者是否已满空间
        int receiverUserId = Integer.parseInt(receiverId);
        User receiverUser = userDAO.getUserById(receiverUserId);
        if (receiverUser == null) {
            ResponseUtil.sendErrorResponse(exchange, 404, "接收者用户不存在");
            return;
        }
        
        // 计算接收者当前已用空间
        java.util.List<netdisk.model.File> receiverFiles = fileDAO.getFilesByUserId(receiverUserId);
        long usedSpace = 0;
        for (netdisk.model.File f : receiverFiles) {
            usedSpace += f.getFileSize();
        }
        
        // 检查空间是否足够
        long realQuota = netdisk.util.QuotaUtil.calculateRealQuota(receiverUser);
        if (usedSpace + transferInfo.getFileSize() > realQuota) {
            ResponseUtil.sendErrorResponse(exchange, 400, "接收者空间不足");
            return;
        }
        
        // 准备文件传输 - 创建新文件记录
        String senderPath = "uploads/" + transferInfo.getSenderId() + "/" + transferInfo.getFilePath();
        String receiverPath = "uploads/" + receiverId + "/" + transferInfo.getFileName();
        
        // 确保目标目录存在
        Path receiverDirPath = Paths.get(receiverPath).getParent();
        Files.createDirectories(receiverDirPath);
        
        // 复制文件
        Path sourcePath = Paths.get(senderPath);
        Path targetPath = Paths.get(receiverPath);
        Files.copy(sourcePath, targetPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        
        // 创建新文件记录
        File newFile = new File();
        newFile.setUserId(Integer.parseInt(receiverId));
        newFile.setFileName(transferInfo.getFileName());
        newFile.setFilePath(transferInfo.getFileName()); // 使用文件名作为路径
        newFile.setFileType(getFileType(transferInfo.getFileName()));
        newFile.setFileSize(transferInfo.getFileSize());
        newFile.setUploadTime(System.currentTimeMillis());
        newFile.setDirectory(false);
        newFile.setParentPath("/"); // 默认保存在根目录
        
        fileDAO.addFile(newFile);
        
        // 从待传输列表中移除
        pendingTransfers.remove(transferCode);
        
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "文件传输成功");
        result.put("fileId", newFile.getId());
        
        ResponseUtil.sendSuccessResponse(exchange, result);
    }
    
    // 确认传输状态
    private void handleConfirmTransfer(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            ResponseUtil.sendErrorResponse(exchange, 405, "方法不允许，只支持GET请求");
            return;
        }
        
        Map<String, String> params = parseQueryParameters(exchange);
        String transferCode = params.get("transferCode");
        
        if (transferCode == null || transferCode.isEmpty()) {
            ResponseUtil.sendErrorResponse(exchange, 400, "传输码不能为空");
            return;
        }
        
        SyncTransferInfo transferInfo = pendingTransfers.get(transferCode);
        if (transferInfo == null) {
            ResponseUtil.sendErrorResponse(exchange, 404, "传输码不存在或已过期");
            return;
        }
        
        // 检查是否已超过有效期（30分钟）
        if (System.currentTimeMillis() - transferInfo.getCreateTime() > 30 * 60 * 1000) {
            pendingTransfers.remove(transferCode);
            ResponseUtil.sendErrorResponse(exchange, 404, "传输码已过期");
            return;
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("transferCode", transferInfo.getTransferCode());
        result.put("fileName", transferInfo.getFileName());
        result.put("fileSize", transferInfo.getFileSize());
        result.put("senderId", transferInfo.getSenderId());
        result.put("receiverId", transferInfo.getReceiverId());
        result.put("status", transferInfo.getReceiverId() != null ? "completed" : "pending");
        
        ResponseUtil.sendSuccessResponse(exchange, result);
    }
    
    // 检查传输状态
    private void handleTransferStatus(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            ResponseUtil.sendErrorResponse(exchange, 405, "方法不允许，只支持GET请求");
            return;
        }
        
        Map<String, String> params = parseQueryParameters(exchange);
        String transferCode = params.get("transferCode");
        
        if (transferCode == null || transferCode.isEmpty()) {
            ResponseUtil.sendErrorResponse(exchange, 400, "传输码不能为空");
            return;
        }
        
        SyncTransferInfo transferInfo = pendingTransfers.get(transferCode);
        if (transferInfo == null) {
            ResponseUtil.sendErrorResponse(exchange, 404, "传输码不存在或已过期");
            return;
        }
        
        // 检查是否已超过有效期（30分钟）
        if (System.currentTimeMillis() - transferInfo.getCreateTime() > 30 * 60 * 1000) {
            pendingTransfers.remove(transferCode);
            ResponseUtil.sendErrorResponse(exchange, 404, "传输码已过期");
            return;
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("transferCode", transferInfo.getTransferCode());
        result.put("fileName", transferInfo.getFileName());
        result.put("fileSize", transferInfo.getFileSize());
        result.put("senderId", transferInfo.getSenderId());
        result.put("receiverId", transferInfo.getReceiverId());
        result.put("status", transferInfo.getReceiverId() != null ? "completed" : "waiting");
        
        ResponseUtil.sendSuccessResponse(exchange, result);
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
                            String key = java.net.URLDecoder.decode(pair.substring(0, idx), "UTF-8");
                            String value = java.net.URLDecoder.decode(pair.substring(idx + 1), "UTF-8");
                            params.put(key, value);
                        }
                    }
                }
            }
        }
        
        return params;
    }
    
    // 解析查询参数
    private Map<String, String> parseQueryParameters(HttpExchange exchange) throws java.io.UnsupportedEncodingException {
        Map<String, String> params = new HashMap<>();
        String query = exchange.getRequestURI().getQuery();
        if (query != null) {
            String[] pairs = query.split("&");
            for (String pair : pairs) {
                int idx = pair.indexOf("=");
                if (idx > 0) {
                    String key = java.net.URLDecoder.decode(pair.substring(0, idx), "UTF-8");
                    String value = java.net.URLDecoder.decode(pair.substring(idx + 1), "UTF-8");
                    params.put(key, value);
                }
            }
        }
        return params;
    }
    
    // 生成传输码
    private String generateTransferCode() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        StringBuilder code = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            int index = (int) (Math.random() * chars.length());
            code.append(chars.charAt(index));
        }
        return code.toString();
    }
    
    // 获取文件类型
    private String getFileType(String fileName) {
        int lastDotIndex = fileName.lastIndexOf('.');
        if (lastDotIndex > 0) {
            return fileName.substring(lastDotIndex + 1).toLowerCase();
        }
        return "unknown";
    }
}