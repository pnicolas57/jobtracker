package fr.jobtracker.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * Sécurité : un seul compte, session HTTP (cookie), adaptée à une interface Angular.
 * <ul>
 *   <li>{@code POST /api/auth/login} (formulaire username/password) → 204 ou 401 ;</li>
 *   <li>{@code POST /api/auth/logout} → 200 ;</li>
 *   <li>toute l'API ({@code /api/**}) et Swagger exigent d'être connecté (sinon 401, pas de redirection) ;</li>
 *   <li>les fichiers de l'interface Angular sont publics (ils ne contiennent aucune donnée).</li>
 * </ul>
 * Protection CSRF : le cookie de session est en {@code SameSite=Strict} (voir application.yml), ce qui suffit
 * pour une application mono-utilisateur sur le réseau local ; le jeton CSRF de Spring est donc désactivé.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/login").permitAll()
                        .requestMatchers("/api/**", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").authenticated()
                        .anyRequest().permitAll())
                .formLogin(form -> form
                        .loginProcessingUrl("/api/auth/login")
                        .usernameParameter("username")
                        .passwordParameter("password")
                        .successHandler((request, response, authentication) ->
                                response.setStatus(HttpStatus.NO_CONTENT.value()))
                        .failureHandler((request, response, exception) ->
                                response.sendError(HttpStatus.UNAUTHORIZED.value(), "Identifiant ou mot de passe incorrect")))
                .logout(logout -> logout
                        .logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler()))
                .exceptionHandling(ex -> ex.defaultAuthenticationEntryPointFor(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                        PathPatternRequestMatcher.withDefaults().matcher("/api/**")));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(AppProperties properties, PasswordEncoder encoder) {
        AppProperties.Security account = properties.security();
        if (account == null || isBlank(account.username()) || isBlank(account.password())) {
            throw new IllegalStateException(
                    "Compte non configuré : définir les variables d'environnement APP_USERNAME et APP_PASSWORD");
        }
        return new InMemoryUserDetailsManager(User.withUsername(account.username())
                .password(encoder.encode(account.password()))
                .roles("USER")
                .build());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
