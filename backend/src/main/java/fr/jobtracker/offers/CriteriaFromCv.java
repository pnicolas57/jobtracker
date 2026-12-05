package fr.jobtracker.offers;

import fr.jobtracker.cv.document.CvDocument;
import fr.jobtracker.cv.document.CvDocument.ExperienceData;
import fr.jobtracker.cv.document.CvDocument.SkillCategoryData;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Critères de recherche proposés à partir d'un CV : postes visés (titre + derniers postes),
 * technologies (compétences visibles), années d'expérience. Le reste prend des valeurs par défaut
 * (Île-de-France, CDI, 30 jours) et se complète à la main.
 */
public final class CriteriaFromCv {

    static final int MAX_TITLES = 4;
    static final int RECENT_EXPERIENCES = 3;
    static final int MAX_TECHNOLOGIES = 20;

    /** Catégories de compétences qui ne sont pas des technologies (comparaison sur le nom, sans accents). */
    private static final List<String> NON_TECH_CATEGORIES = List.of(
            "management", "soft", "langue", "methodo", "savoir", "qualite", "personnel", "interet", "loisir");

    private CriteriaFromCv() {
    }

    public static SearchCriteria derive(CvDocument cv, LocalDate today) {
        return new SearchCriteria(
                jobTitles(cv),
                technologies(cv),
                yearsOfExperience(cv, today),
                SearchCriteria.DEFAULT_LOCATION,
                List.of("CDI"),
                null,
                null,
                List.of(),
                List.of(),
                SearchCriteria.DEFAULT_MAX_AGE_DAYS,
                null);
    }

    static List<String> jobTitles(CvDocument cv) {
        Set<String> titles = new LinkedHashSet<>();
        if (cv.profile() != null) {
            addTitle(titles, cv.profile().headline());
        }
        visibleExperiences(cv).stream()
                .limit(RECENT_EXPERIENCES)
                .forEach(e -> addTitle(titles, e.jobTitle()));
        return titles.stream().limit(MAX_TITLES).toList();
    }

    static List<String> technologies(CvDocument cv) {
        if (cv.skillCategories() == null) {
            return List.of();
        }
        Set<String> skills = new LinkedHashSet<>();
        for (SkillCategoryData category : cv.skillCategories()) {
            if (Boolean.FALSE.equals(category.visible()) || isNonTech(category.name()) || category.skills() == null) {
                continue;
            }
            category.skills().stream()
                    .filter(s -> s != null && !s.isBlank())
                    .map(String::trim)
                    .forEach(skills::add);
        }
        return skills.stream().limit(MAX_TECHNOLOGIES).toList();
    }

    /** Années pleines depuis le début de la plus ancienne expérience (visible ou non). */
    static Integer yearsOfExperience(CvDocument cv, LocalDate today) {
        if (cv.experiences() == null) {
            return null;
        }
        return cv.experiences().stream()
                .map(ExperienceData::start)
                .filter(Objects::nonNull)
                .map(CriteriaFromCv::yearMonth)
                .filter(Objects::nonNull)
                .min(YearMonth::compareTo)
                .map(first -> (int) ChronoUnit.YEARS.between(first, YearMonth.from(today)))
                .orElse(null);
    }

    private static List<ExperienceData> visibleExperiences(CvDocument cv) {
        if (cv.experiences() == null) {
            return List.of();
        }
        return cv.experiences().stream().filter(e -> !Boolean.FALSE.equals(e.visible())).toList();
    }

    private static void addTitle(Set<String> titles, String title) {
        if (title == null || title.isBlank()) {
            return;
        }
        String readable = readable(title.trim());
        boolean known = titles.stream().anyMatch(t -> t.equalsIgnoreCase(readable));
        if (!known) {
            titles.add(readable);
        }
    }

    /** « TECH LEAD / EXPERT JAVA » → « Tech Lead / Expert Java » ; un texte en casse mixte est gardé tel quel. */
    static String readable(String title) {
        if (!title.equals(title.toUpperCase(Locale.ROOT))) {
            return title;
        }
        StringBuilder out = new StringBuilder(title.length());
        boolean wordStart = true;
        for (char c : title.toLowerCase(Locale.ROOT).toCharArray()) {
            out.append(wordStart ? Character.toUpperCase(c) : c);
            wordStart = !Character.isLetterOrDigit(c) && c != '\'';
        }
        return out.toString();
    }

    private static boolean isNonTech(String categoryName) {
        String name = DedupKeys.simplify(categoryName);
        return NON_TECH_CATEGORIES.stream().anyMatch(name::contains);
    }

    private static YearMonth yearMonth(String value) {
        try {
            return YearMonth.parse(value);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
