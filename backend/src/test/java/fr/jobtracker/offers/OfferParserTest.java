package fr.jobtracker.offers;

import fr.jobtracker.offers.OfferParser.Outcome;
import fr.jobtracker.offers.OfferParser.ParsedOffer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class OfferParserTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 5);

    private final OfferParser parser = new OfferParser(JsonMapper.builder().build());

    private static String offer(String title, String url, String publishedOn) {
        return """
                {"title": %s, "company": "BNP Paribas", "location": "Montreuil (93)", "contractType": "cdi",
                 "salaryMin": 55000, "salaryMax": 61000, "technologies": ["Java", " ", "Spring Boot"],
                 "url": %s, "publishedOn": %s, "matchScore": 90, "champInconnu": true}
                """.formatted(quote(title), quote(url), quote(publishedOn));
    }

    private static String quote(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    @Test
    void litUnObjetAvecOffersEntoureDeTexteEtDeBlocsDeCode() {
        String raw = "Voici les offres :\n```json\n{\"schemaVersion\": 1, \"offers\": ["
                + offer("Tech Lead Java", "https://group.bnpparibas/offre/1", "2026-11-23") + "]}\n```\nBonne chance !";
        Outcome outcome = parser.parse(raw, TODAY);

        assertThat(outcome.readable()).isTrue();
        assertThat(outcome.offers()).hasSize(1);
        ParsedOffer parsed = outcome.offers().getFirst();
        assertThat(parsed.valid()).isTrue();
        assertThat(parsed.offer().contractType()).isEqualTo("CDI");
        assertThat(parsed.offer().technologies()).containsExactly("Java", "Spring Boot");
        assertThat(parsed.publishedOn()).isEqualTo(LocalDate.of(2026, 11, 23));
        assertThat(parsed.dedupKey()).isEqualTo("url:group.bnpparibas/offre/1");
    }

    @Test
    void accepteUnTableauALaRacine() {
        String raw = "[" + offer("A", "https://a.fr/1", "2026-12-01") + "," + offer("B", "https://a.fr/2", "2026-12-02") + "]";
        assertThat(parser.parse(raw, TODAY).offers()).hasSize(2).allMatch(ParsedOffer::valid);
    }

    @Test
    void rejetteUneOffreSansUrlNiDateSansBloquerLesAutres() {
        String raw = "{\"offers\": [" + offer("Sans URL", null, null) + "," + offer("Correcte", "https://a.fr/1", "2026-12-01") + "]}";
        Outcome outcome = parser.parse(raw, TODAY);

        assertThat(outcome.offers()).hasSize(2);
        assertThat(outcome.offers().get(0).errors())
                .containsExactly("URL de l'annonce manquante", "Date de publication manquante");
        assertThat(outcome.offers().get(1).valid()).isTrue();
    }

    @Test
    void rejetteDateInvalideOuFutureEtScoreHorsBornes() {
        String raw = "{\"offers\": ["
                + offer("Date texte", "https://a.fr/1", "novembre 2026") + ","
                + offer("Date future", "https://a.fr/2", "2027-01-15") + ","
                + "{\"title\": \"Score\", \"url\": \"https://a.fr/3\", \"publishedOn\": \"2026-12-01\", \"matchScore\": 150}"
                + "]}";
        Outcome outcome = parser.parse(raw, TODAY);

        assertThat(outcome.offers().get(0).errors().getFirst()).startsWith("Date de publication invalide");
        assertThat(outcome.offers().get(1).errors().getFirst()).startsWith("Date de publication dans le futur");
        assertThat(outcome.offers().get(2).errors().getFirst()).startsWith("Score de pertinence hors de 0–100");
    }

    @Test
    void signaleLeDoublonDansLeMemeJson() {
        String raw = "{\"offers\": [" + offer("A", "https://www.a.fr/1?utm_source=x", "2026-12-01") + ","
                + offer("A bis", "https://a.fr/1/", "2026-12-01") + "]}";
        Outcome outcome = parser.parse(raw, TODAY);

        assertThat(outcome.offers().get(0).duplicateInBatch()).isFalse();
        assertThat(outcome.offers().get(1).duplicateInBatch()).isTrue();
    }

    @Test
    void erreursGlobales() {
        assertThat(parser.parse("   ", TODAY).errors()).containsExactly("Le texte collé est vide");
        assertThat(parser.parse("{\"offres\": []}", TODAY).errors())
                .containsExactly("Le JSON doit contenir une liste « offers »");
        assertThat(parser.parse("{\"offers\": []}", TODAY).errors().getFirst()).contains("vide");
        assertThat(parser.parse("{pas du json", TODAY).errors().getFirst()).startsWith("JSON illisible");
    }

    @Test
    void contratInconnuRamenéANull() {
        String raw = "[{\"title\": \"X\", \"url\": \"https://a.fr/1\", \"publishedOn\": \"2026-12-01\", \"contractType\": \"Mission\"}]";
        assertThat(parser.parse(raw, TODAY).offers().getFirst().offer().contractType()).isNull();
    }
}
