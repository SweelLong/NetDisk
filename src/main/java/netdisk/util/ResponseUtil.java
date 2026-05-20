package netdisk.util;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class ResponseUtil {
    public static void sendJSONResponse(HttpExchange exchange, int statusCode, Object response) throws IOException {
        String json = JSONUtil.toJSON(response);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(statusCode, json.getBytes(StandardCharsets.UTF_8).length);
        OutputStream os = exchange.getResponseBody();
        os.write(json.getBytes(StandardCharsets.UTF_8));
        os.close();
    }

    public static void sendErrorResponse(HttpExchange exchange, int statusCode, String message) throws IOException {
        ErrorResponse error = new ErrorResponse(message);
        sendJSONResponse(exchange, statusCode, error);
    }

    public static void sendSuccessResponse(HttpExchange exchange, Object data) throws IOException {
        SuccessResponse response = new SuccessResponse(true, data);
        sendJSONResponse(exchange, 200, response);
    }

    private static class ErrorResponse {
        private boolean success;
        private String message;
        
        public ErrorResponse(String message) {
            this.success = false;
            this.message = message;
        }
        
        public boolean isSuccess() {
            return success;
        }
        
        public void setSuccess(boolean success) {
            this.success = success;
        }
        
        public String getMessage() {
            return message;
        }
        
        public void setMessage(String message) {
            this.message = message;
        }
    }

    private static class SuccessResponse {
        private boolean success;
        private Object data;
        
        public SuccessResponse(boolean success, Object data) {
            this.success = success;
            this.data = data;
        }
        
        public boolean isSuccess() {
            return success;
        }
        
        public void setSuccess(boolean success) {
            this.success = success;
        }
        
        public Object getData() {
            return data;
        }
        
        public void setData(Object data) {
            this.data = data;
        }
    }
}