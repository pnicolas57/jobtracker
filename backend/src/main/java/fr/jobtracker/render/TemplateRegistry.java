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
import java.util.Comparator;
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
    private static final Pattern GROUP = Pattern.compile("Groupe\\s*:\\s*([a-z0-9_-]+)");
    /** Fichier des groupes (ordre d'affichage, libellés, descriptions). */
    static final String GROUPS_FILE = "groupes.txt";
    /** Groupe des modèles sans groupe connu. */
    static final GroupInfo OTHERS = new GroupInfo("autres", "Autres modèles", "Modèles non encore classés.");
    /** Le template d'origine est proposé en premier. */
    private static final String FIRST = "grenat";

    private final ResourcePatternResolver resolver;
    private final Map<String, TemplateInfo> catalog;
    private final List<GroupInfo> groups;
    private final Map<String, Map<String, byte[]>> assets = new LinkedHashMap<>();

    public TemplateRegistry(ResourceLoader resourceLoader) {
        this.resolver = new PathMatchingResourcePatternResolver(resourceLoader);
        this.groups = List.copyOf(loadGroups());
        this.catalog = Collections.unmodifiableMap(scan());
    }

    /** Tous les modèles, groupe par groupe (dans l'ordre de groupes.txt), le modèle d'origine en tête. */
    public List<TemplateInfo> list() {
        List<TemplateInfo> list = new ArrayList<>(catalog.values());
        list.sort(Comparator.comparingInt((TemplateInfo t) -> groupIndex(t.group()))
                .thenComparing(t -> !t.name().equals(FIRST))
                .thenComparing(TemplateInfo::name));
        return list;
    }

    /** Arbre : les groupes non vides et leurs modèles. */
    public List<TemplateGroup> groups() {
        Map<String, List<TemplateInfo>> byGroup = new LinkedHashMap<>();
        for (TemplateInfo t : list()) {
            byGroup.computeIfAbsent(t.group(), g -> new ArrayList<>()).add(t);
        }
        List<TemplateGroup> tree = new ArrayList<>();
        for (GroupInfo g : allGroups()) {
            List<TemplateInfo> templates = byGroup.get(g.id());
            if (templates != null) {
                tree.add(new TemplateGroup(g.id(), g.label(), g.description(), List.copyOf(templates)));
            }
        }
        return tree;
    }

    private List<GroupInfo> allGroups() {
        List<GroupInfo> all = new ArrayList<>(groups);
        all.add(OTHERS);
        return all;
    }

    private int groupIndex(String id) {
        for (int i = 0; i < groups.size(); i++) {
            if (groups.get(i).id().equals(id)) {
                return i;
            }
        }
        return groups.size();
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
                Matcher group = GROUP.matcher(html);
                String declared = group.find() ? group.group(1) : null;
                String groupId = groups.stream().anyMatch(g -> g.id().equals(declared)) ? declared : OTHERS.id();
                found.put(name, new TemplateInfo(name, label(name),
                        description.find() ? description.group(1).trim() : "", color, groupId));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return found;
    }

    /** Lit groupes.txt : une ligne « identifiant | libellé | description » par groupe, # = commentaire. */
    private List<GroupInfo> loadGroups() {
        Resource file = resolver.getResource("classpath:" + ROOT + GROUPS_FILE);
        if (!file.exists()) {
            return List.of();
        }
        try {
            List<GroupInfo> list = new ArrayList<>();
            for (String line : file.getContentAsString(StandardCharsets.UTF_8).split("\\R")) {
                String trimmed = line.strip();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                String[] parts = trimmed.split("\\|", 3);
                if (parts.length == 3 && VALID_NAME.matcher(parts[0].strip()).matches()) {
                    list.add(new GroupInfo(parts[0].strip(), parts[1].strip(), parts[2].strip()));
                }
            }
            return list;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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

    /** Un groupe de modèles (groupes.txt). */
    public record GroupInfo(String id, String label, String description) {
    }

    /** Nœud de l'arbre des modèles : un groupe et ses modèles. */
    public record TemplateGroup(String id, String label, String description, List<TemplateInfo> templates) {
    }

    /**
     * @param color couleur principale (pastille dans l'interface), peut être null
     * @param group identifiant du groupe (groupes.txt), « autres » si inconnu
     */
    public record TemplateInfo(String name, String label, String description, String color, String group) {
    }
}
