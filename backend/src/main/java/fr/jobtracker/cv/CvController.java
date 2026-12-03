package fr.jobtracker.cv;

import fr.jobtracker.cv.document.CvDocument;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/projects/{projectId}")
@Tag(name = "Contenu du CV")
public class CvController {

    private final CvContentService content;

    public CvController(CvContentService content) {
        this.content = content;
    }

    @GetMapping("/cv")
    @Operation(summary = "Contenu courant (format cv.json) ; 204 si le projet est vide")
    public ResponseEntity<CvDocument> get(@PathVariable long projectId) {
        return content.find(projectId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/cv")
    @Operation(summary = "Remplace le contenu courant (validé ; 422 avec la liste des erreurs sinon)")
    public CvDocument replace(@PathVariable long projectId, @RequestBody CvDocument document) {
        return content.replace(projectId, document);
    }

    @GetMapping("/cv/export")
    @Operation(summary = "Télécharge le contenu courant en cv.json")
    public ResponseEntity<CvDocument> export(@PathVariable long projectId) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("cv-projet-" + projectId + ".json", StandardCharsets.UTF_8).build().toString())
                .body(content.get(projectId));
    }

    @GetMapping("/photo")
    @Operation(summary = "Photo du projet (404 si aucune)")
    public ResponseEntity<byte[]> photo(@PathVariable long projectId) {
        return content.photo(projectId)
                .map(p -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(p.contentType()))
                        .cacheControl(CacheControl.noCache())
                        .body(p.content()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping(path = "/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Ajoute ou remplace la photo (JPEG, PNG ou WebP, 5 Mo max.)")
    public ResponseEntity<Void> setPhoto(@PathVariable long projectId, @RequestParam("file") MultipartFile file)
            throws IOException {
        content.setPhoto(projectId, file.getBytes(), file.getContentType());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/photo")
    @Operation(summary = "Supprime la photo")
    public ResponseEntity<Void> deletePhoto(@PathVariable long projectId) {
        content.deletePhoto(projectId);
        return ResponseEntity.noContent().build();
    }
}
