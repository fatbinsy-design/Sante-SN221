package sn.santesn.api.modules.settings;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.santesn.api.common.J;
import sn.santesn.api.domain.entity.AppSetting;
import sn.santesn.api.domain.entity.UserSetting;
import sn.santesn.api.domain.repository.AppSettingRepository;
import sn.santesn.api.domain.repository.UserSettingRepository;

/** Paramètres de la plateforme (admin, site public) et préférences d'affichage de chaque utilisateur. */
@Service
public class SettingsService {

    static final String ADMIN_KEY = "admin-system-settings-v1";
    static final List<String> SECTIONS = List.of("generalSettings", "notificationSettings", "securitySettings", "systemSettings");

    private final AppSettingRepository appSettings;
    private final UserSettingRepository userSettings;
    private final ObjectMapper mapper;
    private final Map<String, Object> defaults;

    public SettingsService(AppSettingRepository appSettings, UserSettingRepository userSettings, ObjectMapper mapper) throws IOException {
        this.appSettings = appSettings;
        this.userSettings = userSettings;
        this.mapper = mapper;
        try (InputStream in = getClass().getResourceAsStream("/settings/default-admin-settings.json")) {
            this.defaults = mapper.readValue(in, new TypeReference<Map<String, Object>>() {});
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> obj(Object v) {
        return v instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }

    private static Map<String, Object> merge(Map<String, Object> base, Map<String, Object> over) {
        Map<String, Object> m = new LinkedHashMap<>(base);
        m.putAll(over);
        return m;
    }

    /** Fusionne la saisie avec les valeurs par défaut, section par section. */
    Map<String, Object> normalizeAdmin(Object input) {
        Map<String, Object> v = obj(input);
        Map<String, Object> out = new LinkedHashMap<>();
        for (String s : SECTIONS) out.put(s, merge(obj(defaults.get(s)), obj(v.get(s))));
        Map<String, Object> mk = obj(v.get("marketingSettings"));
        Map<String, Object> dmk = obj(defaults.get("marketingSettings"));
        out.put("marketingSettings", J.of("about", merge(obj(dmk.get("about")), obj(mk.get("about"))),
                "contact", merge(obj(dmk.get("contact")), obj(mk.get("contact")))));
        if (v.get("updatedAt") instanceof String s) out.put("updatedAt", s);
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAdminSettings() {
        return appSettings.findByKey(ADMIN_KEY).map(row -> {
            Map<String, Object> m = normalizeAdmin(row.getValue());
            m.put("updatedAt", row.getUpdatedAt() == null ? null : row.getUpdatedAt().toString());
            return m;
        }).orElseGet(() -> normalizeAdmin(defaults));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPublicSiteSettings() {
        Map<String, Object> s = getAdminSettings();
        Map<String, Object> g = obj(s.get("generalSettings"));
        return J.of("generalSettings", J.of("appName", g.get("appName"), "appDescription", g.get("appDescription"), "language", g.get("language")),
                "marketingSettings", s.get("marketingSettings"), "updatedAt", s.get("updatedAt"));
    }

    private Map<String, Object> saveAdmin(Map<String, Object> payload) {
        AppSetting row = appSettings.findByKey(ADMIN_KEY).orElseGet(() -> {
            AppSetting a = new AppSetting();
            a.setKey(ADMIN_KEY);
            return a;
        });
        row.setValue(payload);
        appSettings.save(row);
        return payload;
    }

    @Transactional
    public Map<String, Object> updateAdminSettings(Map<String, Object> input) {
        Map<String, Object> payload = normalizeAdmin(input);
        payload.put("updatedAt", Instant.now().toString());
        return saveAdmin(payload);
    }

    @Transactional
    public Map<String, Object> resetAdminSettings() {
        Map<String, Object> payload = normalizeAdmin(defaults);
        payload.put("updatedAt", Instant.now().toString());
        return saveAdmin(payload);
    }

    // ==================== PRÉFÉRENCES UTILISATEUR ====================

    static Map<String, Object> normalizeUser(Object input) {
        Map<String, Object> v = obj(input);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("language", v.get("language") instanceof String s ? s : "fr");
        out.put("isDarkMode", v.get("isDarkMode") instanceof Boolean b ? b : false);
        out.put("selectedTheme", v.get("selectedTheme") instanceof String s ? s : "turquoise");
        if (v.get("updatedAt") instanceof String s) out.put("updatedAt", s);
        Map<String, Object> t = obj(v.get("theme"));
        if (t.get("primary") instanceof String && t.get("secondary") instanceof String && t.get("accent") instanceof String) {
            Map<String, Object> theme = new LinkedHashMap<>();
            for (String k : List.of("primary", "secondary", "accent", "sidebarBackground", "sidebarPrimary", "sidebarAccent")) {
                if (t.get(k) instanceof String s) theme.put(k, s);
            }
            out.put("theme", theme);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getUserSettings(Integer userId) {
        return userSettings.findByUserId(userId).map(row -> {
            Map<String, Object> m = normalizeUser(row.getValue());
            m.put("updatedAt", row.getUpdatedAt() == null ? null : row.getUpdatedAt().toString());
            return m;
        }).orElseGet(() -> normalizeUser(Map.of()));
    }

    @Transactional
    public Map<String, Object> updateUserSettings(Integer userId, Map<String, Object> input) {
        Map<String, Object> merged = new LinkedHashMap<>(getUserSettings(userId));
        merged.putAll(input);
        Map<String, Object> payload = normalizeUser(merged);
        payload.put("updatedAt", Instant.now().toString());
        UserSetting row = userSettings.findByUserId(userId).orElseGet(() -> {
            UserSetting u = new UserSetting();
            u.setUserId(userId);
            return u;
        });
        row.setValue(payload);
        userSettings.save(row);
        return payload;
    }
}
