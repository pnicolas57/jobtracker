package fr.jobtracker.cv.document;

import java.util.List;

/** Contenu de CV invalide : liste d'erreurs lisibles → 422. */
public class CvValidationException extends RuntimeException {

    private final List<String> errors;

    public CvValidationException(List<String> errors) {
        super("Le CV contient " + errors.size() + " erreur(s)");
        this.errors = List.copyOf(errors);
    }

    public List<String> getErrors() {
        return errors;
    }
}
