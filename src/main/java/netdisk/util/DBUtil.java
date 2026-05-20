package netdisk.util;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

public class DBUtil {
    private static Connection connection;
    private static Properties config;

    static {
        try {
            // Load configuration
            config = ConfigUtil.loadConfig();
            
            // Create upload directory if not exists
            String uploadDir = config.getProperty("upload.dir");
            File dir = new File(uploadDir);
            if (!dir.exists()) {
                dir.mkdirs();
            }
            
            // Initialize database
            initDatabase();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    public static Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            String url = config.getProperty("db.url");
            connection = DriverManager.getConnection(url);
        }
        return connection;
    }

    private static void initDatabase() throws SQLException {
        Connection conn = getConnection();
        Statement stmt = conn.createStatement();

        // Create groups table
        String createGroupsTable = "CREATE TABLE IF NOT EXISTS groups (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT UNIQUE NOT NULL, " +
                "quota INTEGER NOT NULL DEFAULT " + (10L * 1024 * 1024 * 1024) + ", " + // 10GB default
                "created_at INTEGER NOT NULL, " +
                "is_admin INTEGER NOT NULL DEFAULT 0, " + // 0表示false，1表示true
                "default_group INTEGER NOT NULL DEFAULT 0" + // 0表示false，1表示true
                ")";
        stmt.executeUpdate(createGroupsTable);
        
        // Add default_group column if it doesn't exist (for existing databases)
        try {
            stmt.executeUpdate("ALTER TABLE groups ADD COLUMN default_group INTEGER NOT NULL DEFAULT 0");
        } catch (SQLException e) {
            // Ignore if column already exists
        }

        // Create users table
        String createUsersTable = "CREATE TABLE IF NOT EXISTS users (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "username TEXT UNIQUE NOT NULL, " +
                "password TEXT NOT NULL, " +
                "email TEXT UNIQUE NOT NULL, " +
                "role TEXT NOT NULL DEFAULT 'user', " +
                "quota INTEGER NOT NULL, " +
                "used_space INTEGER NOT NULL DEFAULT 0, " +
                "created_at INTEGER NOT NULL, " +
                "group_id INTEGER, " +
                "FOREIGN KEY (group_id) REFERENCES groups(id) ON DELETE SET NULL" +
                ")";
        stmt.executeUpdate(createUsersTable);

        // Create files table
        String createFilesTable = "CREATE TABLE IF NOT EXISTS files (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_id INTEGER NOT NULL, " +
                "file_name TEXT NOT NULL, " +
                "file_path TEXT NOT NULL, " +
                "file_type TEXT NOT NULL, " +
                "file_size INTEGER NOT NULL, " +
                "upload_time INTEGER NOT NULL, " +
                "is_directory INTEGER NOT NULL DEFAULT 0, " + // 0表示false，1表示true
                "parent_path TEXT NOT NULL DEFAULT '/', " + // 父目录路径，根目录为/
                "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")";
        stmt.executeUpdate(createFilesTable);
        
        // Add is_directory column if it doesn't exist (for existing databases)
        try {
            stmt.executeUpdate("ALTER TABLE files ADD COLUMN is_directory INTEGER NOT NULL DEFAULT 0");
        } catch (SQLException e) {
            // Ignore if column already exists
        }
        
        // Add parent_path column if it doesn't exist (for existing databases)
        try {
            stmt.executeUpdate("ALTER TABLE files ADD COLUMN parent_path TEXT NOT NULL DEFAULT '/'");
        } catch (SQLException e) {
            // Ignore if column already exists
        }

        // Create shares table
        String createSharesTable = "CREATE TABLE IF NOT EXISTS shares (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "file_id INTEGER NOT NULL, " +
                "share_code TEXT UNIQUE NOT NULL, " +
                "password TEXT, " +
                "create_time INTEGER NOT NULL, " +
                "expire_time INTEGER, " +
                "download_count INTEGER NOT NULL DEFAULT 0, " +
                "is_folder INTEGER NOT NULL DEFAULT 0, " +
                "zip_path TEXT, " +
                "FOREIGN KEY (file_id) REFERENCES files(id) ON DELETE CASCADE" +
                ")";
        stmt.executeUpdate(createSharesTable);
        
        // Add is_folder column if it doesn't exist (for existing databases)
        try {
            stmt.executeUpdate("ALTER TABLE shares ADD COLUMN is_folder INTEGER NOT NULL DEFAULT 0");
        } catch (SQLException e) {
            // Ignore if column already exists
        }
        
        // Add zip_path column if it doesn't exist (for existing databases)
        try {
            stmt.executeUpdate("ALTER TABLE shares ADD COLUMN zip_path TEXT");
        } catch (SQLException e) {
            // Ignore if column already exists
        }

        // Create orders table
        String createOrdersTable = "CREATE TABLE IF NOT EXISTS orders (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_id INTEGER NOT NULL, " +
                "quota_gb REAL NOT NULL, " +
                "amount REAL NOT NULL, " +
                "status TEXT NOT NULL, " +
                "create_time INTEGER NOT NULL, " +
                "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")";
        stmt.executeUpdate(createOrdersTable);

        // Create products table
        String createProductsTable = "CREATE TABLE IF NOT EXISTS products (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL, " +
                "quota_gb REAL NOT NULL, " +
                "price REAL NOT NULL, " +
                "description TEXT, " +
                "is_active INTEGER DEFAULT 1, " +  // 1表示启用，0表示禁用
                "create_time INTEGER NOT NULL" +
                ")";
        stmt.executeUpdate(createProductsTable);

        // Create default groups if not exists
        // 创建"普通用户"分组
        ResultSet groupRs = stmt.executeQuery("SELECT COUNT(*) FROM groups WHERE name = '普通用户'");
        if (groupRs.next() && groupRs.getInt(1) == 0) {
            String insertUserGroup = "INSERT INTO groups (name, quota, created_at, is_admin, default_group) VALUES ('普通用户', ?, ?, 0, 1)";
            PreparedStatement groupPstmt = conn.prepareStatement(insertUserGroup);
            long userQuota = 10L * 1024 * 1024 * 1024; // 10GB default
            groupPstmt.setLong(1, userQuota);
            groupPstmt.setLong(2, System.currentTimeMillis());
            groupPstmt.executeUpdate();
            groupPstmt.close();
        } else {
            // 如果普通用户分组已存在，确保将其设置为默认分组
            String updateDefaultGroup = "UPDATE groups SET default_group = 1 WHERE name = '普通用户'";
            PreparedStatement updateStmt = conn.prepareStatement(updateDefaultGroup);
            updateStmt.executeUpdate();
            updateStmt.close();
        }
        groupRs.close();
        
        // 创建"管理员"分组
        groupRs = stmt.executeQuery("SELECT COUNT(*) FROM groups WHERE name = '管理员'");
        if (groupRs.next() && groupRs.getInt(1) == 0) {
            String insertAdminGroup = "INSERT INTO groups (name, quota, created_at, is_admin, default_group) VALUES ('管理员', ?, ?, 1, 0)";
            PreparedStatement groupPstmt = conn.prepareStatement(insertAdminGroup);
            long adminQuota = 100L * 1024 * 1024 * 1024; // 100GB default
            groupPstmt.setLong(1, adminQuota);
            groupPstmt.setLong(2, System.currentTimeMillis());
            groupPstmt.executeUpdate();
            groupPstmt.close();
        }
        groupRs.close();

        // Create default admin user if not exists
        String adminUsername = "admin";
        ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM users WHERE username = '" + adminUsername + "'");
        if (rs.next() && rs.getInt(1) == 0) {
            // 获取管理员分组ID
            ResultSet adminGroupRs = stmt.executeQuery("SELECT id FROM groups WHERE name = '管理员'");
            int adminGroupId = 1; // 默认值
            if (adminGroupRs.next()) {
                adminGroupId = adminGroupRs.getInt(1);
            }
            adminGroupRs.close();
            
            // 创建管理员用户并关联到管理员分组
            String insertAdmin = "INSERT INTO users (username, password, email, role, quota, created_at, group_id) VALUES (?, ?, ?, 'admin', ?, ?, ?)";
            PreparedStatement pstmt = conn.prepareStatement(insertAdmin);
            pstmt.setString(1, adminUsername);
            pstmt.setString(2, "adminadmin");
            pstmt.setString(3, "admin@netdisk.com");
            // Use admin quota for admin user
            long adminUserQuota = 100L * 1024 * 1024 * 1024; // 100GB default
            pstmt.setLong(4, adminUserQuota);
            pstmt.setLong(5, System.currentTimeMillis());
            pstmt.setInt(6, adminGroupId);
            pstmt.executeUpdate();
            pstmt.close();
        }
        rs.close();
        
        // 检查并创建默认商品信息
        createDefaultProducts(conn);
        
        stmt.close();
    }
    
    private static void createDefaultProducts(Connection conn) throws SQLException {
        // 检查商品表是否已有数据
        Statement stmt = conn.createStatement();
        ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM products");
        if (rs.next() && rs.getInt(1) == 0) {
            // 如果没有商品数据，则插入默认商品信息
            String insertProduct = "INSERT INTO products (name, quota_gb, price, description, is_active, create_time) VALUES (?, ?, ?, ?, ?, ?)";
            PreparedStatement pstmt = conn.prepareStatement(insertProduct);
            
            // 插入几个默认商品
            // 商品1: 100GB存储空间
            pstmt.setString(1, "100GB存储套餐");
            pstmt.setDouble(2, 100.0);
            pstmt.setDouble(3, 99.0);
            pstmt.setString(4, "100GB云存储空间，适合个人用户");
            pstmt.setInt(5, 1); // 启用
            pstmt.setLong(6, System.currentTimeMillis());
            pstmt.executeUpdate();
            
            // 商品2: 500GB存储空间
            pstmt.setString(1, "500GB存储套餐");
            pstmt.setDouble(2, 500.0);
            pstmt.setDouble(3, 399.0);
            pstmt.setString(4, "500GB云存储空间，适合家庭使用");
            pstmt.setInt(5, 1); // 启用
            pstmt.setLong(6, System.currentTimeMillis());
            pstmt.executeUpdate();
            
            // 商品3: 1TB存储空间
            pstmt.setString(1, "1TB存储套餐");
            pstmt.setDouble(2, 1024.0);
            pstmt.setDouble(3, 699.0);
            pstmt.setString(4, "1TB云存储空间，适合专业用户");
            pstmt.setInt(5, 1); // 启用
            pstmt.setLong(6, System.currentTimeMillis());
            pstmt.executeUpdate();
            
            // 商品4: 10GB存储空间
            pstmt.setString(1, "10GB存储套餐");
            pstmt.setDouble(2, 10.0);
            pstmt.setDouble(3, 9.9);
            pstmt.setString(4, "10GB云存储空间，入门体验版");
            pstmt.setInt(5, 1); // 启用
            pstmt.setLong(6, System.currentTimeMillis());
            pstmt.executeUpdate();
            
            pstmt.close();
            LogUtil.info("已插入默认商品信息");
        } else {
            LogUtil.info("商品表已有数据，跳过插入默认商品信息");
        }
        rs.close();
        stmt.close();
    }

    public static void closeConnection() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }
}

