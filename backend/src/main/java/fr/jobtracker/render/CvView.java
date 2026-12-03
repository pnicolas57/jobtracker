package fr.jobtracker.render;

import java.util.List;

/**
 * Données exposées aux templates de CV, sous le nom de variable {@code cv}.
 * <p>
 * C'est le <b>contrat de template</b> : un template ne connaît que ces champs, jamais les entités JPA.
 * Les champs suffixés {@code Html} contiennent du HTML déjà échappé (gras converti en &lt;strong&gt;)
 * et s'affichent avec {@code th:utext} ; tous les autres avec {@code th:text}.
 *
 * @param firstName       prénom
 * @param lastName        nom
 * @param fullName        prénom + nom
 * @param email           email (peut être null)
 * @param phone           téléphone (peut être null)
 * @param city            ville (peut être null)
 * @param availability    disponibilité, ex. "Disponible immédiatement" (peut être null)
 * @param photoDataUri    photo encodée "data:image/jpeg;base64,..." (null si pas de photo)
 * @param headline        titre, ex. "TECH LEAD / EXPERT JAVA SENIOR"
 * @param summaryHtml     accroche (HTML)
 * @param skillCategories catégories de compétences, dans l'ordre
 * @param languages       langues parlées, dans l'ordre
 * @param experiences     expériences, dans l'ordre
 * @param educations      formations et certifications, dans l'ordre
 */
public record CvView(
        String firstName,
        String lastName,
        String fullName,
        String email,
        String phone,
        String city,
        String availability,
        String photoDataUri,
        String headline,
        String summaryHtml,
        List<SkillCategoryView> skillCategories,
        List<LanguageView> languages,
        List<ExperienceView> experiences,
        List<EducationView> educations) {

    /** @param name nom de la catégorie ; @param skills compétences */
    public record SkillCategoryView(String name, List<String> skills) {
    }

    /**
     * @param name  "Anglais"
     * @param level "courant"
     * @param label "Anglais (courant)"
     */
    public record LanguageView(String name, String level, String label) {
    }

    /**
     * @param startLabel "10/2020"
     * @param endLabel   "06/2025" ou "Aujourd'hui"
     * @param jobTitle   "TECH LEAD JAVA"
     * @param company    "SOCIÉTÉ GÉNÉRALE"
     * @param location   "Val de Fontenay"
     * @param teamName   "Équipe Services Banque en Ligne"
     * @param teamSize   12 (peut être null)
     * @param context    "Banque de détail" (peut être null)
     * @param subtitle   ligne complète "Val de Fontenay - Équipe ... (12 personnes) – Banque de détail"
     * @param itemsHtml  puces (HTML)
     */
    public record ExperienceView(
            String startLabel,
            String endLabel,
            String jobTitle,
            String company,
            String location,
            String teamName,
            Integer teamSize,
            String context,
            String subtitle,
            List<String> itemsHtml) {
    }

    /**
     * @param dateLabel   "2005"
     * @param title       "DIPLÔME D'INGÉNIEUR"
     * @param institution "ISEN LILLE" (peut être null)
     * @param description "Institut Supérieur de l'Électronique et du Numérique (Bac+5)" (peut être null)
     * @param type        DIPLOMA, CERTIFICATION ou TRAINING
     */
    public record EducationView(String dateLabel, String title, String institution, String description, String type) {
    }
}
