package fr.jobtracker.version;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CvVersionRepository extends JpaRepository<CvVersion, Long> {

    long countByProjectId(Long projectId);

    Optional<CvVersion> findByIdAndProjectId(Long id, Long projectId);

    /** Liste légère : n'utilise ni le contenu JSON ni la photo. */
    @Query("""
            select new fr.jobtracker.version.VersionSummary(v.id, v.label, v.createdAt,
                   case when v.photoContentType is not null then true else false end)
            from CvVersion v where v.projectId = :projectId order by v.createdAt desc""")
    List<VersionSummary> summaries(Long projectId);
}
