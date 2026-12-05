package fr.jobtracker.offers;

import fr.jobtracker.TestData;
import fr.jobtracker.cv.document.CvDocument;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CriteriaFromCvTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 5);

    @Test
    void critèresTirésDuCvDExemple() {
        CvDocument cv = TestData.document();
        SearchCriteria criteria = CriteriaFromCv.derive(cv, TODAY);

        // Titre du CV puis intitulés des dernières expériences, en casse lisible, sans doublon
        assertThat(criteria.jobTitles())
                .containsExactly("Tech Lead / Expert Java Senior", "Tech Lead Java", "Développeur Java");
        // Compétences visibles et non vides ; la catégorie « Outils » est masquée dans l'exemple
        assertThat(criteria.technologies()).containsExactly("Java 21", "Spring Boot");
        // Première expérience : 2015-01
        assertThat(criteria.yearsOfExperience()).isEqualTo(11);
        assertThat(criteria.location()).isEqualTo("Île-de-France");
        assertThat(criteria.contractTypes()).containsExactly("CDI");
        assertThat(criteria.maxAgeDays()).isEqualTo(30);
    }

    @Test
    void casseMixteConservée() {
        assertThat(CriteriaFromCv.readable("Tech Lead Java")).isEqualTo("Tech Lead Java");
        assertThat(CriteriaFromCv.readable("DÉVELOPPEUR D'APPLICATIONS")).isEqualTo("Développeur D'applications");
    }

    @Test
    void normalisationDesCritères() {
        SearchCriteria raw = new SearchCriteria(List.of(" Tech Lead ", "", "Tech Lead"), null, null, "  ",
                List.of("cdi"), null, null, null, null, null, " ");
        SearchCriteria clean = raw.normalized();

        assertThat(clean.jobTitles()).containsExactly("Tech Lead");
        assertThat(clean.technologies()).isEmpty();
        assertThat(clean.location()).isNull();
        assertThat(clean.contractTypes()).containsExactly("CDI");
        assertThat(clean.maxAgeDays()).isEqualTo(30);
        assertThat(clean.notes()).isNull();
    }

    @Test
    void ancienneteHorsBornesRefusee() {
        SearchCriteria raw = new SearchCriteria(null, null, null, null, null, null, null, null, null, 0, null);
        assertThatThrownBy(raw::normalized).isInstanceOf(IllegalArgumentException.class);
    }
}
