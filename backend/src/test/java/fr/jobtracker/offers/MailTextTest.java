package fr.jobtracker.offers;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MailTextTest {

    private static final String ALERT = """
            <html><head><style>.x{color:red}</style><title>Alerte</title></head>
            <body>
              <table><tr><td><img src="logo.png"></td>
                <td><a href="https://www.linkedin.com/comm/jobs/view/4242?trackingId=abc&amp;refId=def">Tech Lead Java</a></td></tr>
                <tr><td>BNP Paribas</td><td>Montreuil</td></tr>
                <tr><td><a href="https://www.linkedin.com/comm/jobs/view/4242?trackingId=zzz">Voir l'offre</a></td></tr>
              </table>
              <p>Se désabonner : <a href="https://www.linkedin.com/unsubscribe?utm_source=mail&amp;id=9">ici</a></p>
              <script>alert(1)</script>
            </body></html>
            """;

    @Test
    void htmlEnTexteAvecLiensSansSuiviNiDoublons() {
        String text = MailText.fromHtml(ALERT);

        assertThat(text).contains("Tech Lead Java [https://www.linkedin.com/comm/jobs/view/4242]")
                .contains("BNP Paribas Montreuil")
                .contains("[https://www.linkedin.com/unsubscribe?id=9]")
                .doesNotContain("trackingId")
                .doesNotContain("alert(1)")
                .doesNotContain("color:red")
                .doesNotContain("logo.png");
        // Le même lien n'apparaît qu'une fois
        assertThat(text.split("jobs/view/4242", -1)).hasSize(2);
    }

    @Test
    void preferLaPartieHtmlDUnMailMultipart() throws Exception {
        MimeMessage message = new MimeMessage((Session) null);
        MimeMultipart alternative = new MimeMultipart("alternative");
        MimeBodyPart plain = new MimeBodyPart();
        plain.setText("Version texte", "UTF-8");
        MimeBodyPart html = new MimeBodyPart();
        html.setContent("<p>Version <b>HTML</b></p>", "text/html; charset=UTF-8");
        alternative.addBodyPart(plain);
        alternative.addBodyPart(html);
        message.setContent(alternative);
        message.saveChanges();

        assertThat(MailText.of(message)).isEqualTo("Version HTML");
    }

    @Test
    void texteBrutNettoye() throws Exception {
        MimeMessage message = new MimeMessage((Session) null);
        message.setText("  Ligne 1  \r\n\r\n\r\n\tLigne   2 ", "UTF-8");
        message.saveChanges();

        assertThat(MailText.of(message)).isEqualTo("Ligne 1\n\nLigne 2");
    }

    @Test
    void filtreExpediteurs() {
        List<String> filter = List.of("linkedin.com", "alertes@apec.fr");
        assertThat(SenderFilter.matches(filter, "jobalerts-noreply@linkedin.com")).isTrue();
        assertThat(SenderFilter.matches(filter, "news@e.linkedin.com")).isTrue();
        assertThat(SenderFilter.matches(filter, "alertes@apec.fr")).isTrue();
        assertThat(SenderFilter.matches(filter, "autre@apec.fr")).isFalse();
        assertThat(SenderFilter.matches(filter, "pirate@notlinkedin.com")).isFalse();
        assertThat(SenderFilter.matches(List.of(), "qui@que.ce.soit")).isTrue();
    }
}
