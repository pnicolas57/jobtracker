package fr.jobtracker.render;

import fr.jobtracker.web.NotFoundException;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Templates de CV « en dur » : chaque dossier {@code templates/cv/<nom>/} contenant un {@code template.html}.
 * Les autres fichiers du dossier (CSS, polices) sont ses ressources, référencées par leur simple nom.
 * Le catalogue est lu une fois au démarrage (les templates sont dans le jar).
 * <p>
 * Ajouter un template = ajouter un dossier, sans toucher au code. La description vient du commentaire
 * d'en-tête {@code Template "nom" : description} et la couleur de la variable CSS {@code --c1}.
 */
@Component
public class TemplateRegistry {

    static final String ROOT = "templates/cv/";
    static final String ENTRY = "template.html";
    private static final Pattern VALID_NAME = Pattern.compile("[a-z0-9_-]+");
    private static final Pattern VALID_FILE = Pattern.compile("[A-Za-z0-9_.-]+");
    private static final Pattern DESCRIPTION = Pattern.compile("Template \"[^\"]+\"\\s*:\\s*(.+)");
    private static final Pattern COLOR = Pattern.compile("--c1:\\s*(#[0-9A-Fa-f]{3,8})");
    /** Le template d'origine est proposé en premier. */
    private static final String FIRST = "grenat";

    private final ResourcePatternResolver resolver;
    private final Map<String, TemplateInfo> catalog;
    private final Map<String, Map<String, byte[]>> assets = new LinkedHashMap<>();

    public TemplateRegistry(ResourceLoader resourceLoader) {
        this.resolver = new PathMatchingResourcePatternResolver(resourceLoader);
        this.catalog = Collections.unmodifiableMap(scan());
    }

    public List<TemplateInfo> list() {
        List<TemplateInfo> list = new ArrayList<>(catalog.values());
        list.sort((a, b) -> a.name().equals(FIRST) ? -1 : b.name().equals(FIRST) ? 1 : a.name().compareTo(b.name()));
        return list;
    }

    public boolean exists(String name) {
        return name != null && catalog.containsKey(name);
    }

    public void requireExists(String name) {
        if (!exists(name)) {
            throw new NotFoundException("Template de CV inconnu : " + name);
        }
    }

    /** Ressources du template (tout sauf template.html) : nom de fichier → contenu. */
    public synchronized Map<String, byte[]> assets(String name) {
        requireExists(name);
        return assets.computeIfAbsent(name, this::loadAssets);
    }

    /** Une ressource du template, pour l'aperçu dans le navigateur. */
    public Optional<byte[]> asset(String name, String filename) {
        if (!exists(name) || filename == null || !VALID_FILE.matcher(filename).matches() || filename.equals(ENTRY)) {
            return Optional.empty();
        }
        return Optional.ofNullable(assets(name).get(filename));
    }

    private Map<String, TemplateInfo> scan() {
        Map<String, TemplateInfo> found = new TreeMap<>();
        for (Resource entry : resources(ROOT + "*/" + ENTRY)) {
            try {
                String url = entry.getURL().toString();
                String dir = url.substring(0, url.length() - ENTRY.length() - 1);
                String name = dir.substring(dir.lastIndexOf('/') + 1);
                if (!VALID_NAME.matcher(name).matches()) {
                    continue;
                }
                String html = entry.getContentAsString(StandardCharsets.UTF_8);
                Matcher description = DESCRIPTION.matcher(html);
                String color = null;
                Resource css = entry.createRelative("style.css");
                if (css.exists()) {
                    Matcher c = COLOR.matcher(css.getContentAsString(StandardCharsets.UTF_8));
                    color = c.find() ? c.group(1) : null;
                }
                found.put(name, new TemplateInfo(name, label(name),
                        description.find() ? description.group(1).trim() : "", color));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return found;
    }

    private Map<String, byte[]> loadAssets(String name) {
        Map<String, byte[]> files = new TreeMap<>();
        for (Resource resource : resources(ROOT + name + "/*")) {
            String filename = resource.getFilename();
            if (filename == null || filename.isBlank() || filename.equals(ENTRY) || !resource.isReadable()) {
                continue; // entrée de dossier (dans un jar) ou page principale
            }
            try {
                files.put(filename, resource.getContentAsByteArray());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return Collections.unmodifiableMap(files);
    }

    /** « anthracite-cuivre » → « Anthracite cuivre ». */
    static String label(String name) {
        String spaced = name.replace('-', ' ').replace('_', ' ');
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    private Resource[] resources(String pattern) {
        try {
            return resolver.getResources("classpath*:" + pattern);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** @param color couleur principale (pastille dans l'interface), peut être null */
    public record TemplateInfo(String name, String label, String description, String color) {
    }
}
