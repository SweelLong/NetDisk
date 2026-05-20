package netdisk.util;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class ConfigUtil {
    // 配置缓存
    private static Properties cachedConfig = null;
    
    static {
        // 初始化配置文件（如果不存在则创建）
        ConfigInitializer.initializeConfig();
    }
    
    /**
     * 获取基础URL
     * @return 系统基础URL
     */
    public static String getBaseUrl() {
        try {
            Properties config = loadConfig();
            return config.getProperty("baseUrl", "http://localhost:8081");
        } catch (IOException e) {
            // 如果配置加载失败，返回默认值
            return "http://localhost:8081";
        }
    }
    
    /**
     * 获取下载URL路径配置
     * @return 下载URL路径
     */
    public static String getDownloadUrl() {
        try {
            Properties config = loadConfig();
            return config.getProperty("downloadUrl", "/uploads");
        } catch (IOException e) {
            // 如果配置加载失败，返回默认值
            return "/uploads";
        }
    }
    
    public static Properties loadConfig() throws IOException {
        // 使用缓存的配置
        if (cachedConfig != null) {
            return cachedConfig;
        }
        
        Properties properties = new Properties();
        
        // Try different locations to find config.json
        String[] locations = {
            "config.json",
            "src/main/resources/config.json"
        };
        
        // Try file system locations first
        for (String location : locations) {
            try (FileInputStream fis = new FileInputStream(location)) {
                // Read JSON file
                JsonObject jsonObject = JsonParser.parseReader(new java.io.InputStreamReader(fis)).getAsJsonObject();
                
                // Convert JSON to Properties
                convertJsonToProperties(jsonObject, properties, "");
                return properties;
            } catch (IOException e) {
                // Continue to next location
            }
        }
        
        // Try from classpath
        try (InputStream is = ConfigUtil.class.getClassLoader().getResourceAsStream("config.json")) {
            if (is != null) {
                JsonObject jsonObject = JsonParser.parseReader(new java.io.InputStreamReader(is)).getAsJsonObject();
                convertJsonToProperties(jsonObject, properties, "");
                return properties;
            }
        } catch (IOException e) {
            // Continue
        }
        
        // Fall back to properties file for backward compatibility
        locations = new String[]{
            "config.properties",
            "src/main/resources/config.properties"
        };
        
        // Try file system locations first
        for (String location : locations) {
            try (FileInputStream fis = new FileInputStream(location)) {
                properties.load(fis);
                return properties;
            } catch (IOException e) {
                // Continue to next location
            }
        }
        
        // Try from classpath
        try (InputStream is = ConfigUtil.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (is != null) {
                properties.load(is);
                return properties;
            }
        } catch (IOException e) {
            // Continue
        }
        
        // If all locations failed
        throw new IOException("Cannot find config.json or config.properties file");
    }
    
    /**
     * Convert JSON object to Properties recursively
     */
    private static void convertJsonToProperties(JsonObject jsonObject, Properties properties, String prefix) {
        for (String key : jsonObject.keySet()) {
            String fullKey = prefix.isEmpty() ? key : prefix + "." + key;
            
            if (jsonObject.get(key).isJsonObject()) {
                // Recursively handle nested objects
                convertJsonToProperties(jsonObject.getAsJsonObject(key), properties, fullKey);
            } else if (jsonObject.get(key).isJsonPrimitive()) {
                // Handle primitive values (string, number, boolean)
                String value;
                if (jsonObject.get(key).getAsJsonPrimitive().isNumber()) {
                    // Convert number to string directly
                    value = String.valueOf(jsonObject.get(key).getAsJsonPrimitive().getAsNumber());
                } else {
                    // Convert other primitives to string
                    value = jsonObject.get(key).getAsString();
                }
                properties.setProperty(fullKey, value);
            }
        }
    }
}

