package netdisk.dao;

import netdisk.model.File;
import netdisk.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class FileDAO {
    public void addFile(File file) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "INSERT INTO files (user_id, file_name, file_path, file_type, file_size, upload_time, is_directory, parent_path) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, file.getUserId());
        pstmt.setString(2, file.getFileName());
        pstmt.setString(3, file.getFilePath());
        pstmt.setString(4, file.getFileType());
        pstmt.setLong(5, file.getFileSize());
        pstmt.setLong(6, file.getUploadTime());
        pstmt.setBoolean(7, file.isDirectory());
        // 设置父目录路径，如果为null则默认为根目录
        pstmt.setString(8, file.getParentPath() != null ? file.getParentPath() : "/");
        pstmt.executeUpdate();
        pstmt.close();
    }

    // 从ResultSet创建File对象的公共方法
    private File createFileFromResultSet(ResultSet rs) throws SQLException {
        File file = new File();
        file.setId(rs.getInt("id"));
        file.setUserId(rs.getInt("user_id"));
        file.setFileName(rs.getString("file_name"));
        file.setFilePath(rs.getString("file_path"));
        file.setFileType(rs.getString("file_type"));
        file.setFileSize(rs.getLong("file_size"));
        file.setUploadTime(rs.getLong("upload_time"));
        file.setDirectory(rs.getInt("is_directory") == 1);
        file.setParentPath(rs.getString("parent_path"));
        return file;
    }

    public List<File> getFilesByUserId(int userId) throws SQLException {
        return getFilesByUserId(userId, "/");
    }
    
    public List<File> getFilesByUserId(int userId, String parentPath) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "SELECT * FROM files WHERE user_id = ? AND parent_path = ? ORDER BY is_directory DESC, file_name";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, userId);
        pstmt.setString(2, parentPath);
        ResultSet rs = pstmt.executeQuery();

        List<File> files = new ArrayList<>();
        while (rs.next()) {
            files.add(createFileFromResultSet(rs));
        }

        rs.close();
        pstmt.close();
        return files;
    }

    public File getFileById(int fileId) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "SELECT * FROM files WHERE id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, fileId);
        ResultSet rs = pstmt.executeQuery();

        File file = null;
        if (rs.next()) {
            file = createFileFromResultSet(rs);
        }

        rs.close();
        pstmt.close();
        return file;
    }

    public void deleteFile(int fileId) throws SQLException {
        Connection conn = DBUtil.getConnection();
        try {
            conn.setAutoCommit(false);
            
            // 获取要删除的文件信息
            File file = getFileById(fileId);
            if (file != null && file.isDirectory()) {
                // 如果是目录，递归删除其下所有文件和子目录
                deleteDirectoryRecursively(conn, file.getUserId(), file.getFilePath());
            }
            
            // 删除当前文件/目录
            String sql = "DELETE FROM files WHERE id = ?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, fileId);
            pstmt.executeUpdate();
            pstmt.close();
            
            conn.commit();
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(true);
            conn.close();
        }
    }
    
    /**
     * 递归删除目录下的所有文件和子目录
     */
    private void deleteDirectoryRecursively(Connection conn, int userId, String directoryPath) throws SQLException {
        // 查询该目录下的所有子文件和子目录
        String sql = "SELECT id, is_directory, file_path FROM files WHERE user_id = ? AND parent_path = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, userId);
        pstmt.setString(2, directoryPath);
        ResultSet rs = pstmt.executeQuery();
        
        List<File> childFiles = new ArrayList<File>();
        while (rs.next()) {
            File file = new File();
            file.setId(rs.getInt("id"));
            file.setDirectory(rs.getBoolean("is_directory"));
            file.setFilePath(rs.getString("file_path"));
            childFiles.add(file);
        }
        rs.close();
        pstmt.close();
        
        // 递归删除每个子文件/子目录
        for (File childFile : childFiles) {
            if (childFile.isDirectory()) {
                // 如果是子目录，递归删除其内容
                deleteDirectoryRecursively(conn, userId, childFile.getFilePath());
            }
            
            // 删除当前子文件/子目录
            String deleteSql = "DELETE FROM files WHERE id = ?";
            PreparedStatement deletePstmt = conn.prepareStatement(deleteSql);
            deletePstmt.setInt(1, childFile.getId());
            deletePstmt.executeUpdate();
            deletePstmt.close();
        }
    }
    
    // 更新文件路径
    public void updateFilePath(int fileId, String newFilePath, String newParentPath) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "UPDATE files SET file_path = ?, parent_path = ? WHERE id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setString(1, newFilePath);
        // 确保parent_path不为null或空字符串，根目录时始终为"/"
        pstmt.setString(2, newParentPath != null && !newParentPath.isEmpty() ? newParentPath : "/");
        pstmt.setInt(3, fileId);
        pstmt.executeUpdate();
        pstmt.close();
    }
    
    // 更新文件名
    public void updateFileName(int fileId, String newFileName) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "UPDATE files SET file_name = ? WHERE id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setString(1, newFileName);
        pstmt.setInt(2, fileId);
        pstmt.executeUpdate();
        pstmt.close();
    }
    

    
    // 获取指定文件夹下的所有文件
    public List<File> getFilesInFolder(int userId, String folderPath) throws SQLException {
        List<File> files = new ArrayList<>();
        Connection conn = DBUtil.getConnection();
        // 使用parent_path字段查询当前文件夹下的所有文件和文件夹
        String sql = "SELECT f.* FROM files f WHERE f.user_id = ? AND f.parent_path = ? ORDER BY f.is_directory DESC, f.upload_time DESC";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, userId);
        pstmt.setString(2, folderPath);
        
        ResultSet rs = pstmt.executeQuery();
        while (rs.next()) {
            files.add(createFileFromResultSet(rs));
        }
        rs.close();
        pstmt.close();
        return files;
    }
    
    // 根据文件路径获取文件
    public File getFileByFilePath(String filePath) throws SQLException {
        Connection conn = DBUtil.getConnection();
        String sql = "SELECT * FROM files WHERE file_path = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setString(1, filePath);
        ResultSet rs = pstmt.executeQuery();

        File file = null;
        if (rs.next()) {
            file = createFileFromResultSet(rs);
        }

        rs.close();
        pstmt.close();
        return file;
    }
    
    public File getFileByPath(int userId, String filePath) throws SQLException {
        Connection conn = DBUtil.getConnection();
        // 根据userId和filePath获取文件信息
        String sql = "SELECT * FROM files WHERE user_id = ? AND file_path = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, userId);
        pstmt.setString(2, filePath);
        ResultSet rs = pstmt.executeQuery();

        File file = null;
        if (rs.next()) {
            file = createFileFromResultSet(rs);
        }

        rs.close();
        pstmt.close();
        return file;
    }
}

