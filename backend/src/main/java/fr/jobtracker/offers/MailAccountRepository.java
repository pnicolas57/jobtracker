package fr.jobtracker.offers;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MailAccountRepository extends JpaRepository<MailAccount, Long> {

    List<MailAccount> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
