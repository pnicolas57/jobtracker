package fr.jobtracker.project;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "Projets", description = "Projets de CV")
@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService service;

    public ProjectController(ProjectService service) {
        this.service = service;
    }

    @Operation(summary = "Lister les projets (les plus récemment modifiés d'abord)")
    @GetMapping
    public List<ProjectSummary> list() {
        return service.list();
    }

    @Operation(summary = "Créer un projet")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectSummary create(@RequestBody NameRequest request) {
        return service.create(request.name());
    }

    @GetMapping("/{id}")
    public ProjectSummary get(@PathVariable long id) {
        return service.get(id);
    }

    @Operation(summary = "Renommer un projet")
    @PatchMapping("/{id}")
    public ProjectSummary rename(@PathVariable long id, @RequestBody NameRequest request) {
        return service.rename(id, request.name());
    }

    @Operation(summary = "Supprimer un projet, son contenu et ses versions")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        service.delete(id);
    }

    @Operation(summary = "Déposer le PDF source (conservé pour mémoire)")
    @PutMapping(value = "/{id}/source-pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void uploadSourcePdf(@PathVariable long id, @RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("Fichier vide");
        }
        service.setSourcePdf(id, file.getOriginalFilename(), file.getBytes());
    }

    @Operation(summary = "Télécharger le PDF source")
    @GetMapping("/{id}/source-pdf")
    public ResponseEntity<byte[]> downloadSourcePdf(@PathVariable long id) {
        ProjectService.SourcePdf pdf = service.getSourcePdf(id);
        String filename = pdf.filename() != null ? pdf.filename() : "cv-source.pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString())
                .body(pdf.content());
    }

    public record NameRequest(String name) {
    }
}
