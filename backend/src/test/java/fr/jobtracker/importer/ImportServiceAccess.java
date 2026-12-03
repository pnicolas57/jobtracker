package fr.jobtracker.importer;

/** Accès de test à la méthode package-private {@link ImportService#stripFences(String)}. */
public final class ImportServiceAccess {

    private ImportServiceAccess() {
    }

    public static String stripFences(String raw) {
        return ImportService.stripFences(raw);
    }
}
