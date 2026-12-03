package fr.jobtracker.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Paramètres de l'application (préfixe {@code app} dans application.yml).
 *
 * @param security  compte unique de l'application
 * @param gotenberg service de génération PDF
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Security security, Gotenberg gotenberg) {

    /**
     * @param username identifiant de connexion
     * @param password mot de passe (variable d'environnement APP_PASSWORD, jamais dans le code)
     */
    public record Security(String username, String password) {
    }

    /**
     * @param enabled        génération PDF côté serveur active
     * @param url            URL de Gotenberg (ex. http://192.168.1.178:3000)
     * @param connectTimeout délai de connexion
     * @param readTimeout    délai maximal d'une génération
     */
    public record Gotenberg(boolean enabled, String url, Duration connectTimeout, Duration readTimeout) {
    }
}
