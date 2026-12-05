package fr.jobtracker.offers;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobSearchRepository extends JpaRepository<JobSearch, Long> {

    List<JobSearch> findAllByOrderByUpdatedAtDesc();
}
