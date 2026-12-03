package fr.jobtracker.importer;

import fr.jobtracker.cv.CvContentService;
import fr.jobtracker.cv.document.CvDocument;
import fr.jobtracker.cv.document.CvDocumentValidator;
import fr.jobtracker.version.VersionService;
import fr.jobtracker.version.VersionSummary;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Import « IA manuelle » : l'utilisateur donne le prompt et son PDF à une IA, colle le JSON obtenu,
 * l'application le valide puis l'importe (avec une version « Import du ... »).
 */
@Service
public class ImportService {

    private static final DateTimeFormatter LABEL_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final JsonMapper json;
    private final CvDocumentValidator validator;
    private final CvContentService content;
    private final VersionService versions;
    private final String prompt;

    public ImportService(JsonMapper json, CvDocumentValidator validator, CvContentService content,
                         VersionService versions) {
        this.json = json;
        this.validator = validator;
        this.content = content;
        this.versions = versions;
        try {
            this.prompt = new ClassPathResource("import/prompt.md").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Prompt d'import introuvable", e);
        }
    }

    public String prompt() {
        return prompt;
    }

    /** Analyse et valide sans rien enregistrer. */
    public ValidationResult validate(String raw) {
        CvDocument document;
        try {
            document = json.readValue(stripFences(raw), CvDocument.class);
        } catch (JacksonException e) {
            return ValidationResult.failure(List.of("JSON illisible : " + e.getOriginalMessage()));
        }
        if (document == null) {
            return ValidationResult.failure(List.of("Le texte collé est vide"));
        }
        CvDocument normalized = validator.normalize(document);
        List<String> errors = validator.validate(normalized);
        return errors.isEmpty() ? ValidationResult.success(normalized) : ValidationResult.failure(errors);
    }

    /** Valide, remplace le contenu courant et crée une version « Import du ... ». */
    @Transactional
    public ImportResult importInto(long projectId, String raw) {
        ValidationResult result = validate(raw);
        if (!result.valid()) {
            throw new fr.jobtracker.cv.document.CvValidationException(result.errors());
        }
        CvDocument saved = content.replace(projectId, result.document());
        VersionSummary version = versions.snapshot(projectId,
                "Import du " + ZonedDateTime.now(ZoneId.of("Europe/Paris")).format(LABEL_DATE));
        return new ImportResult(saved, version);
    }

    /**
     * Retire ce qui entoure souvent le JSON dans une réponse d'IA : blocs ```json ... ```,
     * texte avant la première accolade ou après la dernière.
     */
    static String stripFences(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.strip();
        if (text.startsWith("﻿")) {
            text = text.substring(1);
        }
        int fence = text.indexOf("```");
        if (fence >= 0) {
            int lineEnd = text.indexOf('\n', fence);
            int closing = lineEnd < 0 ? -1 : text.indexOf("```", lineEnd);
            if (lineEnd >= 0 && closing > lineEnd) {
                text = text.substring(lineEnd + 1, closing).strip();
            }
        }
        int first = text.indexOf('{');
        int last = text.lastIndexOf('}');
        if (first >= 0 && last > first) {
            text = text.substring(first, last + 1);
        }
        return text;
    }

    public record ValidationResult(boolean valid, List<String> errors, CvDocument document, Stats stats) {

        static ValidationResult success(CvDocument doc) {
            return new ValidationResult(true, List.of(), doc, Stats.of(doc));
        }

        static ValidationResult failure(List<String> errors) {
            return new ValidationResult(false, new ArrayList<>(errors), null, null);
        }
    }

    /** Résumé affiché avant import : « 7 expériences, 42 puces, 4 catégories... ». */
    public record Stats(String fullName, int skillCategories, int skills, int languages, int experiences,
                        int items, int educations) {

        static Stats of(CvDocument d) {
            return new Stats(
                    d.person().firstName() + " " + d.person().lastName(),
                    d.skillCategories().size(),
                    d.skillCategories().stream().mapToInt(c -> c.skills().size()).sum(),
                    d.languages().size(),
                    d.experiences().size(),
                    d.experiences().stream().mapToInt(e -> e.items().size()).sum(),
                    d.educations().size());
        }
    }

    public record ImportResult(CvDocument document, VersionSummary version) {
    }
}
