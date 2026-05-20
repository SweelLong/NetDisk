package netdisk.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class DetailedShareCheck {
    public static void main(String[] args) {
        try {
            Connection conn = DBUtil.getConnection();
            
            // 详细检查所有分享记录，包括allow_search字段的值
            String sql = "SELECT s.*, f.file_name, f.file_size, u.username, " +
                         "CASE WHEN s.expire_time IS NULL OR s.expire_time > ? THEN 1 ELSE 0 END as is_valid " +
                         "FROM shares s " +
                         "JOIN files f ON s.file_id = f.id " +
                         "JOIN users u ON f.user_id = u.id " +
                         "ORDER BY f.upload_time DESC";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setLong(1, System.currentTimeMillis());
            ResultSet rs = pstmt.executeQuery();
            
            System.out.println("All share records details:");
            System.out.println("ID\tShare Code\tFile Name\t\tFile Size\tUser\tAllow Search\tIs Valid\tExpire Time");
            System.out.println("--\t----------\t---------\t\t---------\t----\t------------\t--------\t----------");
            
            while (rs.next()) {
                int id = rs.getInt("id");
                String shareCode = rs.getString("share_code");
                String fileName = rs.getString("file_name");
                long fileSize = rs.getLong("file_size");
                String username = rs.getString("username");
                boolean allowSearch = rs.getBoolean("allow_search");
                boolean isValid = rs.getBoolean("is_valid");
                Long expireTime = rs.getLong("expire_time");
                
                String expireStr = (expireTime == 0 || expireTime > System.currentTimeMillis()) ? 
                                   "Permanent" : 
                                   new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date(expireTime));
                
                System.out.printf("%d\t%s\t\t%-20s\t%d\t\t%s\t%s\t\t%s\t%s\n", 
                                id, shareCode, fileName, fileSize, username, 
                                allowSearch ? "Yes" : "No", 
                                isValid ? "Yes" : "No", 
                                expireStr);
            }
            rs.close();
            pstmt.close();
            
            // 专门检查allow_search=1的记录
            System.out.println("\nShares that allow search (allow_search = 1):");
            sql = "SELECT s.*, f.file_name, f.file_size, u.username FROM shares s " +
                  "JOIN files f ON s.file_id = f.id " +
                  "JOIN users u ON f.user_id = u.id " +
                  "WHERE s.allow_search = 1 AND (s.expire_time IS NULL OR s.expire_time > ?) " +
                  "ORDER BY f.upload_time DESC";
            pstmt = conn.prepareStatement(sql);
            pstmt.setLong(1, System.currentTimeMillis());
            rs = pstmt.executeQuery();
            
            int count = 0;
            while (rs.next()) {
                String shareCode = rs.getString("share_code");
                String fileName = rs.getString("file_name");
                long fileSize = rs.getLong("file_size");
                String username = rs.getString("username");
                
                System.out.printf("- Share Code: %s, File Name: %s, Size: %d bytes, User: %s\n", 
                                shareCode, fileName, fileSize, username);
                count++;
            }
            
            System.out.println("\nTotal valid shares that allow search: " + count);
            
            rs.close();
            pstmt.close();
            
            conn.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}