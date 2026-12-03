package fr.jobtracker.project;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CvProjectRepository extends JpaRepository<CvProject, Long> {

    List<CvProject> findAllByOrderByUpdatedAtDesc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
