package netdisk.dao;

import netdisk.model.User;
import netdisk.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class UserDAO {
    // 从ResultSet创建User对象的公共方法
    private User createUserFromResultSet(ResultSet rs) throws SQLException {
        User user = new User();
        user.setId(rs.getInt("id"));
        user.setUsername(rs.getString("username"));
        user.setPassword(rs.getString("password"));
        user.setEmail(rs.getString("email"));
        user.setRole(rs.getString("role"));
        user.setQuota(rs.getLong("quota"));
        user.setUsedSpace(rs.getLong("used_space"));
        user.setCreatedAt(rs.getLong("created_at"));
        Object groupId = rs.getObject("group_id");
        user.setGroupId(groupId != null ? rs.getInt("group_id") : null);
        user.setGroupName(rs.getString("group_name"));
        return user;
    }
    
    public User getUserByUsername(String username) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "SELECT u.*, g.name as group_name FROM users u LEFT JOIN groups g ON u.group_id = g.id WHERE u.username = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setString(1, username);
        ResultSet rs = pstmt.executeQuery();

        User user = null;
        if (rs.next()) {
            user = createUserFromResultSet(rs);
        }

        rs.close();
        pstmt.close();
        return user;
    }

    public User getUserById(int id) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "SELECT u.*, g.name as group_name FROM users u LEFT JOIN groups g ON u.group_id = g.id WHERE u.id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, id);
        ResultSet rs = pstmt.executeQuery();

        User user = null;
        if (rs.next()) {
            user = createUserFromResultSet(rs);
        }

        rs.close();
        pstmt.close();
        return user;
    }

    public void addUser(User user) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "INSERT INTO users (username, password, email, role, quota, used_space, created_at, group_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        PreparedStatement pstmt = conn.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS);
        pstmt.setString(1, user.getUsername());
        pstmt.setString(2, user.getPassword());
        pstmt.setString(3, user.getEmail());
        pstmt.setString(4, user.getRole());
        pstmt.setLong(5, user.getQuota());
        pstmt.setLong(6, user.getUsedSpace());
        pstmt.setLong(7, user.getCreatedAt());
        pstmt.setObject(8, user.getGroupId());
        pstmt.executeUpdate();
        
        // 获取数据库自动生成的ID
        ResultSet rs = pstmt.getGeneratedKeys();
        if (rs.next()) {
            user.setId(rs.getInt(1));
        }
        rs.close();
        pstmt.close();
    }

    public void updateUser(User user) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "UPDATE users SET username = ?, password = ?, email = ?, role = ?, quota = ?, used_space = ?, group_id = ? WHERE id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setString(1, user.getUsername());
        pstmt.setString(2, user.getPassword());
        pstmt.setString(3, user.getEmail());
        pstmt.setString(4, user.getRole());
        pstmt.setLong(5, user.getQuota());
        pstmt.setLong(6, user.getUsedSpace());
        pstmt.setObject(7, user.getGroupId());
        pstmt.setInt(8, user.getId());
        pstmt.executeUpdate();
        pstmt.close();
    }

    public void updateUserGroup(int userId, Integer groupId) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "UPDATE users SET group_id = ? WHERE id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setObject(1, groupId);
        pstmt.setInt(2, userId);
        pstmt.executeUpdate();
        pstmt.close();
    }

    public void updateUserQuota(int userId, long newQuota) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "UPDATE users SET quota = ? WHERE id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setLong(1, newQuota);
        pstmt.setInt(2, userId);
        pstmt.executeUpdate();
        pstmt.close();
    }

    public List<User> getAllUsers() throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "SELECT u.*, g.name as group_name FROM users u LEFT JOIN groups g ON u.group_id = g.id";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        ResultSet rs = pstmt.executeQuery();

        List<User> users = new ArrayList<>();
        while (rs.next()) {
            users.add(createUserFromResultSet(rs));
        }

        rs.close();
        pstmt.close();
        return users;
    }

    public void updateUserUsedSpace(int userId, long additionalSpace) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "UPDATE users SET used_space = used_space + ? WHERE id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setLong(1, additionalSpace);
        pstmt.setInt(2, userId);
        pstmt.executeUpdate();
        pstmt.close();
    }
    
    public void deleteUser(int userId) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "DELETE FROM users WHERE id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, userId);
        pstmt.executeUpdate();
        pstmt.close();
    }
    
    public int getDefaultGroupId() throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "SELECT id FROM groups WHERE default_group = 1";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        ResultSet rs = pstmt.executeQuery();
        
        int defaultGroupId = 1; // 默认值，防止查询失败
        if (rs.next()) {
            defaultGroupId = rs.getInt(1);
        } else {
            // 如果没有找到默认分组，使用普通用户分组
            sql = "SELECT id FROM groups WHERE name = '普通用户'";
            pstmt = conn.prepareStatement(sql);
            rs = pstmt.executeQuery();
            if (rs.next()) {
                defaultGroupId = rs.getInt(1);
            }
        }
        
        rs.close();
        pstmt.close();
        return defaultGroupId;
    }
}

