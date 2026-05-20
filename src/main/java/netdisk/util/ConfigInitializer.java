package netdisk.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

public class ConfigInitializer {
    
    /**
     * 初始化配置文件，如果不存在则创建默认配置
     */
    public static void initializeConfig() {
        File configFile = new File("config.json");
        
        if (!configFile.exists()) {
            try {
                // 创建默认配置
                JsonObject config = createDefaultConfig();
                
                // 创建配置文件
                try (FileWriter writer = new FileWriter(configFile)) {
                    Gson gson = new GsonBuilder().setPrettyPrinting().create();
                    gson.toJson(config, writer);
                }
                
                LogUtil.info("配置文件已创建: config.json");
            } catch (IOException e) {
                LogUtil.error("创建配置文件失败: " + e.getMessage(), e);
            }
        }
    }
    
    /**
     * 创建默认配置对象
     */
    private static JsonObject createDefaultConfig() {
        JsonObject config = new JsonObject();
        
        // 服务器配置
        JsonObject server = new JsonObject();
        server.addProperty("port", 1270);
        config.add("server", server);
        
        // 数据库配置
        JsonObject db = new JsonObject();
        db.addProperty("url", "jdbc:sqlite:netdisk.db");
        config.add("db", db);
        
        // 上传配置
        JsonObject upload = new JsonObject();
        upload.addProperty("dir", "uploads/");
        config.add("upload", upload);
        
        // 下载配置
        JsonObject download = new JsonObject();
        download.addProperty("url", "http://localhost:8090/uploads/");
        config.add("download", download);
        
        return config;
    }
}