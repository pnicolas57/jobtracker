package fr.jobtracker.offers;

import fr.jobtracker.cv.CvContentService;
import fr.jobtracker.cv.document.CvDocument;
import fr.jobtracker.offers.OffersDtos.SearchRequest;
import fr.jobtracker.offers.OffersDtos.SearchView;
import fr.jobtracker.project.ProjectService;
import fr.jobtracker.project.ProjectSummary;
import fr.jobtracker.web.ConflictException;
import fr.jobtracker.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Recherches d'offres : critères tirés d'un CV, enregistrement, génération du prompt.
 * Seul point de contact avec le module CV : lecture du contenu d'un projet ({@link CvContentService}).
 */
@Service
public class SearchService {

    static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private final JobSearchRepository searches;
    private final JobOfferRepository offers;
    private final CvContentService cvContent;
    private final ProjectService projects;
    private final SearchPromptBuilder promptBuilder;
    private final JsonMapper json;

    public SearchService(JobSearchRepository searches, JobOfferRepository offers, CvContentService cvContent,
                         ProjectService projects, SearchPromptBuilder promptBuilder, JsonMapper json) {
        this.searches = searches;
        this.offers = offers;
        this.cvContent = cvContent;
        this.projects = projects;
        this.promptBuilder = promptBuilder;
        this.json = json;
    }

    /** Critères proposés à partir du contenu courant d'un CV. */
    @Transactional(readOnly = true)
    public SearchCriteria criteriaFromCv(long projectId) {
        return CriteriaFromCv.derive(cvContent.get(projectId), today());
    }

    @Transactional(readOnly = true)
    public List<SearchView> list() {
        Map<Long, String> names = projectNames();
        return searches.findAllByOrderByUpdatedAtDesc().stream().map(s -> view(s, names)).toList();
    }

    @Transactional(readOnly = true)
    public SearchView get(long id) {
        return view(require(id), projectNames());
    }

    @Transactional
    public SearchView create(SearchRequest request) {
        Checked checked = check(request);
        JobSearch search = searches.save(new JobSearch(checked.name(), checked.projectId(), toJson(checked.criteria())));
        return view(search, projectNames());
    }

    @Transactional
    public SearchView update(long id, SearchRequest request) {
        JobSearch search = require(id);
        Checked checked = check(request);
        search.setName(checked.name());
        search.setProjectId(checked.projectId());
        search.setCriteria(toJson(checked.criteria()));
        return view(searches.saveAndFlush(search), projectNames());
    }

    /** Supprime la recherche ; ses offres sont conservées (search_id mis à null en base). */
    @Transactional
    public void delete(long id) {
        searches.delete(require(id));
    }

    /** Prompt à coller dans Claude : critères + résumé du CV + offres déjà connues. */
    @Transactional(readOnly = true)
    public String prompt(long id) {
        JobSearch search = require(id);
        if (search.getProjectId() == null) {
            throw new ConflictException("Le CV de cette recherche a été supprimé : choisissez-en un autre");
        }
        CvDocument cv = cvContent.get(search.getProjectId());
        return promptBuilder.build(criteria(search), cv, offers.findTop200ByOrderByCreatedAtDesc(), today());
    }

    JobSearch require(long id) {
        return searches.findById(id).orElseThrow(() -> new NotFoundException("Recherche introuvable : " + id));
    }

    static LocalDate today() {
        return LocalDate.now(PARIS);
    }

    private Checked check(SearchRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Requête vide");
        }
        String name = SearchCriteria.blankToNull(request.name());
        if (name == null) {
            throw new IllegalArgumentException("Le nom de la recherche est obligatoire");
        }
        if (name.length() > 150) {
            throw new IllegalArgumentException("Le nom de la recherche ne doit pas dépasser 150 caractères");
        }
        if (request.projectId() == null) {
            throw new IllegalArgumentException("Choisissez le CV sur lequel baser la recherche");
        }
        projects.require(request.projectId());
        SearchCriteria criteria = request.criteria() == null
                ? criteriaFromCv(request.projectId())
                : request.criteria().normalized();
        return new Checked(name, request.projectId(), criteria);
    }

    private SearchView view(JobSearch s, Map<Long, String> projectNames) {
        return new SearchView(s.getId(), s.getName(), s.getProjectId(),
                s.getProjectId() == null ? null : projectNames.get(s.getProjectId()),
                criteria(s), offers.countBySearchId(s.getId()), s.getCreatedAt(), s.getUpdatedAt());
    }

    private SearchCriteria criteria(JobSearch s) {
        return json.readValue(s.getCriteria(), SearchCriteria.class).normalized();
    }

    private String toJson(SearchCriteria criteria) {
        return json.writeValueAsString(criteria);
    }

    private Map<Long, String> projectNames() {
        return projects.list().stream().collect(Collectors.toMap(ProjectSummary::id, ProjectSummary::name));
    }

    private record Checked(String name, Long projectId, SearchCriteria criteria) {
    }
}
