package fr.jobtracker.offers;

import fr.jobtracker.offers.OfferParser.Outcome;
import fr.jobtracker.offers.OfferParser.ParsedOffer;
import fr.jobtracker.offers.OffersDtos.Candidate;
import fr.jobtracker.offers.OffersDtos.CandidateStatus;
import fr.jobtracker.offers.OffersDtos.ImportPreview;
import fr.jobtracker.offers.OffersDtos.ImportResult;
import fr.jobtracker.offers.OffersDtos.OfferPatch;
import fr.jobtracker.offers.OffersDtos.OfferView;
import fr.jobtracker.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Offres : import du JSON collé (vérification, dédoublonnage), liste, suivi (statut, priorité, notes).
 */
@Service
public class OfferService {

    private static final Set<String> PRIORITIES = Set.of("A", "B", "C");

    private final JobOfferRepository offers;
    private final SearchService searches;
    private final MailService mails;
    private final OfferParser parser;

    public OfferService(JobOfferRepository offers, SearchService searches, MailService mails, OfferParser parser) {
        this.offers = offers;
        this.searches = searches;
        this.mails = mails;
        this.parser = parser;
    }

    @Transactional(readOnly = true)
    public List<OfferView> list() {
        return offers.findAllByOrderByCreatedAtDesc().stream().map(OfferView::of).toList();
    }

    /** « Vérifier » : analyse le JSON collé et dit, offre par offre, ce que fera l'import. Rien n'est enregistré. */
    @Transactional(readOnly = true)
    public ImportPreview preview(Long searchId, String raw) {
        return preview(searchId, List.of(), raw);
    }

    /**
     * @param mailIds mails d'alerte du prompt d'extraction (vide pour une recherche web)
     */
    @Transactional(readOnly = true)
    public ImportPreview preview(Long searchId, List<Long> mailIds, String raw) {
        checkOrigin(searchId, mailIds);
        Outcome outcome = parser.parse(raw, SearchService.today());
        if (!outcome.readable()) {
            return new ImportPreview(false, outcome.errors(), 0, 0, 0, List.of());
        }
        Map<String, Long> existing = existingIds(outcome.offers());
        List<Candidate> candidates = outcome.offers().stream().map(p -> candidate(p, existing)).toList();
        return new ImportPreview(true, List.of(),
                count(candidates, CandidateStatus.NEW),
                count(candidates, CandidateStatus.DUPLICATE),
                count(candidates, CandidateStatus.REJECTED),
                candidates);
    }

    /** Importe les nouvelles offres valides du JSON (statut « Repérée ») ; doublons et offres rejetées ignorés. */
    @Transactional
    public ImportResult importOffers(Long searchId, String raw) {
        return importOffers(searchId, List.of(), raw);
    }

    /**
     * Importe les offres ; pour une extraction de mails, chaque offre est rattachée à son mail
     * (« mailRef ») et tous les mails du prompt passent à « traité ».
     */
    @Transactional
    public ImportResult importOffers(Long searchId, List<Long> mailIds, String raw) {
        Set<Long> mailSet = checkOrigin(searchId, mailIds);
        Outcome outcome = parser.parse(raw, SearchService.today());
        if (!outcome.readable()) {
            throw new IllegalArgumentException(String.join(" ; ", outcome.errors()));
        }
        Map<String, Long> existing = existingIds(outcome.offers());
        List<JobOffer> toSave = new ArrayList<>();
        int duplicates = 0;
        int rejected = 0;
        for (ParsedOffer parsed : outcome.offers()) {
            if (!parsed.valid()) {
                rejected++;
            } else if (parsed.duplicateInBatch() || existing.containsKey(parsed.dedupKey())) {
                duplicates++;
            } else {
                toSave.add(toEntity(parsed, searchId, mailSet));
            }
        }
        List<OfferView> saved = offers.saveAll(toSave).stream().map(OfferView::of).toList();
        if (!mailSet.isEmpty()) {
            mails.markProcessed(mailSet);
        }
        return new ImportResult(saved.size(), duplicates, rejected, saved);
    }

    @Transactional
    public OfferView patch(long id, OfferPatch patch) {
        JobOffer offer = require(id);
        if (patch == null) {
            throw new IllegalArgumentException("Requête vide");
        }
        if (patch.status() != null) {
            offer.setStatus(patch.status());
        }
        if (patch.priority() != null) {
            String priority = patch.priority().trim().toUpperCase();
            if (priority.isEmpty()) {
                offer.setPriority(null);
            } else if (PRIORITIES.contains(priority)) {
                offer.setPriority(priority);
            } else {
                throw new IllegalArgumentException("Priorité inconnue : A, B ou C attendu");
            }
        }
        if (patch.notes() != null) {
            offer.setNotes(SearchCriteria.blankToNull(patch.notes()));
        }
        return OfferView.of(offers.saveAndFlush(offer));
    }

    @Transactional
    public void delete(long id) {
        offers.delete(require(id));
    }

    private JobOffer require(long id) {
        return offers.findById(id).orElseThrow(() -> new NotFoundException("Offre introuvable : " + id));
    }

    /** Vérifie la recherche et les mails d'origine ; renvoie les identifiants des mails. */
    private Set<Long> checkOrigin(Long searchId, List<Long> mailIds) {
        if (searchId != null) {
            searches.require(searchId);
        }
        if (mailIds == null || mailIds.isEmpty()) {
            return Set.of();
        }
        return mails.requireMails(mailIds);
    }

    private Map<String, Long> existingIds(List<ParsedOffer> parsed) {
        Set<String> keys = parsed.stream().map(ParsedOffer::dedupKey).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (keys.isEmpty()) {
            return Map.of();
        }
        return offers.findByDedupKeyIn(keys).stream()
                .collect(Collectors.toMap(JobOffer::getDedupKey, JobOffer::getId, (a, b) -> a));
    }

    private static Candidate candidate(ParsedOffer p, Map<String, Long> existing) {
        OfferPayload o = p.offer();
        CandidateStatus status;
        List<String> messages = p.errors();
        Long existingId = null;
        if (!p.valid()) {
            status = CandidateStatus.REJECTED;
        } else if (existing.containsKey(p.dedupKey())) {
            status = CandidateStatus.DUPLICATE;
            existingId = existing.get(p.dedupKey());
            messages = List.of("Déjà dans vos offres");
        } else if (p.duplicateInBatch()) {
            status = CandidateStatus.DUPLICATE;
            messages = List.of("Déjà présente plus haut dans ce JSON");
        } else {
            status = CandidateStatus.NEW;
        }
        return new Candidate(p.index(), status,
                o == null ? null : o.title(), o == null ? null : o.company(), o == null ? null : o.location(),
                o == null ? null : o.url(), p.publishedOn(), o == null ? null : o.matchScore(), messages, existingId);
    }

    private static int count(List<Candidate> candidates, CandidateStatus status) {
        return (int) candidates.stream().filter(c -> c.status() == status).count();
    }

    private static JobOffer toEntity(ParsedOffer parsed, Long searchId, Set<Long> mailIds) {
        OfferPayload o = parsed.offer();
        boolean fromMail = !mailIds.isEmpty();
        JobOffer offer = new JobOffer(fromMail ? JobOffer.SOURCE_MAIL_ALERT : JobOffer.SOURCE_CLAUDE_SEARCH,
                o.title(), parsed.dedupKey());
        offer.setSearchId(searchId);
        if (fromMail && o.mailRef() != null && mailIds.contains(o.mailRef())) {
            offer.setMailMessageId(o.mailRef());
        }
        offer.setCompany(o.company());
        offer.setLocation(o.location());
        offer.setContractType(o.contractType());
        offer.setRemote(o.remote());
        offer.setSalaryMin(o.salaryMin());
        offer.setSalaryMax(o.salaryMax());
        offer.setSalaryText(o.salaryText());
        offer.setTechnologies(o.technologies());
        offer.setExperienceRequired(o.experienceRequired());
        offer.setSummary(o.summary());
        offer.setUrl(o.url());
        offer.setSite(o.site());
        offer.setPublishedOn(parsed.publishedOn());
        offer.setMatchScore(o.matchScore() == null ? null : o.matchScore().shortValue());
        offer.setMatchReason(o.matchReason());
        offer.setToVerify(Boolean.TRUE.equals(o.toVerify()));
        offer.setVerifyNote(o.verifyNote());
        offer.setRaw(parsed.raw());
        return offer;
    }
}
