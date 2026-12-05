package fr.jobtracker.offers;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface MailMessageRepository extends JpaRepository<MailMessage, Long> {

    List<MailMessage> findAllByOrderByReceivedAtDesc();

    /** Mails à traiter, les plus anciens d'abord, pour le prompt d'extraction. */
    List<MailMessage> findByStatusOrderByReceivedAtAsc(MailMessage.Status status, Limit limit);

    long countByStatus(MailMessage.Status status);

    List<MailMessage> findByIdIn(Collection<Long> ids);

    /** Clés déjà connues parmi celles relevées, pour ne pas enregistrer deux fois le même mail. */
    List<MailMessage> findByAccountIdAndDedupKeyIn(Long accountId, Collection<String> keys);
}
