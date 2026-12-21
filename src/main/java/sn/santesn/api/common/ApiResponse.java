package sn.santesn.api.common;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Format de réponse unique de l'API, identique à l'ancienne version Node :
 * { "success": true, "message": "...", "data": ... }.
 */
public final class ApiResponse {

    private ApiResponse() {}

    public static Map<String, Object> success(Object data) {
        return success(data, "Succès");
    }

    public static Map<String, Object> success(Object data, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("message", message);
        body.put("data", data);
        return body;
    }

    public static Map<String, Object> created(Object data, String message) {
        return success(data, message);
    }

    public static Map<String, Object> created(Object data) {
        return success(data, "Ressource créée");
    }

    public static Map<String, Object> noContent(String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("message", message);
        return body;
    }

    public static Map<String, Object> error(String message, Object errors) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("message", message);
        if (errors != null) body.put("errors", errors);
        return body;
    }

    public static Map<String, Object> paginated(List<?> data, long total, int page, int limit) {
        int totalPages = limit > 0 ? (int) Math.ceil((double) total / limit) : 0;
        Map<String, Object> pagination = new LinkedHashMap<>();
        pagination.put("total", total);
        pagination.put("page", page);
        pagination.put("limit", limit);
        pagination.put("totalPages", totalPages);
        pagination.put("hasNextPage", page < totalPages);
        pagination.put("hasPrevPage", page > 1);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("data", data);
        body.put("pagination", pagination);
        return body;
    }
}
