package fr.jobtracker.version;

import fr.jobtracker.cv.document.CvDocument;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/projects/{projectId}/versions")
@Tag(name = "Versions")
public class VersionController {

    private final VersionService versions;

    public VersionController(VersionService versions) {
        this.versions = versions;
    }

    @GetMapping
    @Operation(summary = "Versions du projet, de la plus récente à la plus ancienne")
    public List<VersionSummary> list(@PathVariable long projectId) {
        return versions.list(projectId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Fige le contenu courant dans une nouvelle version")
    public VersionSummary create(@PathVariable long projectId, @RequestBody(required = false) LabelRequest request) {
        return versions.snapshot(projectId, request == null ? null : request.label());
    }

    @GetMapping("/{versionId}")
    @Operation(summary = "Contenu d'une version (format cv.json)")
    public CvDocument get(@PathVariable long projectId, @PathVariable long versionId) {
        return versions.content(projectId, versionId);
    }

    @PatchMapping("/{versionId}")
    @Operation(summary = "Renomme une version")
    public VersionSummary rename(@PathVariable long projectId, @PathVariable long versionId,
                                 @RequestBody LabelRequest request) {
        return versions.rename(projectId, versionId, request.label());
    }

    @PostMapping("/{versionId}/restore")
    @Operation(summary = "Restaure une version (le contenu courant est sauvegardé avant)")
    public CvDocument restore(@PathVariable long projectId, @PathVariable long versionId) {
        return versions.restore(projectId, versionId);
    }

    @DeleteMapping("/{versionId}")
    @Operation(summary = "Supprime une version")
    public ResponseEntity<Void> delete(@PathVariable long projectId, @PathVariable long versionId) {
        versions.delete(projectId, versionId);
        return ResponseEntity.noContent().build();
    }

    public record LabelRequest(String label) {
    }
}
