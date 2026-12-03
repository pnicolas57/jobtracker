package fr.jobtracker.importer;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Le JSON est reçu en texte brut (text/plain) : il peut contenir les ``` ajoutés par l'IA.
 */
@RestController
@Tag(name = "Import (IA manuelle)")
public class ImportController {

    private final ImportService imports;

    public ImportController(ImportService imports) {
        this.imports = imports;
    }

    @GetMapping(path = "/api/import/prompt", produces = MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8")
    @Operation(summary = "Prompt à donner à l'IA avec le PDF du CV")
    public String prompt() {
        return imports.prompt();
    }

    @PostMapping(path = "/api/import/validate", consumes = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Valide le JSON produit par l'IA, sans l'enregistrer")
    public ImportService.ValidationResult validate(@RequestBody String raw) {
        return imports.validate(raw);
    }

    @PostMapping(path = "/api/projects/{projectId}/import", consumes = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Importe le JSON dans le projet (remplace le contenu, crée une version)")
    public ImportService.ImportResult importInto(@PathVariable long projectId, @RequestBody String raw) {
        return imports.importInto(projectId, raw);
    }
}
