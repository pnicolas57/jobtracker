package fr.jobtracker.config;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Connexion : {@code POST /api/auth/login} et {@code /api/auth/logout} sont gérés par Spring Security
 * (voir {@link SecurityConfig}). Ce contrôleur indique seulement qui est connecté.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** 200 + identifiant si connecté, 401 sinon (géré par Spring Security). */
    @GetMapping("/me")
    public Me me(Authentication authentication) {
        return new Me(authentication.getName());
    }

    public record Me(String username) {
    }
}
