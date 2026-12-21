package sn.santesn.api.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Déclare qu'une route exige un utilisateur connecté et, si {@code roles} est renseigné,
 * l'un des rôles listés. Équivalent des fonctions httpKernel.auth() / httpKernel.allow(...) de l'API Node.
 *
 * <pre>
 * &#64;RequireAuth                                  // utilisateur connecté
 * &#64;RequireAuth(roles = {"admin", "secretaire"}) // rôle requis
 * </pre>
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireAuth {
    String[] roles() default {};
}
