package fr.jobtracker.offers;

import jakarta.mail.BodyPart;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.NodeTraversor;
import org.jsoup.select.NodeVisitor;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Texte lisible d'un mail d'alerte, pour le prompt d'extraction : la partie HTML est préférée
 * (les alertes LinkedIn, Indeed... sont en HTML), convertie en texte avec ses liens entre crochets,
 * sans paramètres de suivi ; sinon la partie texte brut.
 */
public final class MailText {

    /** Longueur maximale gardée par mail (limite la taille du prompt). */
    static final int MAX_LENGTH = 15_000;

    private static final Set<String> BREAK_TAGS = Set.of("br", "p", "div", "tr", "li", "table", "tbody", "ul", "ol",
            "h1", "h2", "h3", "h4", "h5", "h6", "section", "article", "header", "footer", "center", "blockquote");

    private MailText() {
    }

    /** Texte d'un message (ou d'une partie) ; vide si rien de lisible. */
    public static String of(Part part) throws MessagingException, IOException {
        String html = find(part, "text/html");
        if (html != null) {
            return fromHtml(html);
        }
        String plain = find(part, "text/plain");
        return plain == null ? "" : tidy(plain);
    }

    private static String find(Part part, String mimeType) throws MessagingException, IOException {
        if (Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition())) {
            return null;
        }
        if (part.isMimeType(mimeType)) {
            Object content = part.getContent();
            return content instanceof String s ? s : null;
        }
        if (part.isMimeType("multipart/*") && part.getContent() instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart child = multipart.getBodyPart(i);
                String found = find(child, mimeType);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /** HTML → texte : un retour à la ligne par bloc, liens « [url] » (une seule fois chacun), sans images ni styles. */
    public static String fromHtml(String html) {
        Document doc = Jsoup.parse(html);
        doc.select("script, style, head, title, img, svg, noscript").remove();
        StringBuilder out = new StringBuilder();
        Set<String> seenUrls = new HashSet<>();
        NodeTraversor.traverse(new NodeVisitor() {
            @Override
            public void head(Node node, int depth) {
                if (node instanceof TextNode text) {
                    out.append(text.text());
                } else if (node instanceof Element element && BREAK_TAGS.contains(element.normalName())) {
                    out.append('\n');
                }
            }

            @Override
            public void tail(Node node, int depth) {
                if (!(node instanceof Element element)) {
                    return;
                }
                String name = element.normalName();
                if ("a".equals(name)) {
                    String href = element.attr("href").trim();
                    if (href.toLowerCase(Locale.ROOT).startsWith("http")) {
                        String url = DedupKeys.withoutTracking(href);
                        if (seenUrls.add(url)) {
                            out.append(" [").append(url).append("] ");
                        }
                    }
                } else if ("td".equals(name) || "th".equals(name)) {
                    out.append(' ');
                } else if (BREAK_TAGS.contains(name)) {
                    out.append('\n');
                }
            }
        }, doc.body() == null ? doc : doc.body());
        return tidy(out.toString());
    }

    /** Espaces réduits, lignes vides en trop retirées, longueur limitée. */
    static String tidy(String text) {
        List<String> lines = text.replace("\r", "").replace(' ', ' ').lines()
                .map(l -> l.replaceAll("[ \\t]+", " ").strip())
                .toList();
        StringBuilder out = new StringBuilder();
        boolean previousBlank = true;
        for (String line : lines) {
            boolean blank = line.isEmpty();
            if (blank && previousBlank) {
                continue;
            }
            out.append(line).append('\n');
            previousBlank = blank;
        }
        String result = out.toString().strip();
        return result.length() <= MAX_LENGTH ? result : result.substring(0, MAX_LENGTH) + "\n[… mail tronqué]";
    }
}
