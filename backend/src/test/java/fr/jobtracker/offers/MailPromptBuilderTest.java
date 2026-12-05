package fr.jobtracker.offers;

import fr.jobtracker.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MailPromptBuilderTest {

    @Test
    void mailsNumerotesEtVariablesRemplacees() {
        MailMessage mail = new MailMessage(1L, "<id@linkedin.com>", "LinkedIn <jobs@linkedin.com>",
                "3 nouvelles offres", Instant.parse("2026-12-04T08:30:00Z"), "Tech Lead Java [https://x.fr/1]");
        ReflectionTestUtils.setField(mail, "id", 12L);

        String prompt = new MailPromptBuilder().build(TestData.document(), List.of(mail), LocalDate.of(2026, 12, 5));

        assertThat(prompt).doesNotContain("{{")
                .contains("Nous sommes le 2026-12-05")
                .contains("## Mails (1)")
                .contains("===== MAIL n° 12 =====")
                .contains("Date : 2026-12-04 09:30")
                .contains("Sujet : 3 nouvelles offres")
                .contains("Tech Lead Java [https://x.fr/1]")
                .contains("- Titre : TECH LEAD / EXPERT JAVA SENIOR");
    }

    @Test
    void lOffreGardeSonMailDOrigine() {
        OfferParser parser = new OfferParser(JsonMapper.builder().build());
        String raw = "[{\"mailRef\": 12, \"title\": \"X\", \"url\": \"https://a.fr/1\", \"publishedOn\": \"2026-12-01\"}]";

        assertThat(parser.parse(raw, LocalDate.of(2026, 12, 5)).offers().getFirst().offer().mailRef()).isEqualTo(12L);
    }
}
