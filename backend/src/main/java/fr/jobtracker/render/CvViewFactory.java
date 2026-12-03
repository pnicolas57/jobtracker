package fr.jobtracker.render;

import fr.jobtracker.cv.document.CvDocument;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.time.YearMonth;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Construit le {@link CvView} (contrat des templates) à partir d'un {@link CvDocument} :
 * éléments visibles uniquement, dates formatées, gras converti en HTML échappé.
 * Partir du document (et non des entités) permet de prévisualiser un contenu non enregistré.
 */
@Component
public class CvViewFactory {

    private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final String CURRENT_JOB = "Aujourd'hui";

    public CvView create(CvDocument doc, byte[] photo, String photoContentType) {
        CvDocument.PersonData p = doc.person();
        CvDocument.ProfileData profile = doc.profile();
        String firstName = p == null ? "" : nz(p.firstName());
        String lastName = p == null ? "" : nz(p.lastName());
        return new CvView(
                firstName,
                lastName,
                (firstName + " " + lastName).trim(),
                p == null ? null : p.email(),
                p == null ? null : p.phone(),
                p == null ? null : p.city(),
                profile == null ? null : profile.availability(),
                photoDataUri(photo, photoContentType),
                profile == null ? "" : nz(profile.headline()),
                markdownToHtml(profile == null ? null : profile.summary()),
                doc.skillCategories().stream().filter(c -> visible(c.visible()))
                        .map(c -> new CvView.SkillCategoryView(c.name(), c.skills()))
                        .toList(),
                doc.languages().stream().filter(l -> visible(l.visible()))
                        .map(CvViewFactory::language)
                        .toList(),
                doc.experiences().stream().filter(e -> visible(e.visible()))
                        .map(CvViewFactory::experience)
                        .toList(),
                doc.educations().stream().filter(e -> visible(e.visible()))
                        .map(e -> new CvView.EducationView(educationDate(e.date()), e.title(), e.institution(),
                                e.description(), e.type()))
                        .toList());
    }

    private static CvView.LanguageView language(CvDocument.LanguageData l) {
        String label = l.level() == null || l.level().isBlank() ? l.name() : l.name() + " (" + l.level() + ")";
        return new CvView.LanguageView(l.name(), l.level(), label);
    }

    private static CvView.ExperienceView experience(CvDocument.ExperienceData e) {
        List<String> items = e.items().stream()
                .filter(i -> visible(i.visible()))
                .map(i -> markdownToHtml(i.text()))
                .toList();
        return new CvView.ExperienceView(
                monthLabel(e.start()),
                e.end() == null ? CURRENT_JOB : monthLabel(e.end()),
                e.jobTitle(), e.company(), e.location(), e.teamName(), e.teamSize(), e.context(),
                subtitle(e), items);
    }

    /** "Val de Fontenay - Équipe Services Banque en Ligne (12 personnes) – Banque de détail". */
    static String subtitle(CvDocument.ExperienceData e) {
        StringBuilder sb = new StringBuilder();
        if (e.location() != null) {
            sb.append(e.location());
        }
        if (e.teamName() != null) {
            if (!sb.isEmpty()) {
                sb.append(" - ");
            }
            sb.append(e.teamName());
            if (e.teamSize() != null) {
                sb.append(" (").append(e.teamSize()).append(e.teamSize() > 1 ? " personnes)" : " personne)");
            }
        }
        if (e.context() != null && !e.context().isBlank()) {
            if (!sb.isEmpty()) {
                sb.append(" – ");
            }
            sb.append(e.context());
        }
        return sb.toString();
    }

    /** "2020-10" → "10/2020". */
    static String monthLabel(String yearMonth) {
        if (yearMonth == null) {
            return "";
        }
        YearMonth ym = YearMonth.parse(yearMonth);
        return String.format("%02d/%d", ym.getMonthValue(), ym.getYear());
    }

    /** "2005" → "2005" ; "2005-06" → "06/2005". */
    static String educationDate(String date) {
        if (date == null) {
            return "";
        }
        return date.length() == 4 ? date : monthLabel(date);
    }

    /** Markdown minimal : échappe le HTML puis convertit **gras** en &lt;strong&gt;. */
    static String markdownToHtml(String markdown) {
        if (markdown == null) {
            return "";
        }
        String escaped = HtmlUtils.htmlEscape(markdown, "UTF-8");
        return BOLD.matcher(escaped).replaceAll("<strong>$1</strong>");
    }

    private static String photoDataUri(byte[] photo, String contentType) {
        if (photo == null || photo.length == 0) {
            return null;
        }
        String type = contentType != null ? contentType : "image/jpeg";
        return "data:" + type + ";base64," + Base64.getEncoder().encodeToString(photo);
    }

    private static boolean visible(Boolean visible) {
        return visible == null || visible;
    }

    private static String nz(String value) {
        return value == null ? "" : value;
    }
}
