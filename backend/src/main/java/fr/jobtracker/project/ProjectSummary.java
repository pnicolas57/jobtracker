package fr.jobtracker.project;

import java.time.Instant;

/**
 * Projet tel que renvoyé par l'API.
 *
 * @param id            identifiant
 * @param name          nom du projet
 * @param sourcePdfName nom du PDF source (null si aucun)
 * @param hasContent    un CV a déjà été importé
 * @param hasPhoto      une photo est enregistrée
 * @param owner         « Prénom NOM » du CV (null si pas encore importé)
 * @param versionCount  nombre de versions enregistrées
 * @param createdAt     date de création
 * @param updatedAt     dernière modification
 */
public record ProjectSummary(
        Long id,
        String name,
        String sourcePdfName,
        boolean hasContent,
        boolean hasPhoto,
        String owner,
        long versionCount,
        Instant createdAt,
        Instant updatedAt) {
}
