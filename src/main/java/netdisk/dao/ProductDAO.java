package netdisk.dao;

import netdisk.model.Product;
import netdisk.util.DBUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ProductDAO {
    
    public ProductDAO() {
        // 确保表存在
        createTableIfNotExists();
    }
    
    private void createTableIfNotExists() {
        String sql = "CREATE TABLE IF NOT EXISTS products (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL, " +
                "quota_gb REAL NOT NULL, " +
                "price REAL NOT NULL, " +
                "description TEXT, " +
                "is_active INTEGER DEFAULT 1, " +  // 1表示启用，0表示禁用
                "create_time INTEGER NOT NULL" +
                ")";
        
        try (Connection conn = DBUtil.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
            
            // 检查是否有is_active列，如果没有则添加
            if (!hasColumn("products", "is_active")) {
                String alterSql = "ALTER TABLE products ADD COLUMN is_active INTEGER DEFAULT 1";
                stmt.execute(alterSql);
            }
            
            // 检查是否有description列，如果没有则添加
            if (!hasColumn("products", "description")) {
                String alterSql = "ALTER TABLE products ADD COLUMN description TEXT";
                stmt.execute(alterSql);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    // 检查表中是否存在指定列
    private boolean hasColumn(String tableName, String columnName) {
        try (Connection conn = DBUtil.getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            ResultSet rs = meta.getColumns(null, null, tableName, columnName);
            return rs.next();
        } catch (SQLException e) {
            return false;
        }
    }
    
    // 添加商品
    public int addProduct(Product product) throws SQLException {
        String sql = "INSERT INTO products (name, quota_gb, price, description, is_active, create_time) VALUES (?, ?, ?, ?, ?, ?)";
        
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            
            pstmt.setString(1, product.getName());
            pstmt.setDouble(2, product.getQuotaGB());
            pstmt.setDouble(3, product.getPrice());
            pstmt.setString(4, product.getDescription());
            pstmt.setInt(5, product.isActive() ? 1 : 0);
            pstmt.setLong(6, product.getCreateTime());
            
            int affectedRows = pstmt.executeUpdate();
            
            if (affectedRows > 0) {
                try (ResultSet generatedKeys = pstmt.getGeneratedKeys()) {
                    if (generatedKeys.next()) {
                        return generatedKeys.getInt(1);
                    }
                }
            }
        }
        return -1;
    }
    
    // 更新商品
    public boolean updateProduct(Product product) throws SQLException {
        String sql = "UPDATE products SET name = ?, quota_gb = ?, price = ?, description = ?, is_active = ? WHERE id = ?";
        
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, product.getName());
            pstmt.setDouble(2, product.getQuotaGB());
            pstmt.setDouble(3, product.getPrice());
            pstmt.setString(4, product.getDescription());
            pstmt.setInt(5, product.isActive() ? 1 : 0);
            pstmt.setInt(6, product.getId());
            
            return pstmt.executeUpdate() > 0;
        }
    }
    
    // 删除商品（逻辑删除，通过禁用来实现）
    public boolean deleteProduct(int id) throws SQLException {
        String sql = "UPDATE products SET is_active = 0 WHERE id = ?";
        
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setInt(1, id);
            return pstmt.executeUpdate() > 0;
        }
    }
    
    // 启用商品
    public boolean enableProduct(int id) throws SQLException {
        String sql = "UPDATE products SET is_active = 1 WHERE id = ?";
        
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setInt(1, id);
            return pstmt.executeUpdate() > 0;
        }
    }
    
    // 禁用商品
    public boolean disableProduct(int id) throws SQLException {
        String sql = "UPDATE products SET is_active = 0 WHERE id = ?";
        
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setInt(1, id);
            return pstmt.executeUpdate() > 0;
        }
    }
    
    // 获取商品通过ID
    public Product getProductById(int id) throws SQLException {
        String sql = "SELECT * FROM products WHERE id = ? AND is_active = 1";
        
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setInt(1, id);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSetToProduct(rs);
                }
            }
        }
        return null;
    }
    
    // 获取所有商品
    public List<Product> getAllProducts() throws SQLException {
        String sql = "SELECT * FROM products ORDER BY create_time DESC";
        List<Product> products = new ArrayList<>();
        
        try (Connection conn = DBUtil.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            
            while (rs.next()) {
                products.add(mapResultSetToProduct(rs));
            }
        }
        return products;
    }
    
    // 获取启用的商品
    public List<Product> getActiveProducts() throws SQLException {
        String sql = "SELECT * FROM products WHERE is_active = 1 ORDER BY create_time DESC";
        List<Product> products = new ArrayList<>();
        
        try (Connection conn = DBUtil.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            
            while (rs.next()) {
                products.add(mapResultSetToProduct(rs));
            }
        }
        return products;
    }
    
    // 将ResultSet映射到Product对象
    private Product mapResultSetToProduct(ResultSet rs) throws SQLException {
        Product product = new Product();
        product.setId(rs.getInt("id"));
        product.setName(rs.getString("name"));
        product.setQuotaGB(rs.getDouble("quota_gb"));
        product.setPrice(rs.getDouble("price"));
        product.setDescription(rs.getString("description"));
        product.setActive(rs.getInt("is_active") == 1);
        product.setCreateTime(rs.getLong("create_time"));
        return product;
    }
}