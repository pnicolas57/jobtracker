package fr.jobtracker.render;

import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

import java.util.Locale;

/** Applique un template Thymeleaf ({@code templates/cv/<nom>/template.html}) à un {@link CvView}. */
@Component
public class HtmlRenderer {

    private final ITemplateEngine templateEngine;
    private final TemplateRegistry registry;

    public HtmlRenderer(ITemplateEngine templateEngine, TemplateRegistry registry) {
        this.templateEngine = templateEngine;
        this.registry = registry;
    }

    /** HTML autonome, ressources référencées par leur simple nom (pour Gotenberg). */
    public String render(String template, CvView cv) {
        registry.requireExists(template);
        Context context = new Context(Locale.FRENCH);
        context.setVariable("cv", cv);
        return templateEngine.process("cv/" + template + "/template", context);
    }

    /**
     * HTML pour l'aperçu dans le navigateur (iframe srcdoc, impression) : une balise
     * {@code <base href="/api/templates/<nom>/">} permet de charger style.css et les polices depuis l'API.
     */
    public String renderForBrowser(String template, CvView cv) {
        String html = render(template, cv);
        String base = "<base href=\"/api/templates/" + template + "/\">";
        int head = html.indexOf("<head>");
        if (head >= 0) {
            return html.substring(0, head + 6) + "\n    " + base + html.substring(head + 6);
        }
        return base + html;
    }
}
