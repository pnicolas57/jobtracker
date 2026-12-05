package fr.jobtracker.offers;

import java.util.List;
import java.util.Locale;

/**
 * Filtre sur l'expéditeur d'un mail : une entrée est une adresse complète
 * ({@code jobalerts-noreply@linkedin.com}) ou un domaine ({@code linkedin.com}, qui couvre aussi
 * ses sous-domaines comme {@code e.linkedin.com}). Liste vide = tous les expéditeurs.
 */
public final class SenderFilter {

    private SenderFilter() {
    }

    public static boolean matches(List<String> filter, String senderEmail) {
        if (filter == null || filter.isEmpty()) {
            return true;
        }
        String email = senderEmail == null ? "" : senderEmail.trim().toLowerCase(Locale.ROOT);
        int at = email.lastIndexOf('@');
        String domain = at < 0 ? "" : email.substring(at + 1);
        for (String raw : filter) {
            String entry = raw.trim().toLowerCase(Locale.ROOT);
            if (entry.isEmpty()) {
                continue;
            }
            if (entry.contains("@")) {
                if (email.equals(entry)) {
                    return true;
                }
            } else {
                String d = entry.startsWith("@") ? entry.substring(1) : entry;
                if (domain.equals(d) || domain.endsWith("." + d)) {
                    return true;
                }
            }
        }
        return false;
    }
}
