package fr.jobtracker.render;

import fr.jobtracker.cv.document.CvDocument;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

@RestController
@Tag(name = "Templates et génération")
public class RenderController {

    private final RenderService render;
    private final TemplateRegistry templates;

    public RenderController(RenderService render, TemplateRegistry templates) {
        this.render = render;
        this.templates = templates;
    }

    @GetMapping("/api/templates")
    @Operation(summary = "Templates disponibles, groupe par groupe (le template d'origine en premier)")
    public List<TemplateRegistry.TemplateInfo> templates() {
        return templates.list();
    }

    @GetMapping("/api/templates/groups")
    @Operation(summary = "Modèles rangés par groupe (arbre), dans l'ordre d'affichage")
    public List<TemplateRegistry.TemplateGroup> templateGroups() {
        return templates.groups();
    }

    @GetMapping("/api/templates/{name}/{file}")
    @Operation(summary = "Ressource d'un template (CSS, police) pour l'aperçu")
    public ResponseEntity<byte[]> asset(@PathVariable String name, @PathVariable String file) {
        return templates.asset(name, file)
                .map(bytes -> ResponseEntity.ok()
                        .contentType(MediaTypeFactory.getMediaType(file).orElse(MediaType.APPLICATION_OCTET_STREAM))
                        .cacheControl(CacheControl.maxAge(Duration.ofHours(1)))
                        .body(bytes))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/api/pdf/status")
    @Operation(summary = "Gotenberg est-il joignable ? (sinon l'interface propose l'impression du navigateur)")
    public PdfStatus pdfStatus() {
        return new PdfStatus(render.pdfAvailable());
    }

    @PostMapping(path = "/api/projects/{projectId}/render/{template}/html", produces = MediaType.TEXT_HTML_VALUE)
    @Operation(summary = "HTML du CV pour l'aperçu ; corps optionnel = brouillon non enregistré")
    public ResponseEntity<String> html(@PathVariable long projectId, @PathVariable String template,
                                       @RequestBody(required = false) CvDocument draft) {
        return ResponseEntity.ok()
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .cacheControl(CacheControl.noStore())
                .body(render.html(projectId, template, draft));
    }

    @PostMapping(path = "/api/projects/{projectId}/render/{template}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "PDF (une ou deux pages A4) via Gotenberg ; corps optionnel = brouillon non enregistré (503 si indisponible)")
    public ResponseEntity<byte[]> pdf(@PathVariable long projectId, @PathVariable String template,
                                      @RequestBody(required = false) CvDocument draft) {
        RenderService.Generated generated = render.pdf(projectId, template, draft);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(generated.filename(), StandardCharsets.UTF_8).build().toString())
                .body(generated.content());
    }

    public record PdfStatus(boolean available) {
    }
}
