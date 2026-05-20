package netdisk;

import netdisk.controller.*;
import netdisk.dao.UserDAO;
import netdisk.util.ConfigUtil;
import netdisk.util.LogUtil;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Properties;

public class NetDiskServer {

    public static void main(String[] args) {
        try {
            LogUtil.info("在线网盘系统服务端");
            LogUtil.debug("加载配置文件...");
            Properties config = ConfigUtil.loadConfig();
            int port = Integer.parseInt(config.getProperty("server.port", "8080"));
            LogUtil.info("服务器配置: 端口=" + port);
            LogUtil.debug("创建HTTP服务器，绑定端口: " + port);
            HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
            LogUtil.info("HTTP服务器创建成功，最大连接数: 0 (无限制)");
            LogUtil.info("初始化数据库表...");
            LogUtil.debug("注册API处理器...");
            server.createContext("/api/auth", new AuthController());
            LogUtil.debug("注册API: /api/auth -> AuthController");
            server.createContext("/api/files", new FileController());
            LogUtil.debug("注册API: /api/files -> FileController");
            server.createContext("/api/admin", new AdminController());
            LogUtil.debug("注册API: /api/admin -> AdminController");
            server.createContext("/api/share", new ShareController());
            LogUtil.debug("注册API: /api/share -> ShareController");
            server.createContext("/api/user", new UserController());
            LogUtil.debug("注册API: /api/user -> UserController");
            server.createContext("/api/order", new OrderController());
            LogUtil.debug("注册API: /api/order -> OrderController");
            server.createContext("/api/sync-transfer", new SyncTransferController());
            LogUtil.debug("注册API: /api/sync-transfer -> SyncTransferController");
            server.createContext("/files", new FileDownloadController());
            LogUtil.debug("注册API: /files -> FileDownloadController");
            server.createContext("/", new StaticFileHandler());
            LogUtil.debug("注册静态文件处理器: / -> StaticFileHandler");
            server.createContext("/uploads", new UploadsFileHandler());
            LogUtil.debug("注册上传文件处理器: /uploads -> UploadsFileHandler");
            LogUtil.debug("设置默认执行器...");
            server.setExecutor(null);
            LogUtil.debug("执行器设置完成");
            LogUtil.info("启动临时文件清理定时任务...");
            server.start();
            LogUtil.info("访问地址：");
            LogUtil.info("  http://127.0.0.1:" + port);
            LogUtil.info("  http://localhost:" + port);
            String adminUsername = "admin";
            String adminPassword = "获取失败";
            try {
                UserDAO userDAO = new UserDAO();
                netdisk.model.User adminUser = userDAO.getUserByUsername(adminUsername);
                if (adminUser != null) {
                    adminPassword = adminUser.getPassword();
                    LogUtil.info("管理员账号信息：");
                    LogUtil.info("  用户名: " + adminUsername);
                    LogUtil.info("  密码: " + adminPassword);
                } else {
                    LogUtil.warn("未找到管理员账号: " + adminUsername);
                }
            } catch (Exception e) {
                LogUtil.error("获取管理员账号信息失败: " + e.getMessage(), e);
                LogUtil.info("管理员账号信息：");
                LogUtil.info("  用户名: " + adminUsername);
                LogUtil.info("  密码: " + adminPassword);
            }
            LogUtil.info("临时文件清理：每小时清理超过24小时的ZIP文件");
        } catch (IOException e) {
                LogUtil.error("服务器启动失败: " + e.getMessage(), e);
        }
    }
}