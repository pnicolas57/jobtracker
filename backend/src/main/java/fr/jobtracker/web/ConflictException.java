package fr.jobtracker.web;

/** Opération impossible dans l'état actuel (nom déjà pris, CV pas encore importé...) → 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
