package fr.jobtracker.offers;

import java.net.URI;
import java.net.URISyntaxException;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Clés de dédoublonnage des offres :
 * <ul>
 *   <li>{@code url:<domaine><chemin>[?paramètres utiles]} si l'offre a une URL (schéma, « www. »,
 *       ancre, paramètres de suivi et « / » final ignorés) ;</li>
 *   <li>sinon {@code eto:<entreprise>|<titre>|<lieu>} en minuscules, sans accents ni ponctuation.</li>
 * </ul>
 */
public final class DedupKeys {

    static final int MAX_LENGTH = 1000;

    /** Paramètres de suivi retirés (comparaison sans tenir compte de la casse). */
    private static final Set<String> TRACKING_PARAMS = Set.of(
            "gclid", "fbclid", "msclkid", "trk", "trackingid", "refid", "xtor", "mc_cid", "mc_eid");

    private DedupKeys() {
    }

    public static String of(OfferPayload offer) {
        if (offer.url() != null && !offer.url().isBlank()) {
            return forUrl(offer.url());
        }
        return forCompanyTitleLocation(offer.company(), offer.title(), offer.location());
    }

    public static String forUrl(String url) {
        String trimmed = url.trim();
        String key;
        try {
            URI uri = new URI(trimmed);
            if (uri.getHost() == null) {
                key = trimmed.toLowerCase(Locale.ROOT);
            } else {
                String host = uri.getHost().toLowerCase(Locale.ROOT);
                if (host.startsWith("www.")) {
                    host = host.substring(4);
                }
                String path = uri.getRawPath() == null ? "" : uri.getRawPath();
                while (path.endsWith("/")) {
                    path = path.substring(0, path.length() - 1);
                }
                String query = uri.getRawQuery() == null ? "" : Arrays.stream(uri.getRawQuery().split("&"))
                        .filter(p -> !p.isEmpty() && !isTracking(p))
                        .collect(Collectors.joining("&"));
                key = host + path + (query.isEmpty() ? "" : "?" + query);
            }
        } catch (URISyntaxException e) {
            key = trimmed.toLowerCase(Locale.ROOT);
        }
        return truncate("url:" + key);
    }

    /**
     * URL sans paramètres de suivi ni ancre (garde le schéma et les autres paramètres), pour raccourcir
     * les liens des mails d'alerte. Une URL illisible est rendue telle quelle.
     */
    public static String withoutTracking(String url) {
        String trimmed = url.trim();
        try {
            URI uri = new URI(trimmed);
            if (uri.getHost() == null || uri.getScheme() == null) {
                return trimmed;
            }
            String query = uri.getRawQuery() == null ? "" : Arrays.stream(uri.getRawQuery().split("&"))
                    .filter(p -> !p.isEmpty() && !isTracking(p))
                    .collect(Collectors.joining("&"));
            String path = uri.getRawPath() == null ? "" : uri.getRawPath();
            String port = uri.getPort() < 0 ? "" : ":" + uri.getPort();
            return uri.getScheme() + "://" + uri.getHost() + port + path + (query.isEmpty() ? "" : "?" + query);
        } catch (URISyntaxException e) {
            return trimmed;
        }
    }

    public static String forCompanyTitleLocation(String company, String title, String location) {
        return truncate("eto:" + simplify(company) + "|" + simplify(title) + "|" + simplify(location));
    }

    /** Minuscules, sans accents, ponctuation remplacée par des espaces, espaces réduits. */
    static String simplify(String value) {
        if (value == null) {
            return "";
        }
        String noAccents = Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return noAccents.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static boolean isTracking(String param) {
        int eq = param.indexOf('=');
        String name = (eq < 0 ? param : param.substring(0, eq)).toLowerCase(Locale.ROOT);
        return name.startsWith("utm_") || name.startsWith("at_") || TRACKING_PARAMS.contains(name);
    }

    private static String truncate(String key) {
        return key.length() <= MAX_LENGTH ? key : key.substring(0, MAX_LENGTH);
    }
}
