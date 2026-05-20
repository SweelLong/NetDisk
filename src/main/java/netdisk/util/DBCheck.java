package netdisk.util;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;

public class DBCheck {
    public static void main(String[] args) {
        try {
            Connection conn = DBUtil.getConnection();
            DatabaseMetaData meta = conn.getMetaData();
            
            // 检查shares表的列
            ResultSet rs = meta.getColumns(null, null, "shares", null);
            System.out.println("Shares表的列结构:");
            while (rs.next()) {
                String columnName = rs.getString("COLUMN_NAME");
                String typeName = rs.getString("TYPE_NAME");
                int size = rs.getInt("COLUMN_SIZE");
                System.out.println("  " + columnName + " (" + typeName + ", size: " + size + ")");
            }
            rs.close();
            
            // 检查表中是否存在allow_search列
            boolean hasAllowSearchColumn = false;
            rs = meta.getColumns(null, null, "shares", null);
            while (rs.next()) {
                String columnName = rs.getString("COLUMN_NAME");
                if ("allow_search".equals(columnName)) {
                    hasAllowSearchColumn = true;
                    break;
                }
            }
            rs.close();
            
            System.out.println("\nallow_search列存在: " + hasAllowSearchColumn);
            
            if (!hasAllowSearchColumn) {
                System.out.println("\n需要添加allow_search列以支持搜索功能。");
                System.out.println("执行SQL: ALTER TABLE shares ADD COLUMN allow_search INTEGER NOT NULL DEFAULT 0");
                
                // 尝试添加列
                try {
                    conn.createStatement().executeUpdate("ALTER TABLE shares ADD COLUMN allow_search INTEGER NOT NULL DEFAULT 0");
                    System.out.println("列添加成功！");
                } catch (SQLException e) {
                    System.out.println("列可能已经存在或添加失败: " + e.getMessage());
                }
            }
            
            conn.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}