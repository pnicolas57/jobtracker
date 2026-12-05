package fr.jobtracker.offers;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DedupKeysTest {

    @Test
    void ignoreSchemaWwwAncreEtSlashFinal() {
        assertThat(DedupKeys.forUrl("https://www.Example.com/jobs/123/#apply"))
                .isEqualTo(DedupKeys.forUrl("http://example.com/jobs/123"))
                .isEqualTo("url:example.com/jobs/123");
    }

    @Test
    void retireLesParametresDeSuiviMaisGardeLesAutres() {
        assertThat(DedupKeys.forUrl("https://www.hellowork.com/fr-fr/emplois/85107820.html?utm_source=x&id=7&gclid=abc"))
                .isEqualTo("url:hellowork.com/fr-fr/emplois/85107820.html?id=7");
        assertThat(DedupKeys.forUrl("https://www.linkedin.com/jobs/view/42?refId=a&trackingId=b"))
                .isEqualTo("url:linkedin.com/jobs/view/42");
    }

    @Test
    void sansUrlUtiliseEntrepriseTitreLieuSansAccents() {
        OfferPayload offer = new OfferPayload("Développeur Java Sénior", "Société Générale", "La Défense (92)",
                null, null, null, null, null, null, null, null, "  ", null, null, null, null, null, null, null);
        assertThat(DedupKeys.of(offer)).isEqualTo("eto:societe generale|developpeur java senior|la defense 92");
    }

    @Test
    void urlInvalideGardeeTelleQuelleEnMinuscules() {
        assertThat(DedupKeys.forUrl("Pas une URL")).isEqualTo("url:pas une url");
    }
}
