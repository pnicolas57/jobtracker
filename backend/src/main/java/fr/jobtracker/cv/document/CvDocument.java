package fr.jobtracker.cv.document;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Format d'échange {@code cv.json} (schemaVersion 1) : import (IA manuelle), export, versions, éditeur.
 * <p>
 * Conventions :
 * <ul>
 *   <li>texte riche : Markdown minimal, uniquement le gras {@code **...**} ;</li>
 *   <li>dates d'expérience : {@code AAAA-MM} ; {@code end} null = poste actuel ;</li>
 *   <li>date de formation : {@code AAAA} ou {@code AAAA-MM} ;</li>
 *   <li>{@code visible} : false = conservé mais non affiché dans le CV (absent = true).</li>
 * </ul>
 * La photo n'est pas dans le JSON : elle est gérée à part (PUT /api/projects/{id}/photo).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CvDocument(
        Integer schemaVersion,
        PersonData person,
        ProfileData profile,
        List<SkillCategoryData> skillCategories,
        List<LanguageData> languages,
        List<ExperienceData> experiences,
        List<EducationData> educations) {

    public static final int CURRENT_SCHEMA_VERSION = 1;

    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PersonData(
            String firstName,
            String lastName,
            String email,
            String phone,
            String city,
            String linkedinUrl,
            String githubUrl,
            String websiteUrl) {
    }

    /**
     * @param language     code ISO 639-1 (« fr »)
     * @param headline     titre (« DÉVELOPPEUR JAVA SENIOR »)
     * @param summary      accroche, Markdown **gras**
     * @param availability « Disponible immédiatement »
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ProfileData(String language, String headline, String summary, String availability) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record SkillCategoryData(String name, List<String> skills, Boolean visible) {
    }

    /**
     * @param name  « Anglais »
     * @param level « courant »
     * @param cefr  A1 à C2 (optionnel)
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LanguageData(String name, String level, String cefr, Boolean visible) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ExperienceData(
            String jobTitle,
            String company,
            String location,
            String teamName,
            Integer teamSize,
            String context,
            String contractType,
            String start,
            String end,
            List<ItemData> items,
            Boolean visible) {
    }

    /** Puce de réalisation (Markdown **gras**). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ItemData(String text, Boolean visible) {
    }

    /**
     * @param type        DIPLOMA, CERTIFICATION ou TRAINING
     * @param date        date d'obtention : AAAA ou AAAA-MM
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record EducationData(
            String type,
            String title,
            String institution,
            String description,
            String date,
            Boolean visible) {
    }
}
