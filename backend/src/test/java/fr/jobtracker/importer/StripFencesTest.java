package fr.jobtracker.importer;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StripFencesTest {

    @Test
    void retireLesBlocsDeCode() {
        assertThat(ImportService.stripFences("```json\n{\"a\":1}\n```")).isEqualTo("{\"a\":1}");
    }

    @Test
    void retireLeTexteAutourDuJson() {
        assertThat(ImportService.stripFences("Voici le JSON :\n{\"a\":{\"b\":2}}\nBonne journée"))
                .isEqualTo("{\"a\":{\"b\":2}}");
    }

    @Test
    void laisseUnJsonPropreIntact() {
        assertThat(ImportService.stripFences("  {\"a\":1}  ")).isEqualTo("{\"a\":1}");
    }

    @Test
    void videSiNull() {
        assertThat(ImportService.stripFences(null)).isEmpty();
    }
}
