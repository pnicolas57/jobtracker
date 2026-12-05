package fr.jobtracker.offers;

import jakarta.mail.Address;
import jakarta.mail.FetchProfile;
import jakarta.mail.Folder;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Store;
import jakarta.mail.UIDFolder;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.search.ComparisonTerm;
import jakarta.mail.search.ReceivedDateTerm;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Accès IMAP (Jakarta Mail), en lecture seule : rien n'est supprimé ni marqué comme lu dans la boîte.
 * <p>
 * Relève incrémentale par UID : seuls les mails arrivés depuis la dernière relève sont lus
 * (première relève, ou dossier recréé : les mails reçus depuis {@code since}).
 */
@Component
public class MailFetcher {

    /** Nombre maximal de mails lus par relève (les suivants le seront à la relève d'après). */
    static final int MAX_MESSAGES = 200;
    private static final String TIMEOUT_MS = "30000";

    /** Teste la connexion et le dossier ; liste les dossiers disponibles (libellés Gmail compris). */
    public TestResult test(MailAccount account, String password) {
        try (Store store = connect(account, password)) {
            List<String> folders = new ArrayList<>();
            for (Folder f : store.getDefaultFolder().list("*")) {
                if ((f.getType() & Folder.HOLDS_MESSAGES) != 0) {
                    folders.add(f.getFullName());
                }
            }
            folders.sort(String.CASE_INSENSITIVE_ORDER);
            Folder folder = store.getFolder(account.getFolder());
            if (!folder.exists()) {
                return new TestResult(false, "Connexion réussie, mais le dossier « " + account.getFolder()
                        + " » n'existe pas : choisissez-en un dans la liste", null, folders);
            }
            return new TestResult(true, "Connexion réussie", folder.getMessageCount(), folders);
        } catch (MessagingException e) {
            return new TestResult(false, describe(e), null, List.of());
        }
    }

    public Outcome fetch(MailAccount account, String password, Instant since) throws MessagingException, IOException {
        try (Store store = connect(account, password)) {
            Folder folder = store.getFolder(account.getFolder());
            if (!folder.exists()) {
                throw new MessagingException("Dossier introuvable : « " + account.getFolder() + " »");
            }
            folder.open(Folder.READ_ONLY);
            try {
                UIDFolder uids = (UIDFolder) folder;
                long validity = uids.getUIDValidity();
                boolean incremental = account.getUidValidity() != null && account.getUidValidity() == validity
                        && account.getLastUid() != null;
                long after = incremental ? account.getLastUid() : 0;
                Message[] found = incremental
                        ? uids.getMessagesByUID(after + 1, UIDFolder.LASTUID)
                        : folder.search(new ReceivedDateTerm(ComparisonTerm.GE, Date.from(since)));

                FetchProfile profile = new FetchProfile();
                profile.add(FetchProfile.Item.ENVELOPE);
                profile.add(UIDFolder.FetchProfileItem.UID);
                folder.fetch(found, profile);

                // Plus anciens d'abord ; « UID n:* » renvoie toujours le dernier mail, même déjà lu : filtre sur l'UID
                List<Message> fresh = new ArrayList<>(Arrays.stream(found)
                        .filter(m -> uid(uids, m) > after)
                        .sorted(Comparator.comparingLong(m -> uid(uids, m)))
                        .toList());
                boolean more = fresh.size() > MAX_MESSAGES;
                if (more) {
                    fresh = fresh.subList(0, MAX_MESSAGES);
                }

                long lastUid = after;
                int skipped = 0;
                List<Fetched> kept = new ArrayList<>();
                for (Message message : fresh) {
                    long uid = uid(uids, message);
                    lastUid = Math.max(lastUid, uid);
                    String senderEmail = senderEmail(message);
                    if (!SenderFilter.matches(account.getSenderFilter(), senderEmail)) {
                        skipped++;
                        continue;
                    }
                    String messageId = message instanceof MimeMessage mime ? mime.getMessageID() : null;
                    String key = messageId != null && !messageId.isBlank()
                            ? messageId.trim()
                            : "uid:" + validity + ":" + uid;
                    Date received = message.getReceivedDate() != null ? message.getReceivedDate() : message.getSentDate();
                    kept.add(new Fetched(key, sender(message), message.getSubject(),
                            received == null ? null : received.toInstant(), MailText.of(message)));
                }
                return new Outcome(validity, lastUid == 0 && !incremental ? null : lastUid, kept, skipped, more);
            } finally {
                folder.close(false);
            }
        }
    }

    private static Store connect(MailAccount account, String password) throws MessagingException {
        String protocol = account.isSsl() ? "imaps" : "imap";
        Properties props = new Properties();
        props.put("mail.store.protocol", protocol);
        props.put("mail." + protocol + ".connectiontimeout", TIMEOUT_MS);
        props.put("mail." + protocol + ".timeout", TIMEOUT_MS);
        if (!account.isSsl()) {
            props.put("mail.imap.starttls.enable", "true");
        }
        Store store = Session.getInstance(props).getStore(protocol);
        store.connect(account.getHost(), account.getPort(), account.getUsername(), password);
        return store;
    }

    private static long uid(UIDFolder folder, Message message) {
        try {
            return folder.getUID(message);
        } catch (MessagingException e) {
            return -1;
        }
    }

    private static String senderEmail(Message message) throws MessagingException {
        Address[] from = message.getFrom();
        if (from == null || from.length == 0) {
            return "";
        }
        return from[0] instanceof InternetAddress ia && ia.getAddress() != null
                ? ia.getAddress().toLowerCase(Locale.ROOT)
                : from[0].toString().toLowerCase(Locale.ROOT);
    }

    private static String sender(Message message) throws MessagingException {
        Address[] from = message.getFrom();
        if (from == null || from.length == 0) {
            return null;
        }
        return from[0] instanceof InternetAddress ia ? ia.toUnicodeString() : from[0].toString();
    }

    /** Message d'erreur lisible (identifiants refusés, serveur injoignable...). */
    static String describe(Exception e) {
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        String lower = message.toLowerCase(Locale.ROOT);
        if (lower.contains("authenticat") || lower.contains("invalid credentials") || lower.contains("login")) {
            return "Identifiants refusés par le serveur (pour Gmail : adresse complète + mot de passe d'application) — "
                    + message;
        }
        if (e.getCause() instanceof java.net.UnknownHostException) {
            return "Serveur inconnu : " + message;
        }
        if (e.getCause() instanceof java.net.SocketTimeoutException || e.getCause() instanceof java.net.ConnectException) {
            return "Serveur injoignable (adresse, port ou SSL ?) — " + message;
        }
        return message;
    }

    /** Résultat d'un test de connexion. */
    public record TestResult(boolean ok, String message, Integer messageCount, List<String> folders) {
    }

    /** Mail relevé, prêt à être enregistré. */
    public record Fetched(String dedupKey, String sender, String subject, Instant receivedAt, String body) {
    }

    /**
     * @param lastUid UID du dernier mail lu (null : aucun mail dans la période, position inchangée)
     * @param skipped mails ignorés car d'un expéditeur non surveillé
     * @param more    d'autres mails restent à lire (limite {@link #MAX_MESSAGES} atteinte)
     */
    public record Outcome(long uidValidity, Long lastUid, List<Fetched> kept, int skipped, boolean more) {
    }
}
