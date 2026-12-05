package fr.jobtracker.offers;

import fr.jobtracker.cv.document.CvDocument;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Prompt « extraction-mails » (v1) : modèle {@code offers/mail-prompt.md} dont les variables
 * {{TODAY}}, {{CV}}, {{COUNT}} et {{MAILS}} sont remplacées. Chaque mail est numéroté par son
 * identifiant en base (« MAIL n° 12 »), que Claude recopie dans « mailRef ».
 */
@Component
public class MailPromptBuilder {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .withZone(ZoneId.of("Europe/Paris"));

    private final String template;

    public MailPromptBuilder() {
        try {
            this.template = new ClassPathResource("offers/mail-prompt.md").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Modèle de prompt d'extraction des mails introuvable", e);
        }
    }

    public String build(CvDocument cv, List<MailMessage> mails, LocalDate today) {
        return template
                .replace("{{TODAY}}", today.toString())
                .replace("{{CV}}", SearchPromptBuilder.cvText(cv))
                .replace("{{COUNT}}", String.valueOf(mails.size()))
                .replace("{{MAILS}}", mailsText(mails));
    }

    static String mailsText(List<MailMessage> mails) {
        return mails.stream().map(m -> """
                ===== MAIL n° %d =====
                De : %s
                Date : %s
                Sujet : %s

                %s
                """.formatted(m.getId(), nullToEmpty(m.getSender()),
                m.getReceivedAt() == null ? "inconnue" : DATE_TIME.format(m.getReceivedAt()),
                nullToEmpty(m.getSubject()), m.getBody()))
                .collect(Collectors.joining("\n"));
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
