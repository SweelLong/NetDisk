package netdisk.controller;

import netdisk.dao.ShareDAO;
import netdisk.dao.UserDAO;
import netdisk.dao.GroupDAO;
import netdisk.dao.ProductDAO;
import netdisk.model.Group;
import netdisk.model.User;
import netdisk.model.Product;
import netdisk.util.ResponseUtil;
import netdisk.util.DBUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import java.io.File;
import java.io.FileWriter;
import java.io.FileReader;
import java.io.*;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AdminController implements HttpHandler {
    private UserDAO userDAO = new UserDAO();
    private ShareDAO shareDAO = new ShareDAO();
    private GroupDAO groupDAO = new GroupDAO();
    private ProductDAO productDAO = new ProductDAO();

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
            int userId = Integer.parseInt(exchange.getRequestHeaders().getFirst("userId"));
            User admin = userDAO.getUserById(userId);

            if (admin == null) {
                ResponseUtil.sendErrorResponse(exchange, 403, "权限拒绝");
                return;
            }
            // Check if user is in admin group
            Integer groupId = admin.getGroupId();
            if (groupId == null) {
                ResponseUtil.sendErrorResponse(exchange, 403, "Permission denied");
                return;
            }
            Group group = groupDAO.getGroupById(groupId);
            if (group == null || !group.isAdmin()) {
                ResponseUtil.sendErrorResponse(exchange, 403, "Permission denied");
                return;
            }

            // Handle different paths
            String path = exchange.getRequestURI().getPath();

            // Handle shares management
            if (path.equals("/api/admin/shares")) {
                if (method.equals("GET")) {
                    handleGetShares(exchange);
                } else if (method.equals("DELETE")) {
                    handleDeleteShare(exchange);
                } else {
                    ResponseUtil.sendErrorResponse(exchange, 405, "方法不允许");
                }
                return;
            }

            // Handle groups management
            if (path.equals("/api/admin/groups")) {
                if (method.equals("GET")) {
                    handleGetGroups(exchange);
                } else if (method.equals("POST")) {
                    handleGroupAction(exchange);
                } else {
                    ResponseUtil.sendErrorResponse(exchange, 405, "Method not allowed");
                }
                return;
            }

            // Handle users management
            if (path.equals("/api/admin/users")) {
                if (method.equals("GET")) {
                    handleGetUsers(exchange);
                } else if (method.equals("POST")) {
                    handleUserAction(exchange);
                } else {
                    ResponseUtil.sendErrorResponse(exchange, 405, "Method not allowed");
                }
                return;
            }

            // Handle config management
            if (path.equals("/api/admin/config")) {
                if (method.equals("GET")) {
                    handleGetConfig(exchange);
                } else if (method.equals("POST")) {
                    handleSaveConfig(exchange);
                } else {
                    ResponseUtil.sendErrorResponse(exchange, 405, "方法不允许");
                }
                return;
            }

            // Handle products management
            if (path.equals("/api/admin/products")) {
                if (method.equals("GET")) {
                    handleGetProducts(exchange);
                } else if (method.equals("POST")) {
                    handleProductAction(exchange);
                } else {
                    ResponseUtil.sendErrorResponse(exchange, 405, "方法不允许");
                }
                return;
            }

            // Handle orders management (redirect to OrderController)
            if (path.equals("/api/admin/orders")) {
                if (method.equals("GET")) {
                    // 转发到 OrderController
                    new netdisk.controller.OrderController().handle(exchange);
                } else {
                    ResponseUtil.sendErrorResponse(exchange, 405, "方法不允许");
                }
                return;
            }

            // Default response for unknown paths
            ResponseUtil.sendErrorResponse(exchange, 404, "路径未找到");
        } catch (NumberFormatException e) {
            ResponseUtil.sendErrorResponse(exchange, 400, "无效的用户ID");
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "服务器内部错误");
        }
    }

    private void handleGetUsers(HttpExchange exchange) throws IOException {
        try {
            List<User> users = userDAO.getAllUsers();
            // Remove passwords from user objects and update real quota
            for (User user : users) {
                user.setPassword(null);
                // 计算用户的真实配额（组配额 + 已购买配额）
                netdisk.util.QuotaUtil.updateRealQuota(user);
            }
            ResponseUtil.sendSuccessResponse(exchange, users);
        } catch (Exception e) {
            ResponseUtil.sendErrorResponse(exchange, 500, "获取用户失败");
        }
    }

    private void handleUserAction(HttpExchange exchange) throws IOException {
        try {
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8));
            StringBuilder requestBody = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                requestBody.append(line);
            }
            reader.close();

            // 检查Content-Type来决定解析方式
            String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
            Map<String, String> params;

            if (contentType != null && contentType.contains("application/json")) {
                // JSON格式
                Gson gson = new Gson();
                JsonObject jsonObject = gson.fromJson(requestBody.toString(), JsonObject.class);
                params = new HashMap<>();
                jsonObject.entrySet().forEach(entry -> {
                    if (entry.getValue().isJsonPrimitive()) {
                        params.put(entry.getKey(), entry.getValue().getAsString());
                    }
                });
            } else {
                // 表单格式
                params = parseFormData(requestBody.toString());
            }

            int userId = Integer.parseInt(params.get("userId"));
            String action = params.get("action");

            switch (action) {
                case "delete":
                    // Handle user deletion
                    userDAO.deleteUser(userId);
                    ResponseUtil.sendSuccessResponse(exchange, "用户删除成功");
                    break;
                case "getPassword":
                    // Handle password viewing
                    User user = userDAO.getUserById(userId);
                    if (user != null) {
                        Map<String, String> response = new HashMap<>();
                        response.put("password", user.getPassword());
                        ResponseUtil.sendSuccessResponse(exchange, response);
                    } else {
                        ResponseUtil.sendErrorResponse(exchange, 404, "用户未找到");
                    }
                    break;
                case "update":
                    // Handle user update
                    String newUsername = params.get("username");
                    String newEmail = params.get("email");
                    Integer newGroupId = params.get("groupId") != null && !params.get("groupId").isEmpty()
                            ? Integer.parseInt(params.get("groupId"))
                            : null;

                    // Get user by ID
                    user = userDAO.getUserById(userId);
                    if (user != null) {
                        // 保存旧的角色ID和配额
                        Integer oldGroupId = user.getGroupId();
                        // Update fields if provided
                        if (newUsername != null && !newUsername.isEmpty()) {
                            user.setUsername(newUsername);
                        }
                        if (newEmail != null && !newEmail.isEmpty()) {
                            user.setEmail(newEmail);
                        }

                        // 如果更换了角色，重新计算用户配额
                        if (params.containsKey("groupId") && newGroupId != null && !newGroupId.equals(oldGroupId)) {
                            // 获取新角色信息
                            netdisk.model.Group newGroup = groupDAO.getGroupById(newGroupId);
                            if (newGroup != null) {
                                // 获取旧角色信息
                                long oldRoleQuota = 0;
                                if (oldGroupId != null) {
                                    netdisk.model.Group oldGroup = groupDAO.getGroupById(oldGroupId);
                                    if (oldGroup != null) {
                                        oldRoleQuota = oldGroup.getQuota();
                                    }
                                }

                                // 设置新组ID，然后重新计算用户的真实配额（组配额 + 已购买配额）
                                user.setGroupId(newGroupId);

                                // 根据新角色的管理员权限更新用户角色
                                if (newGroup.isAdmin()) {
                                    user.setRole("admin");
                                } else {
                                    user.setRole("user");
                                }

                                // 重新计算用户的真实配额
                                netdisk.util.QuotaUtil.updateRealQuota(user);

                                System.out.println("用户 " + user.getUsername() + " 切换角色:");
                                System.out.println("  旧角色配额: " + formatSize(oldRoleQuota));
                                System.out.println("  新角色配额: " + formatSize(newGroup.getQuota()));
                                System.out.println("  更新后配额: " + formatSize(user.getQuota()));
                            }
                        }

                        // Update user
                        userDAO.updateUser(user);
                        ResponseUtil.sendSuccessResponse(exchange, "用户信息更新成功");
                    } else {
                        ResponseUtil.sendErrorResponse(exchange, 404, "用户未找到");
                    }
                    break;
                default:
                    ResponseUtil.sendErrorResponse(exchange, 400, "无效的操作");
            }
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "执行用户操作失败: " + e.getMessage());
        }
    }

    // Group management methods
    private void handleGetGroups(HttpExchange exchange) throws IOException {
        try {
            List<Group> groups = groupDAO.getAllGroups();
            ResponseUtil.sendSuccessResponse(exchange, groups);
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "获取分组失败");
        }
    }

    private void handleGroupAction(HttpExchange exchange) throws IOException {
        try {
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8));
            StringBuilder requestBody = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                requestBody.append(line);
            }
            reader.close();

            // 检查Content-Type来决定解析方式
            String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
            Map<String, String> params;

            if (contentType != null && contentType.contains("application/json")) {
                // JSON格式
                Gson gson = new Gson();
                JsonObject jsonObject = gson.fromJson(requestBody.toString(), JsonObject.class);
                params = new HashMap<>();
                jsonObject.entrySet().forEach(entry -> {
                    if (entry.getValue().isJsonPrimitive()) {
                        params.put(entry.getKey(), entry.getValue().getAsString());
                    }
                });
            } else {
                // 表单格式
                params = parseFormData(requestBody.toString());
            }

            String action = params.get("action");
            if (action == null) {
                ResponseUtil.sendErrorResponse(exchange, 400, "缺少action参数");
                return;
            }

            switch (action) {
                case "addGroup":
                    handleAddGroup(exchange, params);
                    break;
                case "updateGroup":
                    handleUpdateGroup(exchange, params);
                    break;
                case "deleteGroup":
                    handleDeleteGroup(exchange, params);
                    break;
                default:
                    ResponseUtil.sendErrorResponse(exchange, 400, "无效的操作: " + action);
            }
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "执行角色操作失败: " + e.getMessage());
        }
    }

    private void handleAddGroup(HttpExchange exchange, Map<String, String> params) throws IOException {
        try {
            Group group = new Group();
            group.setName(params.get("name"));
            group.setQuota(Long.parseLong(params.get("quota")));
            group.setCreatedAt(System.currentTimeMillis());
            group.setAdmin(params.get("isAdmin") != null && params.get("isAdmin").equals("true"));
            group.setUploadSpeedLimit(
                    params.get("uploadSpeedLimit") != null ? Integer.parseInt(params.get("uploadSpeedLimit")) : 0);
            group.setDownloadSpeedLimit(
                    params.get("downloadSpeedLimit") != null ? Integer.parseInt(params.get("downloadSpeedLimit")) : 0);
            groupDAO.addGroup(group);
            ResponseUtil.sendSuccessResponse(exchange, "角色添加成功");
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "添加角色失败: " + e.getMessage());
        }
    }

    private void handleUpdateGroup(HttpExchange exchange, Map<String, String> params) throws IOException {
        try {
            Group group = new Group();
            group.setId(Integer.parseInt(params.get("id")));
            group.setName(params.get("name"));
            group.setQuota(Long.parseLong(params.get("quota")));
            group.setAdmin(params.get("isAdmin") != null && params.get("isAdmin").equals("true"));
            group.setUploadSpeedLimit(
                    params.get("uploadSpeedLimit") != null ? Integer.parseInt(params.get("uploadSpeedLimit")) : 0);
            group.setDownloadSpeedLimit(
                    params.get("downloadSpeedLimit") != null ? Integer.parseInt(params.get("downloadSpeedLimit")) : 0);
            groupDAO.updateGroup(group);
            ResponseUtil.sendSuccessResponse(exchange, "角色更新成功");
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "更新角色失败: " + e.getMessage());
        }
    }

    private void handleDeleteGroup(HttpExchange exchange, Map<String, String> params) throws IOException {
        try {
            int groupId = Integer.parseInt(params.get("id"));
            groupDAO.deleteGroup(groupId);
            ResponseUtil.sendSuccessResponse(exchange, "Group deleted successfully");
        } catch (Exception e) {
            ResponseUtil.sendErrorResponse(exchange, 500, "删除分组失败");
        }
    }

    private Map<String, String> parseFormData(String formData) {
        Map<String, String> params = new HashMap<>();
        if (formData != null) {
            String[] pairs = formData.split("&");
            for (String pair : pairs) {
                String[] keyValue = pair.split("=");
                if (keyValue.length == 2) {
                    params.put(keyValue[0], URLDecoder.decode(keyValue[1], StandardCharsets.UTF_8));
                }
            }
        }
        return params;
    }

    // 格式化文件大小
    private String formatSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        } else if (bytes < 1024 * 1024) {
            return String.format("%.2f KB", bytes / 1024.0);
        } else if (bytes < 1024 * 1024 * 1024) {
            return String.format("%.2f MB", bytes / (1024.0 * 1024));
        } else {
            return String.format("%.2f GB", bytes / (1024.0 * 1024 * 1024));
        }
    }

    // Get all shares
    private void handleGetShares(HttpExchange exchange) throws IOException {
        try {
            // 获取所有分享记录
            List<Map<String, Object>> allShares = new ArrayList<>();

            // 连接数据库直接查询，因为需要关联文件和用户表
            String sql = "SELECT s.id, s.share_code, s.password, s.create_time, s.expire_time, s.download_count, f.file_name as file_name, u.username "
                    +
                    "FROM shares s " +
                    "JOIN files f ON s.file_id = f.id " +
                    "JOIN users u ON f.user_id = u.id " +
                    "ORDER BY s.create_time DESC";

            try (java.sql.Connection conn = DBUtil.getConnection();
                    java.sql.PreparedStatement pstmt = conn.prepareStatement(sql);
                    java.sql.ResultSet rs = pstmt.executeQuery()) {

                while (rs.next()) {
                    Map<String, Object> share = new HashMap<>();
                    share.put("id", rs.getInt("id"));
                    share.put("shareCode", rs.getString("share_code"));
                    share.put("password", rs.getString("password"));
                    share.put("fileName", rs.getString("file_name"));
                    share.put("username", rs.getString("username"));
                    share.put("createTime", rs.getLong("create_time"));
                    // 注意：expire_time可能为null，需要处理
                    Object expireTimeObj = rs.getObject("expire_time");
                    if (expireTimeObj != null) {
                        share.put("expireTime", expireTimeObj);
                    }
                    share.put("downloadCount", rs.getInt("download_count"));
                    allShares.add(share);
                }
            }

            ResponseUtil.sendSuccessResponse(exchange, allShares);
        } catch (SQLException e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "获取分享失败");
        }
    }

    // Delete share
    // Get system configuration
    private void handleGetConfig(HttpExchange exchange) throws IOException {
        try {
            // Check if config.json exists
            File configJson = new File("config.json");

            if (!configJson.exists()) {
                ResponseUtil.sendErrorResponse(exchange, 500, "配置文件不存在");
                return;
            }

            // Read the configuration file
            JsonParser parser = new JsonParser();
            JsonObject config;
            try (FileReader reader = new FileReader("config.json")) {
                config = parser.parse(reader).getAsJsonObject();
            }

            ResponseUtil.sendSuccessResponse(exchange, config);
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "读取配置失败");
        }
    }

    // Save system configuration
    private void handleSaveConfig(HttpExchange exchange) throws IOException {
        String requestBody = null;
        try {
            // Read request body
            requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            System.out.println("Received config request body: " + requestBody);

            // Use GsonBuilder with lenient parsing to handle more JSON formats
            Gson gson = new GsonBuilder().setLenient().create();
            JsonObject config = gson.fromJson(requestBody, JsonObject.class);

            // Write to admin.json with pretty printing
            try (FileWriter writer = new FileWriter("config.json")) {
                Gson prettyGson = new GsonBuilder().setPrettyPrinting().create();
                prettyGson.toJson(config, writer);
            }

            ResponseUtil.sendSuccessResponse(exchange, "配置保存成功");
        } catch (JsonSyntaxException e) {
            System.err.println("JSON解析错误: " + e.getMessage());
            if (requestBody != null) {
                System.err.println("请求体内容: " + requestBody);
            }
            ResponseUtil.sendErrorResponse(exchange, 400, "JSON格式错误: " + e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "保存配置失败: " + e.getMessage());
        }
    }

    private void handleDeleteShare(HttpExchange exchange) throws IOException {
        try {
            // 读取请求体
            InputStream is = exchange.getRequestBody();
            String requestBody = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            is.close();

            System.out.println("删除分享请求体: " + requestBody);

            // 尝试解析JSON格式
            int shareId = -1;
            try {
                // 首先尝试JSON格式
                JsonParser parser = new JsonParser();
                JsonObject jsonObject = parser.parse(requestBody).getAsJsonObject();
                shareId = jsonObject.get("shareId").getAsInt();
            } catch (Exception e) {
                // 如果JSON解析失败，尝试表单格式
                Map<String, String> params = parseFormData(requestBody);
                String shareIdStr = params.get("shareId");
                if (shareIdStr != null && !shareIdStr.isEmpty()) {
                    shareId = Integer.parseInt(shareIdStr);
                }
            }

            if (shareId == -1) {
                ResponseUtil.sendErrorResponse(exchange, 400, "无效的分享ID");
                return;
            }

            // 删除分享记录
            shareDAO.deleteShare(shareId);

            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("message", "分享删除成功");
            ResponseUtil.sendSuccessResponse(exchange, result);
        } catch (SQLException e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "删除分享失败: " + e.getMessage());
        } catch (NumberFormatException e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 400, "无效的分享ID格式");
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "删除分享失败: " + e.getMessage());
        }
    }

    // Handle product management
    private void handleGetProducts(HttpExchange exchange) throws IOException {
        try {
            String query = exchange.getRequestURI().getQuery();
            Map<String, String> params = parseQuery(query);

            List<Product> products;
            if (params.containsKey("productId")) {
                // 获取单个商品
                int productId = Integer.parseInt(params.get("productId"));
                Product product = productDAO.getProductById(productId);
                if (product != null) {
                    List<Product> singleProduct = new ArrayList<>();
                    singleProduct.add(product);
                    ResponseUtil.sendSuccessResponse(exchange, singleProduct);
                } else {
                    ResponseUtil.sendErrorResponse(exchange, 404, "商品未找到");
                }
            } else {
                // 获取所有商品
                products = productDAO.getAllProducts();
                ResponseUtil.sendSuccessResponse(exchange, products);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "获取商品失败");
        } catch (NumberFormatException e) {
            ResponseUtil.sendErrorResponse(exchange, 400, "无效的商品ID");
        }
    }

    private void handleProductAction(HttpExchange exchange) throws IOException {
        try {
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8));
            StringBuilder requestBody = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                requestBody.append(line);
            }
            reader.close();

            // 检查Content-Type来决定解析方式
            String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
            Map<String, String> params;

            if (contentType != null && contentType.contains("application/json")) {
                // JSON格式
                Gson gson = new Gson();
                JsonObject jsonObject = gson.fromJson(requestBody.toString(), JsonObject.class);
                params = new HashMap<>();
                jsonObject.entrySet().forEach(entry -> {
                    if (entry.getValue().isJsonPrimitive()) {
                        params.put(entry.getKey(), entry.getValue().getAsString());
                    }
                });
            } else {
                // 表单格式
                params = parseFormData(requestBody.toString());
            }

            String action = params.get("action");
            if (action == null) {
                ResponseUtil.sendErrorResponse(exchange, 400, "缺少action参数");
                return;
            }

            switch (action) {
                case "addProduct":
                    handleAddProduct(exchange, params);
                    break;
                case "updateProduct":
                    handleUpdateProduct(exchange, params);
                    break;
                case "enableProduct":
                    handleEnableProduct(exchange, params);
                    break;
                case "disableProduct":
                    handleDisableProduct(exchange, params);
                    break;
                default:
                    ResponseUtil.sendErrorResponse(exchange, 400, "无效的操作: " + action);
            }
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "执行商品操作失败: " + e.getMessage());
        }
    }

    private void handleAddProduct(HttpExchange exchange, Map<String, String> params) throws IOException {
        try {
            Product product = new Product();
            product.setName(params.get("name"));
            product.setQuotaGB(Double.parseDouble(params.get("quotaGB")));
            product.setPrice(Double.parseDouble(params.get("price")));
            product.setDescription(params.get("description"));
            product.setActive(params.get("isActive") != null && params.get("isActive").equals("true"));
            product.setCreateTime(System.currentTimeMillis());

            int productId = productDAO.addProduct(product);
            if (productId > 0) {
                ResponseUtil.sendSuccessResponse(exchange, "商品添加成功");
            } else {
                ResponseUtil.sendErrorResponse(exchange, 500, "商品添加失败");
            }
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "添加商品失败: " + e.getMessage());
        }
    }

    private void handleUpdateProduct(HttpExchange exchange, Map<String, String> params) throws IOException {
        try {
            Product product = new Product();
            product.setId(Integer.parseInt(params.get("productId")));
            product.setName(params.get("name"));
            product.setQuotaGB(Double.parseDouble(params.get("quotaGB")));
            product.setPrice(Double.parseDouble(params.get("price")));
            product.setDescription(params.get("description"));
            product.setActive(params.get("isActive") != null && params.get("isActive").equals("true"));

            boolean success = productDAO.updateProduct(product);
            if (success) {
                ResponseUtil.sendSuccessResponse(exchange, "商品更新成功");
            } else {
                ResponseUtil.sendErrorResponse(exchange, 500, "商品更新失败");
            }
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "更新商品失败: " + e.getMessage());
        }
    }

    private void handleEnableProduct(HttpExchange exchange, Map<String, String> params) throws IOException {
        try {
            int productId = Integer.parseInt(params.get("productId"));
            boolean success = productDAO.enableProduct(productId);
            if (success) {
                ResponseUtil.sendSuccessResponse(exchange, "商品启用成功");
            } else {
                ResponseUtil.sendErrorResponse(exchange, 500, "商品启用失败");
            }
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "启用商品失败: " + e.getMessage());
        }
    }

    private void handleDisableProduct(HttpExchange exchange, Map<String, String> params) throws IOException {
        try {
            int productId = Integer.parseInt(params.get("productId"));
            boolean success = productDAO.disableProduct(productId);
            if (success) {
                ResponseUtil.sendSuccessResponse(exchange, "商品禁用成功");
            } else {
                ResponseUtil.sendErrorResponse(exchange, 500, "商品禁用失败");
            }
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "禁用商品失败: " + e.getMessage());
        }
    }

    // 解析查询字符串
    private Map<String, String> parseQuery(String query) {
        Map<String, String> params = new HashMap<>();
        if (query != null) {
            String[] pairs = query.split("&");
            for (String pair : pairs) {
                String[] keyValue = pair.split("=");
                if (keyValue.length == 2) {
                    try {
                        params.put(
                                URLDecoder.decode(keyValue[0], StandardCharsets.UTF_8),
                                URLDecoder.decode(keyValue[1], StandardCharsets.UTF_8));
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            }
        }
        return params;
    }
}
