package fr.jobtracker.cv;

import fr.jobtracker.cv.domain.Person;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PersonRepository extends JpaRepository<Person, Long> {

    Optional<Person> findByProjectId(Long projectId);

    /** Suppression directe en base : la cascade SQL supprime profils, expériences, puces... */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "delete from person where project_id = :projectId", nativeQuery = true)
    int deleteByProjectIdNative(@Param("projectId") Long projectId);
}
