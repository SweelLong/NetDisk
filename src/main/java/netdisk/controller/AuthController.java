package netdisk.controller;

import netdisk.dao.UserDAO;
import netdisk.model.User;
import netdisk.util.ConfigUtil;
import netdisk.util.ResponseUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

public class AuthController implements HttpHandler {
    private UserDAO userDAO = new UserDAO();
    public AuthController() throws IOException {
        ConfigUtil.loadConfig();
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();

        // Set CORS headers
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, userId");

        if (method.equals("OPTIONS")) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }

        try {
            if (method.equals("POST")) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8));
                StringBuilder requestBody = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    requestBody.append(line);
                }
                reader.close();

                String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
                String action = null;
                
                // 检查是否是JSON格式
                if (contentType != null && contentType.contains("application/json")) {
                    // 解析JSON
                    com.google.gson.Gson gson = new com.google.gson.Gson();
                    com.google.gson.JsonObject jsonObject = gson.fromJson(requestBody.toString(), com.google.gson.JsonObject.class);
                    
                    action = jsonObject.has("action") ? jsonObject.get("action").getAsString() : null;
                    
                    if (action == null) {
                        ResponseUtil.sendErrorResponse(exchange, 400, "缺少action参数");
                        return;
                    }
                    
                    if (action.equals("login")) {
                        handleLoginJson(exchange, jsonObject);
                    } else if (action.equals("register")) {
                        handleRegisterJson(exchange, jsonObject);
                    } else {
                        ResponseUtil.sendErrorResponse(exchange, 400, "无效的操作");
                    }
                } else {
                    // 表单格式
                    String[] params = requestBody.toString().split("&");
                    action = getParam(params, "action");
                    
                    if (action == null) {
                        ResponseUtil.sendErrorResponse(exchange, 400, "缺少action参数");
                        return;
                    }

                    if (action.equals("login")) {
                        handleLogin(exchange, params);
                    } else if (action.equals("register")) {
                        handleRegister(exchange, params);
                    } else {
                        ResponseUtil.sendErrorResponse(exchange, 400, "无效的操作");
                    }
                }
            } else if (method.equals("GET")) {
                String path = exchange.getRequestURI().getPath();
                if (path.equals("/api/auth/user-info")) {
                    handleGetUserInfo(exchange);
                } else {
                    ResponseUtil.sendErrorResponse(exchange, 404, "路径未找到");
                }
            } else {
                ResponseUtil.sendErrorResponse(exchange, 405, "方法不允许");
            }
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "服务器内部错误: " + e.getMessage());
        }
    }

    private void handleLogin(HttpExchange exchange, String[] params) throws IOException {
        String username = getParam(params, "username");
        String password = getParam(params, "password");

        if (username == null || password == null) {
            ResponseUtil.sendErrorResponse(exchange, 400, "用户名和密码是必填项");
            return;
        }

        try {
            User user = userDAO.getUserByUsername(username);
            if (user != null && user.getPassword().equals(password)) {
                // 计算用户的真实配额（组配额 + 已购买配额）
                netdisk.util.QuotaUtil.updateRealQuota(user);
                // Return user info without password
                user.setPassword(null);
                ResponseUtil.sendSuccessResponse(exchange, user);
            } else {
                ResponseUtil.sendErrorResponse(exchange, 401, "用户名或密码无效");
            }
        } catch (Exception e) {
            ResponseUtil.sendErrorResponse(exchange, 500, "登录失败");
        }
    }

    private void handleRegister(HttpExchange exchange, String[] params) throws IOException {
        String username = getParam(params, "username");
        String password = getParam(params, "password");
        String email = getParam(params, "email");

        if (username == null || password == null || email == null) {
            ResponseUtil.sendErrorResponse(exchange, 400, "所有字段都是必填项");
            return;
        }

        // Validate email format
        if (!Pattern.matches("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$", email)) {
            ResponseUtil.sendErrorResponse(exchange, 400, "邮箱格式无效");
            return;
        }

        try {
            // Check if username already exists
            if (userDAO.getUserByUsername(username) != null) {
                ResponseUtil.sendErrorResponse(exchange, 400, "用户名已存在");
                return;
            }

            // 获取默认用户角色
            int defaultGroupId = userDAO.getDefaultGroupId();
            netdisk.dao.GroupDAO groupDAO = new netdisk.dao.GroupDAO();
            netdisk.model.Group defaultGroup = groupDAO.getGroupById(defaultGroupId);
            
            // 从角色获取默认配额
            long defaultQuota = defaultGroup != null ? defaultGroup.getQuota() : 5L * 1024 * 1024 * 1024; // 默认5GB
            
            // Create new user
            User user = new User();
            user.setUsername(username);
            user.setPassword(password);
            user.setEmail(email);
            user.setRole("user");
            user.setQuota(defaultQuota); // 存储初始组配额
            user.setUsedSpace(0);
            user.setCreatedAt(System.currentTimeMillis());
            user.setGroupId(defaultGroupId);

            userDAO.addUser(user);
            
            // 计算用户的真实配额（组配额 + 已购买配额）
            netdisk.util.QuotaUtil.updateRealQuota(user);
            
            // Return user info without password
            user.setPassword(null);
            ResponseUtil.sendSuccessResponse(exchange, user);
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "注册失败");
        }
    }
    
    private void handleLoginJson(HttpExchange exchange, com.google.gson.JsonObject jsonObject) throws IOException {
        String username = jsonObject.has("username") ? jsonObject.get("username").getAsString() : null;
        String password = jsonObject.has("password") ? jsonObject.get("password").getAsString() : null;

        if (username == null || password == null) {
            ResponseUtil.sendErrorResponse(exchange, 400, "用户名和密码是必填项");
            return;
        }

        try {
            User user = userDAO.getUserByUsername(username);
            if (user != null && user.getPassword().equals(password)) {
                // 计算用户的真实配额（组配额 + 已购买配额）
                netdisk.util.QuotaUtil.updateRealQuota(user);
                // Return user info without password
                user.setPassword(null);
                ResponseUtil.sendSuccessResponse(exchange, user);
            } else {
                ResponseUtil.sendErrorResponse(exchange, 401, "用户名或密码无效");
            }
        } catch (Exception e) {
            ResponseUtil.sendErrorResponse(exchange, 500, "登录失败");
        }
    }
    
    private void handleRegisterJson(HttpExchange exchange, com.google.gson.JsonObject jsonObject) throws IOException {
        String username = jsonObject.has("username") ? jsonObject.get("username").getAsString() : null;
        String password = jsonObject.has("password") ? jsonObject.get("password").getAsString() : null;
        String email = jsonObject.has("email") ? jsonObject.get("email").getAsString() : null;

        if (username == null || password == null || email == null) {
            ResponseUtil.sendErrorResponse(exchange, 400, "所有字段都是必填项");
            return;
        }

        // Validate email format
        if (!Pattern.matches("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$", email)) {
            ResponseUtil.sendErrorResponse(exchange, 400, "邮箱格式无效");
            return;
        }

        try {
            // Check if username already exists
            if (userDAO.getUserByUsername(username) != null) {
                ResponseUtil.sendErrorResponse(exchange, 400, "用户名已存在");
                return;
            }

            // 获取默认用户角色
            int defaultGroupId = userDAO.getDefaultGroupId();
            netdisk.dao.GroupDAO groupDAO = new netdisk.dao.GroupDAO();
            netdisk.model.Group defaultGroup = groupDAO.getGroupById(defaultGroupId);
            
            // 从角色获取默认配额
            long defaultQuota = defaultGroup != null ? defaultGroup.getQuota() : 5L * 1024 * 1024 * 1024; // 默认5GB
            
            // Create new user
            User user = new User();
            user.setUsername(username);
            user.setPassword(password);
            user.setEmail(email);
            user.setRole("user");
            user.setQuota(defaultQuota); // 存储初始组配额
            user.setUsedSpace(0);
            user.setCreatedAt(System.currentTimeMillis());
            user.setGroupId(defaultGroupId);

            userDAO.addUser(user);
            
            // 计算用户的真实配额（组配额 + 已购买配额）
            netdisk.util.QuotaUtil.updateRealQuota(user);
            
            // Return user info without password
            user.setPassword(null);
            ResponseUtil.sendSuccessResponse(exchange, user);
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "注册失败: " + e.getMessage());
        }
    }
    
    private void handleGetUserInfo(HttpExchange exchange) throws IOException {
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
            
            // 根据ID获取用户信息
            User user = userDAO.getUserById(userId);
            if (user == null) {
                ResponseUtil.sendErrorResponse(exchange, 404, "用户不存在");
                return;
            }
            
            // 计算用户的真实配额（组配额 + 已购买配额）
            netdisk.util.QuotaUtil.updateRealQuota(user);
            
            // Return user info without password
            user.setPassword(null);
            ResponseUtil.sendSuccessResponse(exchange, user);
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "获取用户信息失败: " + e.getMessage());
        }
    }

    private String getParam(String[] params, String key) {
        for (String param : params) {
            String[] parts = param.split("=");
            if (parts.length == 2 && parts[0].equals(key)) {
                return URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
            }
        }
        return null;
    }
}

