package fr.jobtracker.render;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RenderServiceTest {

    @Test
    void nomDeFichierSansAccentNiEspace() {
        CvView view = new CvView("Pierre", "NICOLAS", "Pierre NICOLAS", null, null, null, null, null, "", "",
                List.of(), List.of(), List.of(), List.of());
        assertThat(RenderService.fileName(view, "grenat-clair")).isEqualTo("CV_Pierre_NICOLAS_grenat-clair.pdf");
    }

    @Test
    void libelleDeTemplate() {
        assertThat(TemplateRegistry.label("anthracite-cuivre")).isEqualTo("Anthracite cuivre");
    }
}
