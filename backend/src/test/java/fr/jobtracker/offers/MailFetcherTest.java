package fr.jobtracker.offers;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.user.GreenMailUser;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Relève IMAP contre un vrai serveur (GreenMail, en mémoire). */
class MailFetcherTest {

    @RegisterExtension
    static final GreenMailExtension GREEN_MAIL = new GreenMailExtension(ServerSetupTest.IMAP)
            .withConfiguration(GreenMailConfiguration.aConfig().withUser("pierre@test.fr", "pierre", "secret"))
            .withPerMethodLifecycle(true);

    private final MailFetcher fetcher = new MailFetcher();
    private GreenMailUser user;
    private MailAccount account;

    @BeforeEach
    void setUp() {
        user = GREEN_MAIL.getUserManager().getUser("pierre@test.fr");
        account = new MailAccount("Test");
        account.setHost("127.0.0.1");
        account.setPort(GREEN_MAIL.getImap().getPort());
        account.setSsl(false);
        account.setUsername("pierre");
        account.setFolder("INBOX");
        account.setSenderFilter(List.of("linkedin.com"));
    }

    private void deliver(String from, String subject, String html) throws Exception {
        MimeMessage message = new MimeMessage((Session) null);
        message.setFrom(new InternetAddress(from));
        message.setRecipients(MimeMessage.RecipientType.TO, "pierre@test.fr");
        message.setSubject(subject, "UTF-8");
        message.setContent(html, "text/html; charset=UTF-8");
        message.saveChanges();
        user.deliver(message);
    }

    private MailFetcher.Outcome fetchAndRemember() throws Exception {
        MailFetcher.Outcome outcome = fetcher.fetch(account, "secret", Instant.now().minus(Duration.ofDays(30)));
        account.setUidValidity(outcome.uidValidity());
        if (outcome.lastUid() != null) {
            account.setLastUid(outcome.lastUid());
        }
        return outcome;
    }

    @Test
    void testDeConnexion() {
        MailFetcher.TestResult ok = fetcher.test(account, "secret");
        assertThat(ok.ok()).isTrue();
        assertThat(ok.folders()).contains("INBOX");

        assertThat(fetcher.test(account, "mauvais").ok()).isFalse();

        account.setFolder("Inexistant");
        MailFetcher.TestResult missing = fetcher.test(account, "secret");
        assertThat(missing.ok()).isFalse();
        assertThat(missing.message()).contains("n'existe pas");
    }

    @Test
    void releveIncrementaleEtFiltreSurLExpediteur() throws Exception {
        deliver("jobalerts-noreply@linkedin.com", "Tech Lead Java : 3 nouvelles offres",
                "<p><a href=\"https://www.linkedin.com/comm/jobs/view/1?trackingId=x\">Tech Lead Java</a></p>");
        deliver("promo@boutique.fr", "Soldes", "<p>-50 %</p>");

        MailFetcher.Outcome first = fetchAndRemember();
        assertThat(first.kept()).hasSize(1);
        assertThat(first.skipped()).isEqualTo(1);
        MailFetcher.Fetched mail = first.kept().getFirst();
        assertThat(mail.subject()).isEqualTo("Tech Lead Java : 3 nouvelles offres");
        assertThat(mail.sender()).contains("jobalerts-noreply@linkedin.com");
        assertThat(mail.body()).contains("Tech Lead Java [https://www.linkedin.com/comm/jobs/view/1]");
        assertThat(mail.dedupKey()).isNotBlank();

        // Rien de nouveau : aucun mail relu (même si IMAP renvoie le dernier pour « UID n:* »)
        assertThat(fetchAndRemember().kept()).isEmpty();

        // Un nouveau mail : seul lui est relevé
        deliver("alertes@e.linkedin.com", "Développeur Java senior", "<p>Nouvelle offre</p>");
        MailFetcher.Outcome third = fetchAndRemember();
        assertThat(third.kept()).extracting(MailFetcher.Fetched::subject).containsExactly("Développeur Java senior");
    }
}
