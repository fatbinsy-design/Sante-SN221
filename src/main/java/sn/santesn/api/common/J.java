package sn.santesn.api.common;

import java.util.LinkedHashMap;
import java.util.Map;

/** Petit utilitaire pour construire des objets JSON ordonnés (les valeurs null sont conservées). */
public final class J {

    private J() {}

    public static Map<String, Object> of(Object... kv) {
        if (kv.length % 2 != 0) throw new IllegalArgumentException("Nombre d'arguments impair");
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    /** Comme {@link #of} mais ignore les valeurs null (équivalent de "undefined" en JavaScript). */
    public static Map<String, Object> compact(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            if (kv[i + 1] != null) m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }
}
