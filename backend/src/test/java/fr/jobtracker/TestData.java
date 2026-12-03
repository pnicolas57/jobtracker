package fr.jobtracker;

import fr.jobtracker.cv.document.CvDocument;
import fr.jobtracker.importer.ImportServiceAccess;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Jeu de données de test : src/test/resources/cv-exemple.json (avec ses ``` d'IA). */
public final class TestData {

    public static final JsonMapper JSON = JsonMapper.builder().build();

    private TestData() {
    }

    public static String raw() {
        try (InputStream in = TestData.class.getResourceAsStream("/cv-exemple.json")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static CvDocument document() {
        return JSON.readValue(ImportServiceAccess.stripFences(raw()), CvDocument.class);
    }
}
