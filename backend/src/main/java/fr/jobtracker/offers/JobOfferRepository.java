package fr.jobtracker.offers;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface JobOfferRepository extends JpaRepository<JobOffer, Long> {

    List<JobOffer> findAllByOrderByCreatedAtDesc();

    /** Offres les plus récentes, données à Claude pour qu'il ne les renvoie pas. */
    List<JobOffer> findTop200ByOrderByCreatedAtDesc();

    List<JobOffer> findByDedupKeyIn(Collection<String> keys);

    long countBySearchId(Long searchId);
}
