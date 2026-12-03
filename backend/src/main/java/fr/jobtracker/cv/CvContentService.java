package fr.jobtracker.cv;

import fr.jobtracker.cv.document.CvDocument;
import fr.jobtracker.cv.document.CvDocumentValidator;
import fr.jobtracker.cv.domain.Person;
import fr.jobtracker.project.ProjectService;
import fr.jobtracker.web.ConflictException;
import fr.jobtracker.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.Set;

/**
 * Contenu courant d'un projet : lecture et remplacement complet à partir d'un {@link CvDocument}.
 * La photo est conservée lors d'un remplacement.
 */
@Service
public class CvContentService {

    private static final Set<String> PHOTO_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final int MAX_PHOTO_BYTES = 5 * 1024 * 1024;

    private final PersonRepository persons;
    private final CvMapper mapper;
    private final CvDocumentValidator validator;
    private final ProjectService projects;

    public CvContentService(PersonRepository persons, CvMapper mapper, CvDocumentValidator validator,
                            ProjectService projects) {
        this.persons = persons;
        this.mapper = mapper;
        this.validator = validator;
        this.projects = projects;
    }

    /** Contenu courant, ou vide si rien n'a encore été importé. */
    @Transactional(readOnly = true)
    public Optional<CvDocument> find(long projectId) {
        projects.require(projectId);
        return persons.findByProjectId(projectId).map(mapper::toDocument);
    }

    @Transactional(readOnly = true)
    public CvDocument get(long projectId) {
        return find(projectId).orElseThrow(() ->
                new NotFoundException("Ce projet n'a pas encore de contenu : importez un cv.json"));
    }

    /** Remplace tout le contenu (validation incluse) et renvoie le document normalisé. */
    @Transactional
    public CvDocument replace(long projectId, CvDocument document) {
        projects.require(projectId);
        CvDocument normalized = validator.validateOrThrow(document);
        Photo photo = persons.findByProjectId(projectId)
                .filter(p -> p.getPhoto() != null)
                .map(p -> new Photo(p.getPhoto(), p.getPhotoContentType()))
                .orElse(null);
        persons.deleteByProjectIdNative(projectId);

        Person person = mapper.toEntity(normalized, projectId);
        if (photo != null) {
            person.setPhoto(photo.content());
            person.setPhotoContentType(photo.contentType());
        }
        persons.save(person);
        projects.touch(projectId);
        return normalized;
    }

    @Transactional(readOnly = true)
    public Optional<Photo> photo(long projectId) {
        projects.require(projectId);
        return persons.findByProjectId(projectId)
                .filter(p -> p.getPhoto() != null)
                .map(p -> new Photo(p.getPhoto(), p.getPhotoContentType()));
    }

    @Transactional
    public void setPhoto(long projectId, byte[] content, String contentType) {
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("Fichier photo vide");
        }
        if (content.length > MAX_PHOTO_BYTES) {
            throw new IllegalArgumentException("Photo trop lourde (5 Mo maximum)");
        }
        if (contentType == null || !PHOTO_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("Format de photo non supporté : JPEG, PNG ou WebP attendu");
        }
        Person person = requirePerson(projectId);
        person.setPhoto(content);
        person.setPhotoContentType(contentType);
        projects.touch(projectId);
    }

    @Transactional
    public void deletePhoto(long projectId) {
        Person person = requirePerson(projectId);
        person.setPhoto(null);
        person.setPhotoContentType(null);
        projects.touch(projectId);
    }

    private Person requirePerson(long projectId) {
        projects.require(projectId);
        return persons.findByProjectId(projectId).orElseThrow(() ->
                new ConflictException("Importez d'abord le contenu du CV avant d'ajouter une photo"));
    }

    public record Photo(byte[] content, String contentType) {
    }
}
