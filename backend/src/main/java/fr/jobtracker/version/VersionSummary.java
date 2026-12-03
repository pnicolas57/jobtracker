package fr.jobtracker.version;

import java.time.Instant;

public record VersionSummary(Long id, String label, Instant createdAt, boolean hasPhoto) {
}
