package fr.jobtracker.cv;

import fr.jobtracker.TestData;
import fr.jobtracker.cv.document.CvDocument;
import fr.jobtracker.cv.document.CvDocumentValidator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CvDocumentValidatorTest {

    private final CvDocumentValidator validator = new CvDocumentValidator();

    @Test
    void documentExempleValideEtNormalise() {
        CvDocument doc = validator.validateOrThrow(TestData.document());

        assertThat(doc.person().firstName()).isEqualTo("Pierre");
        assertThat(doc.profile().language()).isEqualTo("fr");
        assertThat(doc.skillCategories().getFirst().skills()).containsExactly("Java 21", "Spring Boot");
        assertThat(doc.skillCategories().get(1).visible()).isFalse();
        assertThat(doc.languages().getFirst().cefr()).isEqualTo("B2");
        assertThat(doc.experiences().getFirst().visible()).isTrue();
    }

    @Test
    void signaleLesErreursAvecLeurEmplacement() {
        CvDocument doc = new CvDocument(1,
                new CvDocument.PersonData("Pierre", null, "pas-un-email", null, null, null, null, null),
                new CvDocument.ProfileData("fr", "TITRE", "**gras non fermé", null),
                List.of(),
                List.of(),
                List.of(new CvDocument.ExperienceData("DEV", "ACME", null, null, 0, null, "STAGE",
                        "2020-13", "2019-01", List.of(), null)),
                List.of(new CvDocument.EducationData("DIPLOMA", "Diplôme", null, null, "05/2005", null)));

        List<String> errors = validator.validate(validator.normalize(doc));

        assertThat(errors).anyMatch(e -> e.contains("person.lastName"));
        assertThat(errors).anyMatch(e -> e.contains("email invalide"));
        assertThat(errors).anyMatch(e -> e.contains("gras"));
        assertThat(errors).anyMatch(e -> e.startsWith("Expérience 1 (ACME)") && e.contains("taille d'équipe"));
        assertThat(errors).anyMatch(e -> e.contains("type de contrat inconnu"));
        assertThat(errors).anyMatch(e -> e.contains("date de début invalide"));
        assertThat(errors).anyMatch(e -> e.startsWith("Formation 1") && e.contains("date invalide"));
    }

    @Test
    void finAvantDebutRefusee() {
        CvDocument doc = new CvDocument(1,
                new CvDocument.PersonData("A", "B", null, null, null, null, null, null),
                new CvDocument.ProfileData("fr", "T", null, null),
                null, null,
                List.of(new CvDocument.ExperienceData("DEV", "ACME", null, null, null, null, null,
                        "2020-05", "2020-01", null, null)),
                null);

        assertThat(validator.validate(validator.normalize(doc)))
                .containsExactly("Expérience 1 (ACME) : la date de fin (2020-01) précède la date de début (2020-05)");
    }
}
