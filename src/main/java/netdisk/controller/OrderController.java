package netdisk.controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import netdisk.dao.OrderDAO;
import netdisk.dao.UserDAO;
import netdisk.model.Order;
import netdisk.model.User;
import netdisk.util.ResponseUtil;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OrderController implements HttpHandler {
    private OrderDAO orderDAO = new OrderDAO();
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
            if (path.equals("/api/order/create") && method.equals("POST")) {
                handleCreateOrder(exchange);
            } else if (path.equals("/api/admin/orders") && method.equals("GET")) {
                handleGetAllOrders(exchange);
            } else {
                ResponseUtil.sendErrorResponse(exchange, 404, "路径未找到");
            }
        } catch (Exception e) {
            e.printStackTrace();
            ResponseUtil.sendErrorResponse(exchange, 500, "服务器内部错误: " + e.getMessage());
        }
    }

    private void handleCreateOrder(HttpExchange exchange) throws Exception {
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
        double quota = jsonObject.get("quota").getAsDouble(); // 前端发送的是"quota"，不是"quotaGB"
        double amount = jsonObject.get("amount").getAsDouble();
        double quotaGB = quota; // 将参数值赋给quotaGB变量

        // 创建订单
        Order order = new Order();
        order.setUserId(userId);
        order.setQuotaGB(quotaGB);
        order.setAmount(amount);
        order.setStatus("completed");
        order.setCreateTime(System.currentTimeMillis());

        int orderId = orderDAO.createOrder(order);

        if (orderId > 0) {
            // 更新用户配额
            User user = userDAO.getUserById(userId);
            if (user != null) {
                // 计算用户的真实配额（组配额 + 已购买配额），而不是简单累加
                netdisk.util.QuotaUtil.updateRealQuota(user);
                userDAO.updateUser(user);
            }

            Map<String, Object> result = new HashMap<>();
            result.put("orderId", orderId);
            ResponseUtil.sendSuccessResponse(exchange, result);
        } else {
            ResponseUtil.sendErrorResponse(exchange, 500, "创建订单失败");
        }
    }

    private void handleGetAllOrders(HttpExchange exchange) throws Exception {
        // 验证管理员权限
        String userIdStr = exchange.getRequestHeaders().getFirst("userId");
        if (userIdStr == null) {
            ResponseUtil.sendErrorResponse(exchange, 401, "未授权");
            return;
        }

        int userId = Integer.parseInt(userIdStr);
        User user = userDAO.getUserById(userId);
        if (user == null || !user.getRole().equals("admin")) {
            ResponseUtil.sendErrorResponse(exchange, 403, "权限不足");
            return;
        }

        // 获取所有订单
        List<Order> orders = orderDAO.getAllOrders();
        
        // 添加用户名信息
        List<Map<String, Object>> ordersWithUsername = new ArrayList<>();
        for (Order order : orders) {
            Map<String, Object> orderMap = new HashMap<>();
            orderMap.put("id", order.getId());
            orderMap.put("userId", order.getUserId());
            orderMap.put("quotaGB", order.getQuotaGB());
            orderMap.put("amount", order.getAmount());
            orderMap.put("status", order.getStatus());
            orderMap.put("createTime", order.getCreateTime());
            
            User orderUser = userDAO.getUserById(order.getUserId());
            if (orderUser != null) {
                orderMap.put("username", orderUser.getUsername());
            } else {
                orderMap.put("username", "未知用户");
            }
            
            ordersWithUsername.add(orderMap);
        }

        ResponseUtil.sendSuccessResponse(exchange, ordersWithUsername);
    }
}
