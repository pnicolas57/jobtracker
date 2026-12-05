package fr.jobtracker.offers;

import java.time.Instant;
import java.util.List;

/** Objets échangés par l'API des boîtes mail et des mails d'alerte. */
public final class MailDtos {

    private MailDtos() {
    }

    /**
     * Création ou modification d'une boîte.
     *
     * @param password mot de passe (pour Gmail : mot de passe d'application) ; vide à la modification = inchangé
     */
    public record AccountRequest(String name, String host, Integer port, Boolean ssl, String username,
                                 String password, String folder, List<String> senderFilter) {
    }

    /** Une boîte, sans son mot de passe (jamais renvoyé par l'API). */
    public record AccountView(long id, String name, String host, int port, boolean ssl, String username,
                              String folder, List<String> senderFilter, Instant lastFetchAt, String lastError) {

        static AccountView of(MailAccount a) {
            return new AccountView(a.getId(), a.getName(), a.getHost(), a.getPort(), a.isSsl(), a.getUsername(),
                    a.getFolder(), a.getSenderFilter(), a.getLastFetchAt(), a.getLastError());
        }
    }

    /**
     * Résultat d'une relève.
     *
     * @param added   nouveaux mails enregistrés
     * @param skipped mails ignorés (expéditeur non surveillé)
     * @param more    d'autres mails restent à relever (relancer « Relever »)
     */
    public record FetchResult(int added, int skipped, boolean more, long pending) {
    }

    /** Mail d'alerte, sans son texte (liste). */
    public record MailView(long id, long accountId, String sender, String subject, Instant receivedAt,
                           MailMessage.Status status, int length) {

        static MailView of(MailMessage m) {
            return new MailView(m.getId(), m.getAccountId(), m.getSender(), m.getSubject(), m.getReceivedAt(),
                    m.getStatus(), m.getBody().length());
        }
    }

    /** Mail d'alerte avec son texte nettoyé. */
    public record MailDetail(MailView mail, String body) {
    }

    public record StatusRequest(MailMessage.Status status) {
    }

    /**
     * Prompt d'extraction : les mails qu'il contient (à passer à l'import pour les marquer « traités »).
     *
     * @param remaining mails à traiter restants après ceux-ci
     */
    public record MailPrompt(String prompt, List<Long> mailIds, long remaining) {
    }
}
