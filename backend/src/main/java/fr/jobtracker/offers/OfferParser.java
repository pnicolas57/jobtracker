package fr.jobtracker.offers;

import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Analyse du JSON d'offres collé par l'utilisateur ({@code offers.json}, schemaVersion 1).
 * <p>
 * Une offre invalide est rejetée seule, avec ses erreurs ; les autres restent importables.
 * Erreur globale seulement si le texte est illisible ou ne contient aucune offre.
 * Les doublons à l'intérieur du même JSON sont signalés ici ; ceux déjà en base par {@link OfferService}.
 */
@Component
public class OfferParser {

    /** Types de contrat reconnus (valeurs du format d'échange et équivalents courants). */
    private static final Map<String, String> CONTRACTS = Map.ofEntries(
            Map.entry("CDI", "CDI"),
            Map.entry("CDD", "CDD"),
            Map.entry("FREELANCE", "FREELANCE"),
            Map.entry("INDEPENDANT", "FREELANCE"),
            Map.entry("INDÉPENDANT", "FREELANCE"),
            Map.entry("INTERIM", "INTERIM"),
            Map.entry("INTÉRIM", "INTERIM"),
            Map.entry("INTERNSHIP", "INTERNSHIP"),
            Map.entry("STAGE", "INTERNSHIP"),
            Map.entry("APPRENTICESHIP", "APPRENTICESHIP"),
            Map.entry("ALTERNANCE", "APPRENTICESHIP"));

    private final JsonMapper json;

    public OfferParser(JsonMapper json) {
        this.json = json;
    }

    public Outcome parse(String raw, LocalDate today) {
        String text = stripNoise(raw);
        if (text.isEmpty()) {
            return Outcome.failure("Le texte collé est vide");
        }
        JsonNode root;
        try {
            root = json.readTree(text);
        } catch (JacksonException e) {
            return Outcome.failure("JSON illisible : " + e.getOriginalMessage());
        }
        JsonNode list = root != null && root.isArray() ? root : (root == null ? null : root.get("offers"));
        if (list == null || !list.isArray()) {
            return Outcome.failure("Le JSON doit contenir une liste « offers »");
        }
        if (list.size() == 0) {
            return Outcome.failure("La liste « offers » est vide : aucune offre à importer");
        }

        List<ParsedOffer> offers = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();
        for (int i = 0; i < list.size(); i++) {
            JsonNode node = list.get(i);
            OfferPayload payload;
            try {
                payload = json.treeToValue(node, OfferPayload.class);
            } catch (JacksonException e) {
                offers.add(ParsedOffer.rejected(i + 1, null, node.toString(),
                        List.of("Offre illisible : " + e.getOriginalMessage())));
                continue;
            }
            if (payload == null) {
                offers.add(ParsedOffer.rejected(i + 1, null, node.toString(), List.of("Offre vide")));
                continue;
            }
            ParsedOffer parsed = check(i + 1, clean(payload), node.toString(), today);
            if (parsed.errors().isEmpty() && !seenKeys.add(parsed.dedupKey())) {
                parsed = parsed.withDuplicateInBatch();
            }
            offers.add(parsed);
        }
        return new Outcome(List.of(), offers);
    }

    private static ParsedOffer check(int index, OfferPayload offer, String raw, LocalDate today) {
        List<String> errors = new ArrayList<>();
        if (offer.title() == null) {
            errors.add("Titre manquant");
        }
        if (offer.url() == null) {
            errors.add("URL de l'annonce manquante");
        } else if (!offer.url().startsWith("http://") && !offer.url().startsWith("https://")) {
            errors.add("URL invalide (http:// ou https:// attendu) : " + offer.url());
        }
        LocalDate published = null;
        if (offer.publishedOn() == null) {
            errors.add("Date de publication manquante");
        } else {
            try {
                published = LocalDate.parse(offer.publishedOn());
                if (published.isAfter(today.plusDays(1))) {
                    errors.add("Date de publication dans le futur : " + offer.publishedOn());
                }
            } catch (DateTimeParseException e) {
                errors.add("Date de publication invalide (AAAA-MM-JJ attendu) : " + offer.publishedOn());
            }
        }
        if (offer.matchScore() != null && (offer.matchScore() < 0 || offer.matchScore() > 100)) {
            errors.add("Score de pertinence hors de 0–100 : " + offer.matchScore());
        }
        if (offer.salaryMin() != null && offer.salaryMax() != null && offer.salaryMin() > offer.salaryMax()) {
            errors.add("Salaire minimum supérieur au maximum");
        }
        if ((offer.salaryMin() != null && offer.salaryMin() < 0) || (offer.salaryMax() != null && offer.salaryMax() < 0)) {
            errors.add("Salaire négatif");
        }
        String key = errors.isEmpty() ? DedupKeys.of(offer) : null;
        return new ParsedOffer(index, offer, published, raw, key, List.copyOf(errors), false);
    }

    /** Textes nettoyés (blanc → null), contrat ramené aux valeurs connues (sinon null), listes sans vide. */
    static OfferPayload clean(OfferPayload o) {
        return new OfferPayload(
                text(o.title()), text(o.company()), text(o.location()), contract(o.contractType()),
                text(o.remote()), o.salaryMin(), o.salaryMax(), text(o.salaryText()),
                SearchCriteria.clean(o.technologies()), text(o.experienceRequired()), text(o.summary()),
                text(o.url()), text(o.site()), text(o.publishedOn()), o.matchScore(), text(o.matchReason()),
                Boolean.TRUE.equals(o.toVerify()), text(o.verifyNote()), o.mailRef());
    }

    private static String text(String value) {
        return SearchCriteria.blankToNull(value);
    }

    private static String contract(String value) {
        String clean = text(value);
        return clean == null ? null : CONTRACTS.get(clean.toUpperCase(Locale.ROOT));
    }

    /**
     * Retire ce qui entoure souvent le JSON dans une réponse d'IA : blocs ```json ... ```,
     * texte avant le premier { ou [ et après le dernier } ou ] correspondant.
     */
    static String stripNoise(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.strip();
        if (text.startsWith("﻿")) {
            text = text.substring(1);
        }
        int fence = text.indexOf("```");
        if (fence >= 0) {
            int lineEnd = text.indexOf('\n', fence);
            int closing = lineEnd < 0 ? -1 : text.indexOf("```", lineEnd);
            if (lineEnd >= 0 && closing > lineEnd) {
                text = text.substring(lineEnd + 1, closing).strip();
            }
        }
        int brace = text.indexOf('{');
        int bracket = text.indexOf('[');
        boolean array = bracket >= 0 && (brace < 0 || bracket < brace);
        int first = array ? bracket : brace;
        int last = text.lastIndexOf(array ? ']' : '}');
        if (first >= 0 && last > first) {
            text = text.substring(first, last + 1);
        }
        return text;
    }

    /** Résultat de l'analyse : erreurs globales (texte inexploitable) ou offres analysées une à une. */
    public record Outcome(List<String> errors, List<ParsedOffer> offers) {

        static Outcome failure(String error) {
            return new Outcome(List.of(error), List.of());
        }

        public boolean readable() {
            return errors.isEmpty();
        }
    }

    /**
     * @param index             rang dans le JSON (à partir de 1)
     * @param offer             offre nettoyée (null si illisible)
     * @param dedupKey          clé de dédoublonnage (null si l'offre est rejetée)
     * @param errors            erreurs ; non vide = offre rejetée
     * @param duplicateInBatch  même offre déjà présente plus haut dans le JSON
     */
    public record ParsedOffer(int index, OfferPayload offer, LocalDate publishedOn, String raw, String dedupKey,
                              List<String> errors, boolean duplicateInBatch) {

        static ParsedOffer rejected(int index, OfferPayload offer, String raw, List<String> errors) {
            return new ParsedOffer(index, offer, null, raw, null, errors, false);
        }

        ParsedOffer withDuplicateInBatch() {
            return new ParsedOffer(index, offer, publishedOn, raw, dedupKey, errors, true);
        }

        public boolean valid() {
            return errors.isEmpty();
        }
    }
}
