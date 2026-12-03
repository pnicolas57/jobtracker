package fr.jobtracker.version;

import fr.jobtracker.cv.CvContentService;
import fr.jobtracker.cv.document.CvDocument;
import fr.jobtracker.project.ProjectService;
import fr.jobtracker.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Versions de contenu : instantanés du contenu courant, consultation, restauration, suppression.
 */
@Service
public class VersionService {

    private static final DateTimeFormatter LABEL_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private final CvVersionRepository versions;
    private final CvContentService content;
    private final ProjectService projects;
    private final JsonMapper json;

    public VersionService(CvVersionRepository versions, CvContentService content, ProjectService projects,
                          JsonMapper json) {
        this.versions = versions;
        this.content = content;
        this.projects = projects;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public List<VersionSummary> list(long projectId) {
        projects.require(projectId);
        return versions.summaries(projectId);
    }

    /** Fige le contenu courant (et la photo) sous un libellé. */
    @Transactional
    public VersionSummary snapshot(long projectId, String label) {
        CvDocument document = content.get(projectId);
        CvContentService.Photo photo = content.photo(projectId).orElse(null);
        String cleanLabel = label == null || label.isBlank()
                ? "Version du " + ZonedDateTime.now(PARIS).format(LABEL_DATE)
                : label.trim();
        if (cleanLabel.length() > 150) {
            throw new IllegalArgumentException("Le libellé ne doit pas dépasser 150 caractères");
        }
        CvVersion version = versions.save(new CvVersion(projectId, cleanLabel, json.writeValueAsString(document),
                photo == null ? null : photo.content(), photo == null ? null : photo.contentType()));
        projects.touch(projectId);
        return toSummary(version);
    }

    @Transactional(readOnly = true)
    public CvDocument content(long projectId, long versionId) {
        return json.readValue(require(projectId, versionId).getContent(), CvDocument.class);
    }

    @Transactional
    public VersionSummary rename(long projectId, long versionId, String label) {
        if (label == null || label.isBlank()) {
            throw new IllegalArgumentException("Le libellé est obligatoire");
        }
        CvVersion version = require(projectId, versionId);
        version.setLabel(label.trim());
        return toSummary(version);
    }

    /**
     * Remet la version en contenu courant (photo comprise si la version en avait une).
     * Le contenu courant est d'abord sauvegardé automatiquement s'il existe, pour ne rien perdre.
     */
    @Transactional
    public CvDocument restore(long projectId, long versionId) {
        CvVersion version = require(projectId, versionId);
        String label = version.getLabel();
        CvDocument document = json.readValue(version.getContent(), CvDocument.class);
        byte[] photo = version.getPhoto();
        String photoType = version.getPhotoContentType();
        if (content.find(projectId).isPresent()) {
            snapshot(projectId, "Avant restauration de « " + abbreviate(label, 100) + " »");
        }
        CvDocument restored = content.replace(projectId, document);
        if (photo != null) {
            content.setPhoto(projectId, photo, photoType);
        }
        return restored;
    }

    @Transactional
    public void delete(long projectId, long versionId) {
        versions.delete(require(projectId, versionId));
    }

    private CvVersion require(long projectId, long versionId) {
        return versions.findByIdAndProjectId(versionId, projectId)
                .orElseThrow(() -> new NotFoundException("Version introuvable : " + versionId));
    }

    private static VersionSummary toSummary(CvVersion v) {
        return new VersionSummary(v.getId(), v.getLabel(), v.getCreatedAt(), v.getPhotoContentType() != null);
    }

    private static String abbreviate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }
}
