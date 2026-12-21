package sn.santesn.api.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import sn.santesn.api.common.AppException;

/**
 * "Kernel HTTP" : applique l'annotation {@link RequireAuth} avant l'exécution du contrôleur.
 * 401 si le jeton est absent / invalide / expiré, 403 si le rôle n'est pas autorisé.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod hm)) return true;
        RequireAuth rule = hm.getMethodAnnotation(RequireAuth.class);
        if (rule == null) rule = hm.getBeanType().getAnnotation(RequireAuth.class);
        if (rule == null) return true;

        AuthUser user = CurrentUser.getOrNull();
        if (user == null) {
            Object err = request.getAttribute(JwtAuthFilter.AUTH_ERROR_ATTR);
            throw AppException.unauthorized(err != null ? err.toString() : "Token requis");
        }
        String[] roles = rule.roles();
        if (roles.length > 0 && Arrays.stream(roles).noneMatch(user::hasRole)) {
            throw AppException.forbidden("Accès refusé. Rôle requis: " + String.join(", ", roles));
        }
        return true;
    }
}
