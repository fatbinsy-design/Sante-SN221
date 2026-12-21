package sn.santesn.api.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import sn.santesn.api.common.AppException;

/** Accès à l'utilisateur connecté depuis les contrôleurs et services. */
public final class CurrentUser {

    private CurrentUser() {}

    public static AuthUser getOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthUser u) return u;
        return null;
    }

    public static AuthUser get() {
        AuthUser u = getOrNull();
        if (u == null) throw AppException.unauthorized("Token requis");
        return u;
    }
}
