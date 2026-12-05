package fr.jobtracker.offers;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Une offre au format d'échange {@code offers.json} (schemaVersion 1), tel que produit par Claude.
 * Même format pour toutes les sources à venir (France Travail, mails d'alerte...).
 *
 * @param publishedOn date de publication, AAAA-MM-JJ (lue en texte pour donner une erreur claire)
 * @param site        site où l'offre a été trouvée (« BNP Paribas carrières », « HelloWork »...)
 * @param matchScore  pertinence par rapport au CV, 0 à 100
 * @param toVerify    true si une information est déduite ou si l'offre est peut-être fermée
 * @param mailRef     identifiant du mail d'alerte d'où vient l'offre (extraction des mails)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record OfferPayload(
        String title,
        String company,
        String location,
        String contractType,
        String remote,
        Integer salaryMin,
        Integer salaryMax,
        String salaryText,
        List<String> technologies,
        String experienceRequired,
        String summary,
        String url,
        String site,
        String publishedOn,
        Integer matchScore,
        String matchReason,
        Boolean toVerify,
        String verifyNote,
        Long mailRef) {
}
