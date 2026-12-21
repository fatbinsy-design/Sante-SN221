package sn.santesn.api.common;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Accès centralisé aux variables d'environnement (même noms que l'API Node :
 * PAYDUNYA_MODE, OPENAI_API_KEY, FRONTEND_URL...).
 */
@Component
public class AppEnv {

    private final Environment env;

    public AppEnv(Environment env) {
        this.env = env;
    }

    public String get(String name) {
        String v = env.getProperty(name);
        if (v == null) return null;
        v = v.trim();
        if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"")) v = v.substring(1, v.length() - 1);
        return v;
    }

    public String get(String name, String def) {
        String v = get(name);
        return v == null || v.isEmpty() ? def : v;
    }

    public String first(String... names) {
        for (String n : names) {
            String v = get(n);
            if (v != null && !v.isEmpty()) return v;
        }
        return null;
    }

    public boolean isTrue(String name) {
        return "true".equalsIgnoreCase(get(name, ""));
    }

    public String nodeEnv() {
        return get("APP_ENV", get("NODE_ENV", "development"));
    }

    public boolean isProduction() {
        return "production".equalsIgnoreCase(nodeEnv());
    }

    public boolean isDevelopment() {
        return "development".equalsIgnoreCase(nodeEnv());
    }

    public int getInt(String name, int def) {
        try {
            String v = get(name);
            return v == null || v.isEmpty() ? def : (int) Math.floor(Double.parseDouble(v));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public double getDouble(String name, double def) {
        try {
            String v = get(name);
            return v == null || v.isEmpty() ? def : Double.parseDouble(v);
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
