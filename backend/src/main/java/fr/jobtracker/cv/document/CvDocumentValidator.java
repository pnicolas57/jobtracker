package fr.jobtracker.cv.document;

import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Normalise puis contrôle un {@link CvDocument}. Les messages d'erreur sont en français et
 * indiquent l'élément concerné (« Expérience 3 (NEOXAM) : date de début manquante »).
 */
@Component
public class CvDocumentValidator {

    private static final Pattern YEAR_MONTH = Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");
    private static final Pattern YEAR = Pattern.compile("^\\d{4}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Set<String> CONTRACT_TYPES = Set.of("CDI", "CDD", "FREELANCE", "CONSULTANT", "INTERNSHIP");
    private static final Set<String> EDUCATION_TYPES = Set.of("DIPLOMA", "CERTIFICATION", "TRAINING");
    private static final Set<String> CEFR = Set.of("A1", "A2", "B1", "B2", "C1", "C2");

    /** Normalise (espaces, champs vides → null, listes nulles → vides, visible → true) puis valide. */
    public CvDocument validateOrThrow(CvDocument document) {
        CvDocument normalized = normalize(document);
        List<String> errors = validate(normalized);
        if (!errors.isEmpty()) {
            throw new CvValidationException(errors);
        }
        return normalized;
    }

    public CvDocument normalize(CvDocument doc) {
        if (doc == null) {
            return null;
        }
        CvDocument.PersonData p = doc.person();
        CvDocument.PersonData person = p == null ? null : new CvDocument.PersonData(
                clean(p.firstName()), clean(p.lastName()), clean(p.email()), clean(p.phone()), clean(p.city()),
                clean(p.linkedinUrl()), clean(p.githubUrl()), clean(p.websiteUrl()));
        CvDocument.ProfileData pr = doc.profile();
        CvDocument.ProfileData profile = pr == null ? null : new CvDocument.ProfileData(
                pr.language() == null || pr.language().isBlank() ? "fr" : pr.language().trim().toLowerCase(Locale.ROOT),
                clean(pr.headline()), clean(pr.summary()), clean(pr.availability()));
        return new CvDocument(
                doc.schemaVersion() == null ? CvDocument.CURRENT_SCHEMA_VERSION : doc.schemaVersion(),
                person,
                profile,
                map(doc.skillCategories(), c -> new CvDocument.SkillCategoryData(clean(c.name()),
                        cleanStrings(c.skills()), visible(c.visible()))),
                map(doc.languages(), l -> new CvDocument.LanguageData(clean(l.name()), clean(l.level()),
                        upper(l.cefr()), visible(l.visible()))),
                map(doc.experiences(), e -> new CvDocument.ExperienceData(clean(e.jobTitle()), clean(e.company()),
                        clean(e.location()), clean(e.teamName()), e.teamSize(), clean(e.context()),
                        upper(e.contractType()), clean(e.start()), clean(e.end()),
                        map(e.items(), i -> new CvDocument.ItemData(clean(i.text()), visible(i.visible())))
                                .stream().filter(i -> i.text() != null).toList(),
                        visible(e.visible()))),
                map(doc.educations(), ed -> new CvDocument.EducationData(
                        ed.type() == null || ed.type().isBlank() ? "DIPLOMA" : ed.type().trim().toUpperCase(Locale.ROOT),
                        clean(ed.title()), clean(ed.institution()), clean(ed.description()), clean(ed.date()),
                        visible(ed.visible()))));
    }

    /** Liste des erreurs (vide si le document est valide). Le document doit être normalisé. */
    public List<String> validate(CvDocument doc) {
        List<String> errors = new ArrayList<>();
        if (doc == null) {
            errors.add("Le document est vide");
            return errors;
        }
        if (doc.schemaVersion() != CvDocument.CURRENT_SCHEMA_VERSION) {
            errors.add("schemaVersion doit valoir " + CvDocument.CURRENT_SCHEMA_VERSION + " (reçu : " + doc.schemaVersion() + ")");
        }

        if (doc.person() == null) {
            errors.add("Identité (person) manquante");
        } else {
            required(errors, doc.person().firstName(), "Identité : prénom (person.firstName) manquant");
            required(errors, doc.person().lastName(), "Identité : nom (person.lastName) manquant");
            if (doc.person().email() != null && !EMAIL.matcher(doc.person().email()).matches()) {
                errors.add("Identité : email invalide (" + doc.person().email() + ")");
            }
        }

        if (doc.profile() == null) {
            errors.add("Profil (profile) manquant");
        } else {
            required(errors, doc.profile().headline(), "Profil : titre (profile.headline) manquant");
            if (doc.profile().language().length() != 2) {
                errors.add("Profil : langue sur 2 lettres attendue (profile.language, ex. « fr »)");
            }
            checkBold(errors, doc.profile().summary(), "Profil : accroche");
        }

        Set<String> categoryNames = new java.util.HashSet<>();
        for (int i = 0; i < doc.skillCategories().size(); i++) {
            CvDocument.SkillCategoryData c = doc.skillCategories().get(i);
            String where = "Compétences, catégorie " + (i + 1);
            required(errors, c.name(), where + " : nom manquant");
            if (c.name() != null && !categoryNames.add(c.name().toLowerCase(Locale.ROOT))) {
                errors.add(where + " : nom en double (" + c.name() + ")");
            }
            if (c.skills().isEmpty()) {
                errors.add(where + (c.name() != null ? " (" + c.name() + ")" : "") + " : aucune compétence");
            }
        }

        for (int i = 0; i < doc.languages().size(); i++) {
            CvDocument.LanguageData l = doc.languages().get(i);
            String where = "Langue " + (i + 1);
            required(errors, l.name(), where + " : nom manquant");
            required(errors, l.level(), where + (l.name() != null ? " (" + l.name() + ")" : "") + " : niveau (level) manquant");
            if (l.cefr() != null && !CEFR.contains(l.cefr())) {
                errors.add(where + " : niveau CECRL invalide (" + l.cefr() + "), attendu A1 à C2");
            }
        }

        for (int i = 0; i < doc.experiences().size(); i++) {
            CvDocument.ExperienceData e = doc.experiences().get(i);
            String where = "Expérience " + (i + 1) + (e.company() != null ? " (" + e.company() + ")" : "");
            required(errors, e.jobTitle(), where + " : intitulé du poste (jobTitle) manquant");
            required(errors, e.company(), where + " : entreprise (company) manquante");
            if (e.teamSize() != null && e.teamSize() <= 0) {
                errors.add(where + " : taille d'équipe invalide (" + e.teamSize() + ")");
            }
            if (e.contractType() != null && !CONTRACT_TYPES.contains(e.contractType())) {
                errors.add(where + " : type de contrat inconnu (" + e.contractType() + "), attendu CDI, CDD, FREELANCE, CONSULTANT ou INTERNSHIP");
            }
            YearMonth start = yearMonth(errors, e.start(), where + " : date de début");
            if (e.start() == null) {
                errors.add(where + " : date de début (start, AAAA-MM) manquante");
            }
            YearMonth end = yearMonth(errors, e.end(), where + " : date de fin");
            if (start != null && end != null && end.isBefore(start)) {
                errors.add(where + " : la date de fin (" + e.end() + ") précède la date de début (" + e.start() + ")");
            }
            for (int j = 0; j < e.items().size(); j++) {
                checkBold(errors, e.items().get(j).text(), where + ", puce " + (j + 1));
            }
        }

        for (int i = 0; i < doc.educations().size(); i++) {
            CvDocument.EducationData ed = doc.educations().get(i);
            String where = "Formation " + (i + 1);
            required(errors, ed.title(), where + " : intitulé (title) manquant");
            if (!EDUCATION_TYPES.contains(ed.type())) {
                errors.add(where + " : type inconnu (" + ed.type() + "), attendu DIPLOMA, CERTIFICATION ou TRAINING");
            }
            if (ed.date() != null && !YEAR.matcher(ed.date()).matches() && !YEAR_MONTH.matcher(ed.date()).matches()) {
                errors.add(where + " : date invalide (" + ed.date() + "), attendu AAAA ou AAAA-MM");
            }
        }
        return errors;
    }

    // ------------------------------------------------------------------ outils

    private static YearMonth yearMonth(List<String> errors, String value, String label) {
        if (value == null) {
            return null;
        }
        if (!YEAR_MONTH.matcher(value).matches()) {
            errors.add(label + " invalide (" + value + "), attendu AAAA-MM");
            return null;
        }
        try {
            return YearMonth.parse(value);
        } catch (DateTimeParseException ex) {
            errors.add(label + " invalide (" + value + ")");
            return null;
        }
    }

    /** Le gras doit être équilibré : un nombre pair de « ** ». */
    private static void checkBold(List<String> errors, String text, String label) {
        if (text == null) {
            return;
        }
        int count = 0;
        int index = text.indexOf("**");
        while (index >= 0) {
            count++;
            index = text.indexOf("**", index + 2);
        }
        if (count % 2 != 0) {
            errors.add(label + " : marqueur de gras ** non refermé");
        }
    }

    private static void required(List<String> errors, String value, String message) {
        if (value == null) {
            errors.add(message);
        }
    }

    private static <T, R> List<R> map(List<T> list, Function<T, R> mapper) {
        if (list == null) {
            return List.of();
        }
        return list.stream().filter(java.util.Objects::nonNull).map(mapper).toList();
    }

    private static List<String> cleanStrings(List<String> values) {
        return map(values, CvDocumentValidator::clean).stream().filter(java.util.Objects::nonNull).toList();
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim().replaceAll("[ \\t]+", " ");
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String upper(String value) {
        String clean = clean(value);
        return clean == null ? null : clean.toUpperCase(Locale.ROOT);
    }

    private static Boolean visible(Boolean value) {
        return value == null ? Boolean.TRUE : value;
    }
}
