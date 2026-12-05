package fr.jobtracker.offers;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * Critères d'une recherche d'offres (stockés en JSONB dans job_search.criteria).
 * Pré-remplis à partir d'un CV ({@link CriteriaFromCv}), puis complétés par l'utilisateur.
 *
 * @param jobTitles         postes visés
 * @param technologies      technologies à mettre en avant
 * @param yearsOfExperience années d'expérience
 * @param location          zone géographique (« Île-de-France »)
 * @param contractTypes     CDI, CDD, FREELANCE...
 * @param remote            souhait de télétravail, texte libre
 * @param minSalary         salaire annuel brut minimum, en euros
 * @param preferredSectors  secteurs à privilégier
 * @param excludedSectors   secteurs à éviter
 * @param maxAgeDays        ancienneté maximale des offres, en jours
 * @param notes             consignes libres ajoutées au prompt
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SearchCriteria(
        List<String> jobTitles,
        List<String> technologies,
        Integer yearsOfExperience,
        String location,
        List<String> contractTypes,
        String remote,
        Integer minSalary,
        List<String> preferredSectors,
        List<String> excludedSectors,
        Integer maxAgeDays,
        String notes) {

    public static final int DEFAULT_MAX_AGE_DAYS = 30;
    public static final String DEFAULT_LOCATION = "Île-de-France";

    /** Listes jamais nulles, textes nettoyés, valeurs par défaut, bornes vérifiées. */
    public SearchCriteria normalized() {
        int maxAge = maxAgeDays == null ? DEFAULT_MAX_AGE_DAYS : maxAgeDays;
        if (maxAge < 1 || maxAge > 365) {
            throw new IllegalArgumentException("L'ancienneté maximale des offres doit être comprise entre 1 et 365 jours");
        }
        if (minSalary != null && minSalary < 0) {
            throw new IllegalArgumentException("Le salaire minimum ne peut pas être négatif");
        }
        if (yearsOfExperience != null && (yearsOfExperience < 0 || yearsOfExperience > 60)) {
            throw new IllegalArgumentException("Nombre d'années d'expérience invalide");
        }
        return new SearchCriteria(
                clean(jobTitles),
                clean(technologies),
                yearsOfExperience,
                blankToNull(location),
                clean(contractTypes).stream().map(String::toUpperCase).toList(),
                blankToNull(remote),
                minSalary,
                clean(preferredSectors),
                clean(excludedSectors),
                maxAge,
                blankToNull(notes));
    }

    static List<String> clean(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .filter(v -> v != null && !v.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
