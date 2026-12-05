package fr.jobtracker.offers;

import fr.jobtracker.offers.OffersDtos.SearchRequest;
import fr.jobtracker.offers.OffersDtos.SearchView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Recherches d'offres", description = "Critères tirés d'un CV et prompt de recherche pour Claude")
@RestController
@RequestMapping("/api/searches")
public class SearchController {

    private final SearchService service;

    public SearchController(SearchService service) {
        this.service = service;
    }

    @Operation(summary = "Critères proposés à partir d'un CV (projet)")
    @GetMapping("/criteria-from-cv")
    public SearchCriteria criteriaFromCv(@RequestParam long projectId) {
        return service.criteriaFromCv(projectId);
    }

    @Operation(summary = "Lister les recherches (les plus récemment modifiées d'abord)")
    @GetMapping
    public List<SearchView> list() {
        return service.list();
    }

    @Operation(summary = "Créer une recherche (critères tirés du CV s'ils sont absents)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SearchView create(@RequestBody SearchRequest request) {
        return service.create(request);
    }

    @GetMapping("/{id}")
    public SearchView get(@PathVariable long id) {
        return service.get(id);
    }

    @Operation(summary = "Modifier le nom, le CV ou les critères")
    @PutMapping("/{id}")
    public SearchView update(@PathVariable long id, @RequestBody SearchRequest request) {
        return service.update(id, request);
    }

    @Operation(summary = "Supprimer une recherche (ses offres sont conservées)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        service.delete(id);
    }

    @Operation(summary = "Prompt à coller dans Claude (recherche web activée)")
    @GetMapping(path = "/{id}/prompt", produces = MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8")
    public String prompt(@PathVariable long id) {
        return service.prompt(id);
    }
}
