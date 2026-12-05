package fr.jobtracker.offers;

import fr.jobtracker.offers.MailDtos.AccountRequest;
import fr.jobtracker.offers.MailDtos.AccountView;
import fr.jobtracker.offers.MailDtos.FetchResult;
import fr.jobtracker.offers.MailDtos.MailDetail;
import fr.jobtracker.offers.MailDtos.MailPrompt;
import fr.jobtracker.offers.MailDtos.MailView;
import fr.jobtracker.offers.MailDtos.StatusRequest;
import fr.jobtracker.offers.MailFetcher.TestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "Mails d'alerte", description = "Boîtes mail (IMAP), relève des alertes d'emploi, prompt d'extraction")
@RestController
public class MailController {

    private final MailService service;

    public MailController(MailService service) {
        this.service = service;
    }

    @Operation(summary = "La clé de chiffrement des mots de passe (APP_ENCRYPTION_KEY) est-elle définie ?")
    @GetMapping("/api/mail-accounts/status")
    public Map<String, Boolean> status() {
        return Map.of("encryptionConfigured", service.encryptionConfigured());
    }

    @Operation(summary = "Lister les boîtes (sans les mots de passe)")
    @GetMapping("/api/mail-accounts")
    public List<AccountView> accounts() {
        return service.accounts();
    }

    @Operation(summary = "Ajouter une boîte (mot de passe chiffré en base)")
    @PostMapping("/api/mail-accounts")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountView create(@RequestBody AccountRequest request) {
        return service.create(request);
    }

    @Operation(summary = "Modifier une boîte (mot de passe vide = inchangé)")
    @PutMapping("/api/mail-accounts/{id}")
    public AccountView update(@PathVariable long id, @RequestBody AccountRequest request) {
        return service.update(id, request);
    }

    @Operation(summary = "Supprimer une boîte et ses mails relevés (les offres restent)")
    @DeleteMapping("/api/mail-accounts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        service.delete(id);
    }

    @Operation(summary = "Tester la connexion et lister les dossiers (libellés Gmail compris)")
    @PostMapping("/api/mail-accounts/{id}/test")
    public TestResult test(@PathVariable long id) {
        return service.test(id);
    }

    @Operation(summary = "Relever les nouveaux mails des expéditeurs surveillés (lecture seule)")
    @PostMapping("/api/mail-accounts/{id}/fetch")
    public FetchResult fetch(@PathVariable long id) {
        return service.fetch(id);
    }

    @Operation(summary = "Mails relevés (les plus récents d'abord), sans leur texte")
    @GetMapping("/api/mails")
    public List<MailView> mails() {
        return service.mails();
    }

    @Operation(summary = "Un mail avec son texte nettoyé")
    @GetMapping("/api/mails/{id}")
    public MailDetail mail(@PathVariable long id) {
        return service.mail(id);
    }

    @Operation(summary = "Changer le statut d'un mail (PENDING, PROCESSED, IGNORED)")
    @PatchMapping("/api/mails/{id}")
    public MailView setStatus(@PathVariable long id, @RequestBody StatusRequest request) {
        return service.setStatus(id, request.status());
    }

    @Operation(summary = "Prompt d'extraction des offres : CV + mails à traiter (50 au plus)")
    @GetMapping("/api/mails/prompt")
    public MailPrompt prompt(@RequestParam long projectId, @RequestParam(required = false) Integer limit) {
        return service.prompt(projectId, limit);
    }
}
