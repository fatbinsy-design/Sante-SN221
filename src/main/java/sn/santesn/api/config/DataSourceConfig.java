package sn.santesn.api.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Construit la connexion PostgreSQL à partir des mêmes variables que l'ancienne API Node.
 *
 * <p>Ordre de priorité : SPRING_DATASOURCE_URL (format JDBC), puis DIRECT_URL, puis DATABASE_URL
 * (format "postgresql://user:pass@hote:port/base?sslmode=require", comme fourni par Neon).
 * DIRECT_URL est préférée car Hikari gère déjà son propre pool de connexions.
 *
 * <p>Le paramètre {@code stringtype=unspecified} permet d'écrire les colonnes de type ENUM
 * PostgreSQL ("Role", "StatutRendezVous"...) créées par Prisma à partir de chaînes Java.
 */
@Configuration
public class DataSourceConfig {

    @Bean
    public DataSource dataSource(Environment env) {
        HikariConfig cfg = new HikariConfig();
        String jdbcUrl = env.getProperty("SPRING_DATASOURCE_URL");
        if (isBlank(jdbcUrl)) {
            String raw = firstNonBlank(env.getProperty("DIRECT_URL"), env.getProperty("DATABASE_URL"));
            if (isBlank(raw)) {
                throw new IllegalStateException("[ENV] Variable manquante : DATABASE_URL (ou SPRING_DATASOURCE_URL)");
            }
            ParsedUrl parsed = parse(raw);
            jdbcUrl = parsed.jdbcUrl;
            cfg.setUsername(parsed.user);
            cfg.setPassword(parsed.password);
        } else {
            cfg.setUsername(env.getProperty("SPRING_DATASOURCE_USERNAME"));
            cfg.setPassword(env.getProperty("SPRING_DATASOURCE_PASSWORD"));
        }
        cfg.setJdbcUrl(withParam(jdbcUrl, "stringtype", "unspecified"));
        cfg.setMaximumPoolSize(Integer.parseInt(env.getProperty("DB_POOL_SIZE", "10")));
        cfg.setPoolName("santesn-pool");
        return new HikariDataSource(cfg);
    }

    record ParsedUrl(String jdbcUrl, String user, String password) {}

    static ParsedUrl parse(String raw) {
        String value = raw.trim().replaceAll("^\"|\"$", "");
        if (value.startsWith("jdbc:")) {
            return new ParsedUrl(value, null, null);
        }
        URI uri = URI.create(value.replaceFirst("^postgres(ql)?://", "http://"));
        String user = null;
        String password = null;
        if (uri.getRawUserInfo() != null) {
            String[] parts = uri.getRawUserInfo().split(":", 2);
            user = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
            password = parts.length > 1 ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : null;
        }
        int port = uri.getPort() > 0 ? uri.getPort() : 5432;
        StringBuilder query = new StringBuilder();
        if (uri.getRawQuery() != null) {
            for (String p : uri.getRawQuery().split("&")) {
                // Paramètres propres à Prisma / pgbouncer, inconnus du pilote JDBC
                if (p.startsWith("pgbouncer=") || p.startsWith("connection_limit=")
                        || p.startsWith("pool_timeout=") || p.startsWith("schema=")
                        || p.startsWith("channel_binding=")) {
                    continue;
                }
                if (query.length() > 0) query.append('&');
                query.append(p);
            }
        }
        String jdbc = "jdbc:postgresql://" + uri.getHost() + ":" + port + uri.getRawPath()
                + (query.length() > 0 ? "?" + query : "");
        return new ParsedUrl(jdbc, user, password);
    }

    static String withParam(String url, String key, String val) {
        if (url.contains(key + "=")) return url;
        return url + (url.contains("?") ? "&" : "?") + key + "=" + val;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) if (!isBlank(v)) return v;
        return null;
    }
}
