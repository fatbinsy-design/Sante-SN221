package sn.santesn.api.common;

import java.util.regex.Pattern;

/** Numéros de téléphone sénégalais (+221, préfixes 70, 71, 75, 76, 77, 78, 33). */
public final class Phones {

    private Phones() {}

    private static final Pattern SN = Pattern.compile("^(\\+221|221)?(70|71|76|77|78|75|33)\\d{7}$");
    public static final String INVALID_MESSAGE =
            "Téléphone invalide. Le numéro doit être un numéro sénégalais (+221) avec les préfixes 70, 71, 76, 77, 78, 75 ou 33";

    public static boolean isValid(String value) {
        return value != null && SN.matcher(value.replaceAll("\\s", "")).matches();
    }

    public static String format(String value) {
        if (value == null) return null;
        String cleaned = value.replaceAll("[^\\d+]", "");
        if (cleaned.startsWith("+")) return cleaned;
        if (cleaned.startsWith("221")) return "+" + cleaned;
        if (cleaned.matches("^(70|71|76|77|78|75|33).*")) return "+221" + cleaned;
        return value;
    }
}
