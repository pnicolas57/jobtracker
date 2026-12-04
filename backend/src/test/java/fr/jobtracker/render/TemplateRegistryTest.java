package fr.jobtracker.render;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Catalogue réel des modèles (src/main/resources/templates/cv) et leur classement par groupe. */
class TemplateRegistryTest {

    private final TemplateRegistry registry = new TemplateRegistry(new DefaultResourceLoader());

    @Test
    void chaqueModeleAppartientAUnGroupeDeclare() {
        assertThat(registry.list()).isNotEmpty();
        assertThat(registry.list())
                .allSatisfy(t -> assertThat(t.group()).isNotEqualTo(TemplateRegistry.OTHERS.id()));
    }

    @Test
    void groupesDansLOrdreDuFichierEtModeleDOrigineEnTete() {
        List<TemplateRegistry.TemplateGroup> groups = registry.groups();

        assertThat(groups).extracting(TemplateRegistry.TemplateGroup::id)
                .containsExactly("grenat", "couleurs", "sobres", "tech", "creatifs");
        assertThat(groups.getFirst().templates().getFirst().name()).isEqualTo("grenat");
        assertThat(registry.list().getFirst().name()).isEqualTo("grenat");
        assertThat(groups).allSatisfy(g -> assertThat(g.label()).isNotBlank());
    }

    @Test
    void listeEtArbreContiennentLesMemesModeles() {
        List<String> fromTree = registry.groups().stream()
                .flatMap(g -> g.templates().stream())
                .map(TemplateRegistry.TemplateInfo::name)
                .toList();

        assertThat(fromTree).containsExactlyElementsOf(
                registry.list().stream().map(TemplateRegistry.TemplateInfo::name).toList());
    }

    @Test
    void nouveauxModelesBienRanges() {
        assertThat(registry.list())
                .filteredOn(t -> List.of("terminal", "blueprint").contains(t.name()))
                .allSatisfy(t -> assertThat(t.group()).isEqualTo("tech"));
        assertThat(registry.list())
                .filteredOn(t -> t.name().equals("colonne") || t.name().equals("prestige"))
                .allSatisfy(t -> assertThat(t.group()).isEqualTo("sobres"));
    }
}
