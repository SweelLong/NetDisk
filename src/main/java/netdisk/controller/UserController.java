package netdisk.controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import netdisk.dao.UserDAO;
import netdisk.model.User;
import netdisk.util.QuotaUtil;
import netdisk.util.ResponseUtil;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class UserController implements HttpHandler {
    private UserDAO userDAO = new UserDAO();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        // Set CORS headers
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, userId");

        if (method.equals("OPTIONS")) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }

        try {
            if (path.equals("/api/user/change-password") && method.equals("POST")) {
                handleChangePassword(exchange);
            } else if (path.equals("/api/user/storage-info") && method.equals("GET")) {
                handleGetStorageInfo(exchange);
            } else if (path.equals("/api/user/profile") && method.equals("GET")) {
                handleGetUserProfile(exchange);
            } else {
                ResponseUtil.sendErrorResponse(exchange, 404, "路径未找到");
            }
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "服务器内部错误: " + e.getMessage());
        }
    }

    private void handleGetStorageInfo(HttpExchange exchange) throws IOException {
        try {
            // 从请求头获取userId
            String userIdHeader = exchange.getRequestHeaders().getFirst("userId");
            if (userIdHeader == null) {
                ResponseUtil.sendErrorResponse(exchange, 401, "未提供用户ID");
                return;
            }
            
            int userId;
            try {
                userId = Integer.parseInt(userIdHeader);
            } catch (NumberFormatException e) {
                ResponseUtil.sendErrorResponse(exchange, 400, "无效的用户ID");
                return;
            }
            
            // 获取用户信息
            User user = userDAO.getUserById(userId);
            if (user == null) {
                ResponseUtil.sendErrorResponse(exchange, 404, "用户不存在");
                return;
            }
            
            // 获取用户的真实配额
            long realQuota = QuotaUtil.calculateRealQuota(user);
            
            // 构建响应数据
            Map<String, Object> storageInfo = new HashMap<>();
            storageInfo.put("usedSpace", user.getUsedSpace());
            storageInfo.put("totalQuota", realQuota);
            storageInfo.put("availableSpace", Math.max(0, realQuota - user.getUsedSpace()));
            
            ResponseUtil.sendSuccessResponse(exchange, storageInfo);
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "获取存储信息失败: " + e.getMessage());
        }
    }

    private void handleGetUserProfile(HttpExchange exchange) throws IOException {
        try {
            // 从请求头获取userId
            String userIdHeader = exchange.getRequestHeaders().getFirst("userId");
            if (userIdHeader == null) {
                ResponseUtil.sendErrorResponse(exchange, 401, "未提供用户ID");
                return;
            }
            
            int userId;
            try {
                userId = Integer.parseInt(userIdHeader);
            } catch (NumberFormatException e) {
                ResponseUtil.sendErrorResponse(exchange, 400, "无效的用户ID");
                return;
            }
            
            // 获取用户信息
            User user = userDAO.getUserById(userId);
            if (user == null) {
                ResponseUtil.sendErrorResponse(exchange, 404, "用户不存在");
                return;
            }
            
            // 构建响应数据，排除敏感信息如密码
            Map<String, Object> userInfo = new HashMap<>();
            userInfo.put("id", user.getId());
            userInfo.put("username", user.getUsername());
            userInfo.put("email", user.getEmail());
            userInfo.put("role", user.getRole());
            userInfo.put("createdAt", user.getCreatedAt());
            userInfo.put("usedSpace", user.getUsedSpace());
            userInfo.put("quota", user.getQuota());
            
            ResponseUtil.sendSuccessResponse(exchange, userInfo);
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "获取用户信息失败: " + e.getMessage());
        }
    }

    private void handleChangePassword(HttpExchange exchange) throws IOException {
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8));
            StringBuilder requestBody = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                requestBody.append(line);
            }
            reader.close();

            Gson gson = new Gson();
            JsonObject jsonObject = gson.fromJson(requestBody.toString(), JsonObject.class);

            int userId = jsonObject.get("userId").getAsInt();
            String currentPassword = jsonObject.get("currentPassword").getAsString();
            String newPassword = jsonObject.get("newPassword").getAsString();

            // 验证当前密码
            User user = userDAO.getUserById(userId);
            if (user == null) {
                ResponseUtil.sendErrorResponse(exchange, 404, "用户不存在");
                return;
            }

            if (!user.getPassword().equals(currentPassword)) {
                ResponseUtil.sendErrorResponse(exchange, 401, "当前密码错误");
                return;
            }

            // 更新密码
            user.setPassword(newPassword);
            userDAO.updateUser(user);

            ResponseUtil.sendSuccessResponse(exchange, "密码修改成功");
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "密码修改失败: " + e.getMessage());
        }
    }
}
