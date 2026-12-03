package fr.jobtracker.render;

import fr.jobtracker.TestData;
import fr.jobtracker.cv.document.CvDocument;
import fr.jobtracker.cv.document.CvDocumentValidator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CvViewFactoryTest {

    private final CvViewFactory factory = new CvViewFactory();

    @Test
    void vueDuCv() {
        CvDocument doc = new CvDocumentValidator().validateOrThrow(TestData.document());

        CvView view = factory.create(doc, new byte[]{1, 2, 3}, "image/png");

        assertThat(view.fullName()).isEqualTo("Pierre NICOLAS");
        assertThat(view.photoDataUri()).isEqualTo("data:image/png;base64,AQID");
        assertThat(view.summaryHtml()).isEqualTo("<strong>20 ans</strong> d&#39;expérience en développement Java.");
        // Catégorie masquée et puce masquée exclues
        assertThat(view.skillCategories()).hasSize(1);
        CvView.ExperienceView current = view.experiences().getFirst();
        assertThat(current.itemsHtml()).containsExactly("<strong>Migration technique :</strong> Java 8 → Java 17");
        assertThat(current.startLabel()).isEqualTo("10/2020");
        assertThat(current.endLabel()).isEqualTo("Aujourd'hui");
        assertThat(current.subtitle())
                .isEqualTo("Val de Fontenay - Services Banque en Ligne (12 personnes) – Banque de détail");
        assertThat(view.languages().getFirst().label()).isEqualTo("Anglais (courant)");
        assertThat(view.educations()).extracting(CvView.EducationView::dateLabel).containsExactly("2005", "06/2023");
    }

    @Test
    void echappeLeHtml() {
        assertThat(CvViewFactory.markdownToHtml("<script>**x**")).isEqualTo("&lt;script&gt;<strong>x</strong>");
    }
}
