package netdisk.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ShareCheck {
    public static void main(String[] args) {
        try {
            Connection conn = DBUtil.getConnection();
            
            // 检查有多少分享记录允许搜索
            String sql = "SELECT COUNT(*) as total FROM shares WHERE allow_search = 1";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();
            
            if (rs.next()) {
                int total = rs.getInt("total");
                System.out.println("允许搜索的分享总数: " + total);
            }
            rs.close();
            pstmt.close();
            
            // 查询所有分享记录，包括相关信息
            sql = "SELECT s.*, f.file_name, f.file_size, u.username FROM shares s " +
                  "JOIN files f ON s.file_id = f.id " +
                  "JOIN users u ON f.user_id = u.id " +
                  "WHERE s.allow_search = 1 AND (s.expire_time IS NULL OR s.expire_time > ?) " +
                  "ORDER BY f.upload_time DESC";
            pstmt = conn.prepareStatement(sql);
            pstmt.setLong(1, System.currentTimeMillis());
            rs = pstmt.executeQuery();
            
            System.out.println("\n允许搜索的分享列表:");
            while (rs.next()) {
                System.out.println("分享码: " + rs.getString("share_code") + 
                                 ", 文件名: " + rs.getString("file_name") + 
                                 ", 文件大小: " + rs.getLong("file_size") + 
                                 ", 用户名: " + rs.getString("username") + 
                                 ", 下载次数: " + rs.getInt("download_count") +
                                 ", 创建时间: " + rs.getLong("create_time"));
            }
            rs.close();
            pstmt.close();
            
            conn.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
