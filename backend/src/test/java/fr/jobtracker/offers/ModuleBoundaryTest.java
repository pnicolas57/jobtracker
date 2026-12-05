package fr.jobtracker.offers;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Frontière entre les modules : le module Offres peut lire le CV, mais aucun fichier
 * du reste de l'application ne doit dépendre du module Offres.
 * (Lancé depuis le dossier backend, comme le fait Maven.)
 */
class ModuleBoundaryTest {

    private static final Path SOURCES = Path.of("src/main/java/fr/jobtracker");

    @Test
    void lesAutresModulesNeDependentPasDesOffres() throws IOException {
        assertThat(SOURCES).isDirectory();
        List<Path> offenders;
        try (Stream<Path> files = Files.walk(SOURCES)) {
            offenders = files
                    .filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> !p.startsWith(SOURCES.resolve("offers")))
                    .filter(ModuleBoundaryTest::mentionsOffers)
                    .toList();
        }
        assertThat(offenders).as("Fichiers hors du module Offres qui en dépendent").isEmpty();
    }

    private static boolean mentionsOffers(Path file) {
        try {
            return Files.readString(file).contains("fr.jobtracker.offers");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
