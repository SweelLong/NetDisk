package netdisk.dao;

import netdisk.model.Share;
import netdisk.util.DBUtil;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ShareDAO {
    // 确保shares表结构正确
    private void ensureTableStructure(Connection conn) {
        try {
            // 检查表中是否存在is_folder列
            boolean hasIsFolderColumn = false;
            boolean hasZipPathColumn = false;
            boolean hasDownloadCountColumn = false;
            boolean hasAllowSearchColumn = false;
            DatabaseMetaData meta = conn.getMetaData();
            ResultSet rs = meta.getColumns(null, null, "shares", null);
            while (rs.next()) {
                String columnName = rs.getString("COLUMN_NAME");
                if ("is_folder".equals(columnName)) {
                    hasIsFolderColumn = true;
                } else if ("zip_path".equals(columnName)) {
                    hasZipPathColumn = true;
                } else if ("download_count".equals(columnName)) {
                    hasDownloadCountColumn = true;
                } else if ("allow_search".equals(columnName)) {
                    hasAllowSearchColumn = true;
                }
            }
            rs.close();
            
            // 如果不存在is_folder列，则添加
            if (!hasIsFolderColumn) {
                try (PreparedStatement stmt = conn.prepareStatement(
                        "ALTER TABLE shares ADD COLUMN is_folder INTEGER NOT NULL DEFAULT 0")) {
                    stmt.executeUpdate();
                    System.out.println("Added is_folder column to shares table");
                } catch (SQLException e) {
                    System.out.println("Failed to add is_folder column (may already exist): " + e.getMessage());
                }
            }
            
            // 如果不存在zip_path列，则添加
            if (!hasZipPathColumn) {
                try (PreparedStatement stmt = conn.prepareStatement(
                        "ALTER TABLE shares ADD COLUMN zip_path TEXT")) {
                    stmt.executeUpdate();
                    System.out.println("Added zip_path column to shares table");
                } catch (SQLException e) {
                    System.out.println("Failed to add zip_path column (may already exist): " + e.getMessage());
                }
            }
            
            // 如果不存在download_count列，则添加
            if (!hasDownloadCountColumn) {
                try (PreparedStatement stmt = conn.prepareStatement(
                        "ALTER TABLE shares ADD COLUMN download_count INTEGER NOT NULL DEFAULT 0")) {
                    stmt.executeUpdate();
                    System.out.println("Added download_count column to shares table");
                } catch (SQLException e) {
                    System.out.println("Failed to add download_count column (may already exist): " + e.getMessage());
                }
            }
            
            // 如果不存在allow_search列，则添加
            if (!hasAllowSearchColumn) {
                try (PreparedStatement stmt = conn.prepareStatement(
                        "ALTER TABLE shares ADD COLUMN allow_search INTEGER NOT NULL DEFAULT 0")) {
                    stmt.executeUpdate();
                    System.out.println("Added allow_search column to shares table");
                } catch (SQLException e) {
                    System.out.println("Failed to add allow_search column (may already exist): " + e.getMessage());
                }
            }
        } catch (SQLException e) {
            System.out.println("Error checking table structure: " + e.getMessage());
        }
    }

    // 创建分享记录
    public int createShare(Share share) throws SQLException {
        Connection conn = null;
        PreparedStatement pstmt = null;
        ResultSet rs = null;
        try {
            conn = DBUtil.getConnection();
            // 确保表结构正确
            ensureTableStructure(conn);
            
            // 检测数据库支持的列
            boolean hasIsFolderColumn = false;
            boolean hasZipPathColumn = false;
            boolean hasDownloadCountColumn = false;
            boolean hasAllowSearchColumn = false;
            DatabaseMetaData meta = conn.getMetaData();
            ResultSet columnRs = meta.getColumns(null, null, "shares", null);
            while (columnRs.next()) {
                String columnName = columnRs.getString("COLUMN_NAME");
                if ("is_folder".equals(columnName)) {
                    hasIsFolderColumn = true;
                } else if ("zip_path".equals(columnName)) {
                    hasZipPathColumn = true;
                } else if ("download_count".equals(columnName)) {
                    hasDownloadCountColumn = true;
                } else if ("allow_search".equals(columnName)) {
                    hasAllowSearchColumn = true;
                }
            }
            columnRs.close();
            
            // 根据表结构动态构建SQL语句
            StringBuilder sqlBuilder = new StringBuilder("INSERT INTO shares (");
            sqlBuilder.append("file_id, share_code, password, create_time, expire_time");
            
            List<Object> params = new ArrayList<>();
            params.add(share.getFileId());
            params.add(share.getShareCode());
            params.add(share.getPassword());
            params.add(share.getCreateTime());
            params.add(share.getExpireTime());
            
            if (hasDownloadCountColumn) {
                sqlBuilder.append(", download_count");
                params.add(share.getDownloadCount());
            }
            if (hasIsFolderColumn) {
                sqlBuilder.append(", is_folder");
                params.add(share.isFolder() ? 1 : 0);
            }
            if (hasZipPathColumn) {
                sqlBuilder.append(", zip_path");
                params.add(share.getZipPath());
            }
            if (hasAllowSearchColumn) {
                sqlBuilder.append(", allow_search");
                params.add(share.isAllowSearch() ? 1 : 0);
            }
            
            sqlBuilder.append(") VALUES (");
            for (int i = 0; i < params.size(); i++) {
                if (i > 0) sqlBuilder.append(", ");
                sqlBuilder.append("?");
            }
            sqlBuilder.append(")");
            
            String sql = sqlBuilder.toString();
            pstmt = conn.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS);
            
            for (int i = 0; i < params.size(); i++) {
                Object param = params.get(i);
                if (param == null) {
                    pstmt.setNull(i + 1, java.sql.Types.VARCHAR);
                } else if (param instanceof Integer) {
                    pstmt.setInt(i + 1, (Integer) param);
                } else if (param instanceof Long) {
                    Long longVal = (Long) param;
                    pstmt.setLong(i + 1, longVal);
                } else if (param instanceof String) {
                    String strVal = (String) param;
                    if (strVal == null || strVal.isEmpty()) {
                        pstmt.setNull(i + 1, java.sql.Types.VARCHAR);
                    } else {
                        pstmt.setString(i + 1, strVal);
                    }
                } else if (param instanceof Boolean) {
                    pstmt.setBoolean(i + 1, (Boolean) param);
                } else {
                    pstmt.setObject(i + 1, param);
                }
            }
            
            pstmt.executeUpdate();
            
            // 获取生成的ID
            rs = pstmt.getGeneratedKeys();
            if (rs.next()) {
                share.setId(rs.getInt(1));
            }
            
            return share.getId();
        } catch (SQLException e) {
            System.out.println("SQL Error in createShare: " + e.getMessage());
            throw e;
        } finally {
            if (rs != null) try { rs.close(); } catch (SQLException e) { e.printStackTrace(); }
            if (pstmt != null) try { pstmt.close(); } catch (SQLException e) { e.printStackTrace(); }
            if (conn != null) try { conn.close(); } catch (SQLException e) { e.printStackTrace(); }
        }
    }

    // 从ResultSet创建Share对象的公共方法
    private Share createShareFromResultSet(ResultSet rs) throws SQLException {
        Share share = new Share();
        share.setId(rs.getInt("id"));
        share.setFileId(rs.getInt("file_id"));
        share.setShareCode(rs.getString("share_code"));
        share.setPassword(rs.getString("password"));
        share.setCreateTime(rs.getLong("create_time"));
        if (rs.getObject("expire_time") != null) {
            share.setExpireTime(rs.getLong("expire_time"));
        }
        share.setDownloadCount(rs.getInt("download_count"));
        
        // 处理is_folder列值
        boolean isFolderValue = false;
        try {
            // 尝试获取is_folder列值
            isFolderValue = rs.getBoolean("is_folder");
        } catch (SQLException e1) {
            try {
                // 如果is_folder不存在，尝试获取isFolder列
                isFolderValue = rs.getBoolean("isFolder");
            } catch (SQLException e2) {
                // 如果都不存在，使用默认值false
                System.out.println("Warning: Folder status column not found, defaulting to false");
            }
        }
        share.setFolder(isFolderValue);
        share.setZipPath(rs.getString("zip_path"));
        
        // 处理allow_search列值
        boolean allowSearchValue = false;
        try {
            // 尝试获取allow_search列值
            allowSearchValue = rs.getBoolean("allow_search");
        } catch (SQLException e1) {
            try {
                // 如果allow_search不存在，尝试获取allowSearch列
                allowSearchValue = rs.getBoolean("allowSearch");
            } catch (SQLException e2) {
                // 如果都不存在，使用默认值false
                System.out.println("Warning: Allow search column not found, defaulting to false");
            }
        }
        share.setAllowSearch(allowSearchValue);
        
        return share;
    }
    
    // 根据分享码获取分享记录
    public Share getShareByCode(String shareCode) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "SELECT * FROM shares WHERE share_code = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setString(1, shareCode);
        ResultSet rs = pstmt.executeQuery();

        Share share = null;
        if (rs.next()) {
            share = createShareFromResultSet(rs);
        }

        rs.close();
        pstmt.close();
        return share;
    }

    // 根据文件ID获取分享记录
    public List<Share> getSharesByFileId(int fileId) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "SELECT * FROM shares WHERE file_id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, fileId);
        ResultSet rs = pstmt.executeQuery();

        List<Share> shares = new ArrayList<>();
        while (rs.next()) {
            shares.add(createShareFromResultSet(rs));
        }

        rs.close();
        pstmt.close();
        return shares;
    }

    // 更新下载次数
    public void incrementDownloadCount(int shareId) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "UPDATE shares SET download_count = download_count + 1 WHERE id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, shareId);
        pstmt.executeUpdate();
        pstmt.close();
    }

    // 删除分享记录
    public void deleteShare(int shareId) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "DELETE FROM shares WHERE id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, shareId);
        pstmt.executeUpdate();
        pstmt.close();
    }

    // 根据用户ID获取所有分享记录（需要关联files表）
    public List<Share> getSharesByUserId(int userId) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "SELECT s.* FROM shares s JOIN files f ON s.file_id = f.id WHERE f.user_id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, userId);
        ResultSet rs = pstmt.executeQuery();

        List<Share> shares = new ArrayList<>();
        while (rs.next()) {
            shares.add(createShareFromResultSet(rs));
        }

        rs.close();
        pstmt.close();
        return shares;
    }
    
    // 根据文件ID获取有效的分享记录（未过期的）
    public Share getValidShareByFileId(int fileId) throws SQLException {
        Connection conn = DBUtil.getConnection();
        // 查询未过期的分享记录（expire_time为null或大于当前时间）
        String sql = "SELECT * FROM shares WHERE file_id = ? AND (expire_time IS NULL OR expire_time > ?)";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, fileId);
        pstmt.setLong(2, System.currentTimeMillis());
        ResultSet rs = pstmt.executeQuery();

        Share share = null;
        if (rs.next()) {
            share = createShareFromResultSet(rs);
        }

        rs.close();
        pstmt.close();
        return share;
    }
    
    // 根据文件ID删除分享记录
    public boolean deleteShareByFileId(int fileId) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "DELETE FROM shares WHERE file_id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, fileId);
        int rowsAffected = pstmt.executeUpdate();
        pstmt.close();
        return rowsAffected > 0;
    }
}