package netdisk.dao;

import netdisk.model.Group;
import netdisk.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class GroupDAO {
    public Group getGroupById(int id) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "SELECT * FROM groups WHERE id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, id);
        ResultSet rs = pstmt.executeQuery();

        Group group = null;
        if (rs.next()) {
            group = new Group();
            group.setId(rs.getInt("id"));
            group.setName(rs.getString("name"));
            group.setQuota(rs.getLong("quota"));
            group.setCreatedAt(rs.getLong("created_at"));
            group.setAdmin(rs.getInt("is_admin") == 1);
            group.setDefaultGroup(rs.getInt("default_group") == 1);
            
            // 尝试读取限速字段，如果不存在则使用默认值
            try {
                group.setUploadSpeedLimit(rs.getInt("upload_speed_limit"));
                group.setDownloadSpeedLimit(rs.getInt("download_speed_limit"));
            } catch (SQLException e) {
                // 字段不存在，使用默认值
                group.setUploadSpeedLimit(0);
                group.setDownloadSpeedLimit(0);
            }
        }

        rs.close();
        pstmt.close();
        return group;
    }

    public List<Group> getAllGroups() throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "SELECT * FROM groups";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        ResultSet rs = pstmt.executeQuery();

        List<Group> groups = new ArrayList<>();
        while (rs.next()) {
            Group group = new Group();
            group.setId(rs.getInt("id"));
            group.setName(rs.getString("name"));
            group.setQuota(rs.getLong("quota"));
            group.setCreatedAt(rs.getLong("created_at"));
            group.setAdmin(rs.getInt("is_admin") == 1);
            group.setDefaultGroup(rs.getInt("default_group") == 1);
            
            // 尝试读取限速字段，如果不存在则使用默认值
            try {
                group.setUploadSpeedLimit(rs.getInt("upload_speed_limit"));
                group.setDownloadSpeedLimit(rs.getInt("download_speed_limit"));
            } catch (SQLException e) {
                // 字段不存在，使用默认值
                group.setUploadSpeedLimit(0);
                group.setDownloadSpeedLimit(0);
            }
            groups.add(group);
        }

        rs.close();
        pstmt.close();
        return groups;
    }

    public void addGroup(Group group) throws SQLException {
        Connection conn = DBUtil.getConnection();
        
        // 先尝试检查表结构是否有限速字段
        boolean hasSpeedLimitFields = false;
        try {
            String checkSql = "SELECT upload_speed_limit, download_speed_limit FROM groups LIMIT 1";
            PreparedStatement checkStmt = conn.prepareStatement(checkSql);
            checkStmt.executeQuery();
            checkStmt.close();
            hasSpeedLimitFields = true;
        } catch (SQLException e) {
            // 字段不存在
        }
        
        String sql;
        if (hasSpeedLimitFields) {
            sql = "INSERT INTO groups (name, quota, created_at, is_admin, default_group, upload_speed_limit, download_speed_limit) VALUES (?, ?, ?, ?, ?, ?, ?)";
        } else {
            sql = "INSERT INTO groups (name, quota, created_at, is_admin, default_group) VALUES (?, ?, ?, ?, ?)";
        }
        
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setString(1, group.getName());
        pstmt.setLong(2, group.getQuota());
        pstmt.setLong(3, group.getCreatedAt());
        pstmt.setInt(4, group.isAdmin() ? 1 : 0);
        pstmt.setInt(5, group.isDefaultGroup() ? 1 : 0);
        
        if (hasSpeedLimitFields) {
            pstmt.setInt(6, group.getUploadSpeedLimit());
            pstmt.setInt(7, group.getDownloadSpeedLimit());
        }
        
        pstmt.executeUpdate();
        pstmt.close();
    }

    public void updateGroup(Group group) throws SQLException {
        Connection conn = DBUtil.getConnection();
        // 开始事务
        conn.setAutoCommit(false);
        try {
            // 如果设置为默认分组，先取消其他分组的默认状态
            if (group.isDefaultGroup()) {
                String resetDefaultSql = "UPDATE groups SET default_group = 0";
                PreparedStatement resetStmt = conn.prepareStatement(resetDefaultSql);
                resetStmt.executeUpdate();
                resetStmt.close();
            }
            
            // 检查是否有限速字段
            boolean hasSpeedLimitFields = false;
            try {
                String checkSql = "SELECT upload_speed_limit, download_speed_limit FROM groups LIMIT 1";
                PreparedStatement checkStmt = conn.prepareStatement(checkSql);
                checkStmt.executeQuery();
                checkStmt.close();
                hasSpeedLimitFields = true;
            } catch (SQLException e) {
                // 字段不存在
            }
            
            // 更新当前分组
            String sql;
            if (hasSpeedLimitFields) {
                sql = "UPDATE groups SET name = ?, quota = ?, is_admin = ?, default_group = ?, upload_speed_limit = ?, download_speed_limit = ? WHERE id = ?";
            } else {
                sql = "UPDATE groups SET name = ?, quota = ?, is_admin = ?, default_group = ? WHERE id = ?";
            }
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, group.getName());
            pstmt.setLong(2, group.getQuota());
            pstmt.setInt(3, group.isAdmin() ? 1 : 0);
            pstmt.setInt(4, group.isDefaultGroup() ? 1 : 0);
            
            if (hasSpeedLimitFields) {
                pstmt.setInt(5, group.getUploadSpeedLimit());
                pstmt.setInt(6, group.getDownloadSpeedLimit());
                pstmt.setInt(7, group.getId());
            } else {
                pstmt.setInt(5, group.getId());
            }
            
            pstmt.executeUpdate();
            pstmt.close();
            
            // 提交事务
            conn.commit();
        } catch (SQLException e) {
            // 回滚事务
            conn.rollback();
            throw e;
        } finally {
            // 恢复自动提交
            conn.setAutoCommit(true);
        }
    }

    public void deleteGroup(int groupId) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "DELETE FROM groups WHERE id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, groupId);
        pstmt.executeUpdate();
        pstmt.close();
    }
}