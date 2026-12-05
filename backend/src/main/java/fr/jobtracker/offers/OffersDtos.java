package fr.jobtracker.offers;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Objets échangés par l'API du module Offres. */
public final class OffersDtos {

    private OffersDtos() {
    }

    /** Création ou modification d'une recherche. */
    public record SearchRequest(String name, Long projectId, SearchCriteria criteria) {
    }

    /**
     * @param projectName nom du CV utilisé (null si le projet a été supprimé)
     * @param offerCount  nombre d'offres importées par cette recherche
     */
    public record SearchView(long id, String name, Long projectId, String projectName, SearchCriteria criteria,
                             long offerCount, Instant createdAt, Instant updatedAt) {
    }

    public record OfferView(
            long id, Long searchId, Long mailMessageId, String source, String title, String company, String location,
            String contractType, String remote, Integer salaryMin, Integer salaryMax, String salaryText,
            List<String> technologies, String experienceRequired, String summary, String url, String site,
            LocalDate publishedOn, Integer matchScore, String matchReason, boolean toVerify, String verifyNote,
            OfferStatus status, String priority, String notes, Instant createdAt, Instant updatedAt) {

        static OfferView of(JobOffer o) {
            return new OfferView(o.getId(), o.getSearchId(), o.getMailMessageId(), o.getSource(), o.getTitle(), o.getCompany(),
                    o.getLocation(), o.getContractType(), o.getRemote(), o.getSalaryMin(), o.getSalaryMax(),
                    o.getSalaryText(), o.getTechnologies(), o.getExperienceRequired(), o.getSummary(), o.getUrl(),
                    o.getSite(), o.getPublishedOn(), o.getMatchScore() == null ? null : o.getMatchScore().intValue(),
                    o.getMatchReason(), o.isToVerify(), o.getVerifyNote(), o.getStatus(), o.getPriority(),
                    o.getNotes(), o.getCreatedAt(), o.getUpdatedAt());
        }
    }

    /**
     * Modification d'une offre depuis le tableau. Champ null = inchangé ;
     * priorité ou notes vides = effacées.
     */
    public record OfferPatch(OfferStatus status, String priority, String notes) {
    }

    /** Sort d'une offre du JSON collé. */
    public enum CandidateStatus {
        /** Sera importée */
        NEW,
        /** Déjà en base, ou déjà plus haut dans le même JSON */
        DUPLICATE,
        /** Invalide (voir errors) */
        REJECTED
    }

    /**
     * @param existingOfferId offre déjà en base, pour un doublon (null sinon)
     */
    public record Candidate(int index, CandidateStatus status, String title, String company, String location,
                            String url, LocalDate publishedOn, Integer matchScore, List<String> errors,
                            Long existingOfferId) {
    }

    /**
     * Résultat de « Vérifier » : erreurs globales (texte inexploitable) ou détail offre par offre.
     */
    public record ImportPreview(boolean readable, List<String> errors, int newCount, int duplicateCount,
                                int rejectedCount, List<Candidate> offers) {
    }

    public record ImportResult(int imported, int duplicates, int rejected, List<OfferView> offers) {
    }
}
