package fr.jobtracker.offers;

import fr.jobtracker.TestData;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SearchPromptBuilderTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 5);

    @Test
    void toutesLesVariablesSontRemplacées() {
        SearchCriteria criteria = new SearchCriteria(List.of("Tech Lead Java"), List.of("Java", "Spring Boot"), 20,
                "Île-de-France", List.of("CDI"), "2 jours", 55000, List.of("banque"), List.of(), 30, "Pas d'ESN");
        JobOffer known = new JobOffer(JobOffer.SOURCE_CLAUDE_SEARCH, "Tech Lead", "url:a.fr/1");
        known.setUrl("https://a.fr/1");

        String prompt = new SearchPromptBuilder().build(criteria, TestData.document(), List.of(known), TODAY);

        assertThat(prompt).doesNotContain("{{");
        assertThat(prompt)
                .contains("Nous sommes le 2026-12-05")
                .contains("- Postes visés : Tech Lead Java")
                .contains("- Zone géographique : Île-de-France")
                .contains("- Salaire minimum : 55")
                .contains("- Offres publiées depuis le : 2026-11-05")
                .contains("- Consignes particulières : Pas d'ESN")
                .contains("- https://a.fr/1")
                .contains("\"searchDate\": \"2026-12-05\"");
    }

    @Test
    void resumeDuCvSansGrasNiElementsMasques() {
        String cv = SearchPromptBuilder.cvText(TestData.document());

        assertThat(cv).contains("- Titre : TECH LEAD / EXPERT JAVA SENIOR")
                .contains("20 ans d'expérience")
                .doesNotContain("**")
                .contains("2020-10 → aujourd'hui · TECH LEAD JAVA — SOCIÉTÉ EXEMPLE");
        // La catégorie « Outils » est masquée (visible: false) dans l'exemple
        assertThat(cv).doesNotContain("Outils");
    }

    @Test
    void aucuneOffreConnue() {
        assertThat(SearchPromptBuilder.knownText(List.of())).isEqualTo("(aucune pour l'instant)");
    }
}
