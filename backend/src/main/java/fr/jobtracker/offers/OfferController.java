package fr.jobtracker.offers;

import fr.jobtracker.offers.OffersDtos.ImportPreview;
import fr.jobtracker.offers.OffersDtos.ImportResult;
import fr.jobtracker.offers.OffersDtos.OfferPatch;
import fr.jobtracker.offers.OffersDtos.OfferView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Le JSON d'offres est reçu en texte brut (text/plain) : il peut contenir les ``` ajoutés par l'IA.
 */
@Tag(name = "Offres", description = "Offres d'emploi : import du JSON de Claude, liste, suivi")
@RestController
@RequestMapping("/api/offers")
public class OfferController {

    private final OfferService service;

    public OfferController(OfferService service) {
        this.service = service;
    }

    @Operation(summary = "Toutes les offres (les plus récemment importées d'abord)")
    @GetMapping
    public List<OfferView> list() {
        return service.list();
    }

    @Operation(summary = "Analyse le JSON collé, offre par offre, sans rien enregistrer")
    @PostMapping(path = "/import/validate", consumes = MediaType.TEXT_PLAIN_VALUE)
    public ImportPreview validate(@RequestParam(required = false) Long searchId,
                                  @RequestParam(required = false) List<Long> mailIds,
                                  @RequestBody String raw) {
        return service.preview(searchId, mailIds == null ? List.of() : mailIds, raw);
    }

    @Operation(summary = "Importe les nouvelles offres du JSON (doublons et offres invalides ignorés) ; "
            + "mailIds = mails du prompt d'extraction, marqués « traités »")
    @PostMapping(path = "/import", consumes = MediaType.TEXT_PLAIN_VALUE)
    public ImportResult importOffers(@RequestParam(required = false) Long searchId,
                                     @RequestParam(required = false) List<Long> mailIds,
                                     @RequestBody String raw) {
        return service.importOffers(searchId, mailIds == null ? List.of() : mailIds, raw);
    }

    @Operation(summary = "Modifier le statut, la priorité (A, B, C ou vide) ou les notes")
    @PatchMapping("/{id}")
    public OfferView patch(@PathVariable long id, @RequestBody OfferPatch patch) {
        return service.patch(id, patch);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        service.delete(id);
    }
}
