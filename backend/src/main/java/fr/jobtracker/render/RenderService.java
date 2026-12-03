package fr.jobtracker.render;

import fr.jobtracker.cv.CvContentService;
import fr.jobtracker.cv.document.CvDocument;
import fr.jobtracker.cv.document.CvDocumentValidator;
import fr.jobtracker.project.ProjectService;
import org.springframework.stereotype.Service;

/**
 * Rendu d'un CV : contenu (courant, ou fourni par l'éditeur sans être enregistré) + photo du projet
 * + template → HTML (aperçu) ou PDF (Gotenberg).
 */
@Service
public class RenderService {

    private final CvContentService content;
    private final CvDocumentValidator validator;
    private final CvViewFactory views;
    private final HtmlRenderer renderer;
    private final TemplateRegistry templates;
    private final PdfGenerator pdf;
    private final ProjectService projects;

    public RenderService(CvContentService content, CvDocumentValidator validator, CvViewFactory views,
                         HtmlRenderer renderer, TemplateRegistry templates, PdfGenerator pdf,
                         ProjectService projects) {
        this.content = content;
        this.validator = validator;
        this.views = views;
        this.renderer = renderer;
        this.templates = templates;
        this.pdf = pdf;
        this.projects = projects;
    }

    /**
     * @param document contenu à rendre ; null = contenu enregistré du projet. Un brouillon n'est pas
     *                 validé (l'aperçu doit suivre la saisie), seulement normalisé ; les dates invalides
     *                 sont ignorées.
     */
    public String html(long projectId, String template, CvDocument document) {
        return renderer.renderForBrowser(template, view(projectId, template, document));
    }

    public Generated pdf(long projectId, String template, CvDocument document) {
        CvView view = view(projectId, template, document);
        byte[] bytes = pdf.htmlToPdf(renderer.render(template, view), templates.assets(template));
        return new Generated(fileName(view, template), bytes);
    }

    public boolean pdfAvailable() {
        return pdf.available();
    }

    private CvView view(long projectId, String template, CvDocument draft) {
        templates.requireExists(template);
        projects.require(projectId);
        CvDocument document = draft != null ? sanitize(validator.normalize(draft)) : content.get(projectId);
        CvContentService.Photo photo = content.photo(projectId).orElse(null);
        return views.create(document, photo == null ? null : photo.content(),
                photo == null ? null : photo.contentType());
    }

    /** Écarte d'un brouillon ce qui empêcherait le rendu (dates mal saisies). */
    private static CvDocument sanitize(CvDocument doc) {
        return new CvDocument(doc.schemaVersion(), doc.person(), doc.profile(), doc.skillCategories(),
                doc.languages(),
                doc.experiences().stream()
                        .map(e -> new CvDocument.ExperienceData(e.jobTitle(), e.company(), e.location(),
                                e.teamName(), e.teamSize(), e.context(), e.contractType(),
                                yearMonthOrNull(e.start()), yearMonthOrNull(e.end()), e.items(), e.visible()))
                        .toList(),
                doc.educations().stream()
                        .map(ed -> new CvDocument.EducationData(ed.type(), ed.title(), ed.institution(),
                                ed.description(),
                                ed.date() != null && (ed.date().matches("\\d{4}") || yearMonthOrNull(ed.date()) != null)
                                        ? ed.date() : null,
                                ed.visible()))
                        .toList());
    }

    private static String yearMonthOrNull(String value) {
        return value != null && value.matches("\\d{4}-(0[1-9]|1[0-2])") ? value : null;
    }

    /** « CV_Pierre_NICOLAS_grenat.pdf » (sans accents ni espaces). */
    static String fileName(CvView view, String template) {
        String base = ("CV " + view.fullName() + " " + template).trim();
        String ascii = java.text.Normalizer.normalize(base, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^A-Za-z0-9-]+", "_")
                .replaceAll("_+", "_");
        return ascii + ".pdf";
    }

    public record Generated(String filename, byte[] content) {
    }
}
