package fr.jobtracker.project;

import fr.jobtracker.cv.domain.Person;
import fr.jobtracker.cv.PersonRepository;
import fr.jobtracker.version.CvVersionRepository;
import fr.jobtracker.web.ConflictException;
import fr.jobtracker.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Gestion des projets de CV (création, renommage, suppression, PDF source).
 */
@Service
public class ProjectService {

    private final CvProjectRepository projects;
    private final PersonRepository persons;
    private final CvVersionRepository versions;

    public ProjectService(CvProjectRepository projects, PersonRepository persons, CvVersionRepository versions) {
        this.projects = projects;
        this.persons = persons;
        this.versions = versions;
    }

    @Transactional(readOnly = true)
    public List<ProjectSummary> list() {
        return projects.findAllByOrderByUpdatedAtDesc().stream().map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public ProjectSummary get(long id) {
        return summary(require(id));
    }

    @Transactional
    public ProjectSummary create(String name) {
        String clean = cleanName(name);
        if (projects.existsByNameIgnoreCase(clean)) {
            throw new ConflictException("Un projet porte déjà ce nom : " + clean);
        }
        return summary(projects.save(new CvProject(clean)));
    }

    @Transactional
    public ProjectSummary rename(long id, String name) {
        CvProject project = require(id);
        String clean = cleanName(name);
        if (projects.existsByNameIgnoreCaseAndIdNot(clean, id)) {
            throw new ConflictException("Un projet porte déjà ce nom : " + clean);
        }
        project.setName(clean);
        return summary(project);
    }

    /** Supprime le projet, son contenu et ses versions (cascade en base). */
    @Transactional
    public void delete(long id) {
        projects.delete(require(id));
    }

    @Transactional
    public void setSourcePdf(long id, String filename, byte[] content) {
        CvProject project = require(id);
        project.setSourcePdf(content);
        project.setSourcePdfName(filename);
    }

    @Transactional(readOnly = true)
    public SourcePdf getSourcePdf(long id) {
        CvProject project = require(id);
        if (project.getSourcePdf() == null) {
            throw new NotFoundException("Aucun PDF source pour ce projet");
        }
        return new SourcePdf(project.getSourcePdfName(), project.getSourcePdf());
    }

    @Transactional
    public void touch(long id) {
        require(id).touch();
    }

    public CvProject require(long id) {
        return projects.findById(id).orElseThrow(() -> new NotFoundException("Projet introuvable : " + id));
    }

    private ProjectSummary summary(CvProject project) {
        Person person = persons.findByProjectId(project.getId()).orElse(null);
        String owner = person == null ? null : (person.getFirstName() + " " + person.getLastName()).trim();
        return new ProjectSummary(
                project.getId(),
                project.getName(),
                project.getSourcePdfName(),
                person != null,
                person != null && person.getPhoto() != null,
                owner,
                versions.countByProjectId(project.getId()),
                project.getCreatedAt(),
                project.getUpdatedAt());
    }

    private static String cleanName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Le nom du projet est obligatoire");
        }
        String clean = name.trim();
        if (clean.length() > 150) {
            throw new IllegalArgumentException("Le nom du projet ne doit pas dépasser 150 caractères");
        }
        return clean;
    }

    /** PDF source d'un projet. */
    public record SourcePdf(String filename, byte[] content) {
    }
}
