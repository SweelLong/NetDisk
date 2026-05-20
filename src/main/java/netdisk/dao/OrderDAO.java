package netdisk.dao;

import netdisk.model.Order;
import netdisk.util.DBUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class OrderDAO {
    
    public void createOrderTable() throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS orders (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "user_id INTEGER NOT NULL," +
                    "quota_gb REAL NOT NULL," +
                    "amount REAL NOT NULL," +
                    "status TEXT NOT NULL," +
                    "create_time INTEGER NOT NULL," +
                    "FOREIGN KEY (user_id) REFERENCES users(id))";
        
        try (Connection conn = DBUtil.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
        }
    }
    
    public int createOrder(Order order) throws SQLException {
        String sql = "INSERT INTO orders (user_id, quota_gb, amount, status, create_time) VALUES (?, ?, ?, ?, ?)";
        
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            
            pstmt.setInt(1, order.getUserId());
            pstmt.setDouble(2, order.getQuotaGB());
            pstmt.setDouble(3, order.getAmount());
            pstmt.setString(4, order.getStatus());
            pstmt.setLong(5, order.getCreateTime());
            
            pstmt.executeUpdate();
            
            ResultSet rs = pstmt.getGeneratedKeys();
            if (rs.next()) {
                return rs.getInt(1);
            }
        }
        return -1;
    }
    
    public List<Order> getAllOrders() throws SQLException {
        List<Order> orders = new ArrayList<>();
        String sql = "SELECT * FROM orders ORDER BY create_time DESC";
        
        try (Connection conn = DBUtil.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            
            while (rs.next()) {
                Order order = new Order();
                order.setId(rs.getInt("id"));
                order.setUserId(rs.getInt("user_id"));
                order.setQuotaGB(rs.getDouble("quota_gb"));
                order.setAmount(rs.getDouble("amount"));
                order.setStatus(rs.getString("status"));
                order.setCreateTime(rs.getLong("create_time"));
                orders.add(order);
            }
        }
        return orders;
    }
    
    public List<Order> getOrdersByUserId(int userId) throws SQLException {
        List<Order> orders = new ArrayList<>();
        String sql = "SELECT * FROM orders WHERE user_id = ? ORDER BY create_time DESC";
        
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setInt(1, userId);
            ResultSet rs = pstmt.executeQuery();
            
            while (rs.next()) {
                Order order = new Order();
                order.setId(rs.getInt("id"));
                order.setUserId(rs.getInt("user_id"));
                order.setQuotaGB(rs.getDouble("quota_gb"));
                order.setAmount(rs.getDouble("amount"));
                order.setStatus(rs.getString("status"));
                order.setCreateTime(rs.getLong("create_time"));
                orders.add(order);
            }
        }
        return orders;
    }
}
