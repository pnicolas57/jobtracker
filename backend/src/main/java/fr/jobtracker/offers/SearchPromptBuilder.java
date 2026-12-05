package fr.jobtracker.offers;

import fr.jobtracker.cv.document.CvDocument;
import fr.jobtracker.cv.document.CvDocument.EducationData;
import fr.jobtracker.cv.document.CvDocument.ExperienceData;
import fr.jobtracker.cv.document.CvDocument.ItemData;
import fr.jobtracker.cv.document.CvDocument.LanguageData;
import fr.jobtracker.cv.document.CvDocument.SkillCategoryData;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Prompt « recherche-offres » (v1) : modèle {@code offers/search-prompt.md} dont les variables
 * {{TODAY}}, {{MIN_DATE}}, {{CRITERIA}}, {{CV}} et {{KNOWN}} sont remplacées.
 */
@Component
public class SearchPromptBuilder {

    static final String TEMPLATE_VERSION = "recherche-offres v1";
    private static final DateTimeFormatter FRENCH_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final String template;

    public SearchPromptBuilder() {
        try {
            this.template = new ClassPathResource("offers/search-prompt.md").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Modèle de prompt de recherche introuvable", e);
        }
    }

    /**
     * @param known offres déjà en base, à exclure (les plus récentes d'abord)
     */
    public String build(SearchCriteria criteria, CvDocument cv, List<JobOffer> known, LocalDate today) {
        SearchCriteria c = criteria.normalized();
        LocalDate minDate = today.minusDays(c.maxAgeDays());
        return template
                .replace("{{TODAY}}", today.toString())
                .replace("{{MIN_DATE}}", minDate.toString())
                .replace("{{CRITERIA}}", criteriaText(c, minDate))
                .replace("{{CV}}", cvText(cv))
                .replace("{{KNOWN}}", knownText(known));
    }

    static String criteriaText(SearchCriteria c, LocalDate minDate) {
        List<String> lines = new ArrayList<>();
        addList(lines, "Postes visés", c.jobTitles());
        addList(lines, "Technologies", c.technologies());
        if (c.yearsOfExperience() != null) {
            lines.add("- Expérience du candidat : " + c.yearsOfExperience() + " ans");
        }
        add(lines, "Zone géographique", c.location());
        addList(lines, "Types de contrat", c.contractTypes());
        add(lines, "Télétravail souhaité", c.remote());
        if (c.minSalary() != null) {
            lines.add("- Salaire minimum : " + NumberFormat.getIntegerInstance(Locale.FRANCE).format(c.minSalary())
                    + " € brut annuel (garde aussi les offres sans salaire affiché)");
        }
        addList(lines, "Secteurs à privilégier", c.preferredSectors());
        addList(lines, "Secteurs à éviter", c.excludedSectors());
        lines.add("- Offres publiées depuis le : " + minDate + " (" + minDate.format(FRENCH_DATE) + ")");
        add(lines, "Consignes particulières", c.notes());
        return String.join("\n", lines);
    }

    /** Résumé texte du CV : seuls les éléments visibles ; le gras Markdown est retiré. */
    static String cvText(CvDocument cv) {
        List<String> lines = new ArrayList<>();
        if (cv.profile() != null) {
            add(lines, "Titre", cv.profile().headline());
            add(lines, "Accroche", plain(cv.profile().summary()));
            add(lines, "Disponibilité", cv.profile().availability());
        }
        if (cv.person() != null) {
            add(lines, "Ville", cv.person().city());
        }
        List<ExperienceData> experiences = visible(cv.experiences(), ExperienceData::visible);
        if (!experiences.isEmpty()) {
            lines.add("- Expériences :");
            for (ExperienceData e : experiences) {
                String period = e.start() + " → " + (e.end() == null ? "aujourd'hui" : e.end());
                String where = joinNonBlank(", ", e.location(), e.teamName(), e.context());
                lines.add("  - " + period + " · " + nullToEmpty(e.jobTitle()) + " — " + nullToEmpty(e.company())
                        + (where.isEmpty() ? "" : " (" + where + ")"));
                for (ItemData item : visible(e.items(), ItemData::visible)) {
                    if (item.text() != null && !item.text().isBlank()) {
                        lines.add("    • " + plain(item.text()));
                    }
                }
            }
        }
        List<SkillCategoryData> categories = visible(cv.skillCategories(), SkillCategoryData::visible);
        if (!categories.isEmpty()) {
            lines.add("- Compétences :");
            for (SkillCategoryData category : categories) {
                String skills = category.skills() == null ? "" : category.skills().stream()
                        .filter(s -> s != null && !s.isBlank()).collect(Collectors.joining(", "));
                lines.add("  - " + nullToEmpty(category.name()) + " : " + skills);
            }
        }
        List<LanguageData> languages = visible(cv.languages(), LanguageData::visible);
        if (!languages.isEmpty()) {
            lines.add("- Langues : " + languages.stream()
                    .map(l -> nullToEmpty(l.name()) + (l.level() == null ? "" : " (" + l.level() + ")"))
                    .collect(Collectors.joining(", ")));
        }
        List<EducationData> educations = visible(cv.educations(), EducationData::visible);
        if (!educations.isEmpty()) {
            lines.add("- Formation :");
            for (EducationData ed : educations) {
                lines.add("  - " + nullToEmpty(ed.date()) + " · " + nullToEmpty(ed.title())
                        + (ed.institution() == null ? "" : " — " + ed.institution()));
            }
        }
        return String.join("\n", lines);
    }

    static String knownText(List<JobOffer> known) {
        if (known == null || known.isEmpty()) {
            return "(aucune pour l'instant)";
        }
        return known.stream()
                .map(o -> "- " + (o.getUrl() != null ? o.getUrl()
                        : nullToEmpty(o.getCompany()) + " — " + o.getTitle()))
                .collect(Collectors.joining("\n"));
    }

    private static <T> List<T> visible(List<T> items, java.util.function.Function<T, Boolean> visible) {
        if (items == null) {
            return List.of();
        }
        return items.stream().filter(i -> i != null && !Boolean.FALSE.equals(visible.apply(i))).toList();
    }

    private static void add(List<String> lines, String label, String value) {
        if (value != null && !value.isBlank()) {
            lines.add("- " + label + " : " + value.trim());
        }
    }

    private static void addList(List<String> lines, String label, List<String> values) {
        if (values != null && !values.isEmpty()) {
            lines.add("- " + label + " : " + String.join(", ", values));
        }
    }

    private static String plain(String markdown) {
        return markdown == null ? null : markdown.replace("**", "");
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String joinNonBlank(String separator, String... values) {
        return java.util.Arrays.stream(values)
                .filter(v -> v != null && !v.isBlank())
                .collect(Collectors.joining(separator));
    }
}
