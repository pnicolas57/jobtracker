package fr.jobtracker.web;

/** Ressource inexistante → 404. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
