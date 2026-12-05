package fr.jobtracker.offers;

import fr.jobtracker.cv.CvContentService;
import fr.jobtracker.offers.MailDtos.AccountRequest;
import fr.jobtracker.offers.MailDtos.AccountView;
import fr.jobtracker.offers.MailDtos.FetchResult;
import fr.jobtracker.offers.MailDtos.MailDetail;
import fr.jobtracker.offers.MailDtos.MailPrompt;
import fr.jobtracker.offers.MailDtos.MailView;
import fr.jobtracker.offers.MailFetcher.Fetched;
import fr.jobtracker.offers.MailFetcher.Outcome;
import fr.jobtracker.offers.MailFetcher.TestResult;
import fr.jobtracker.web.ConflictException;
import fr.jobtracker.web.NotFoundException;
import jakarta.mail.MessagingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Boîtes mail (IMAP générique) et mails d'alerte : configuration, test, relève, prompt d'extraction.
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);
    static final int MAX_PROMPT_MAILS = 50;

    private final MailAccountRepository accounts;
    private final MailMessageRepository messages;
    private final MailFetcher fetcher;
    private final SecretCipher cipher;
    private final CvContentService cvContent;
    private final MailPromptBuilder promptBuilder;
    private final Duration initialPeriod;

    public MailService(MailAccountRepository accounts, MailMessageRepository messages, MailFetcher fetcher,
                       SecretCipher cipher, CvContentService cvContent, MailPromptBuilder promptBuilder,
                       @Value("${app.mail.initial-days:30}") int initialDays) {
        this.accounts = accounts;
        this.messages = messages;
        this.fetcher = fetcher;
        this.cipher = cipher;
        this.cvContent = cvContent;
        this.promptBuilder = promptBuilder;
        this.initialPeriod = Duration.ofDays(initialDays);
    }

    // ----------------------------------------------------------------- boîtes

    public boolean encryptionConfigured() {
        return cipher.configured();
    }

    @Transactional(readOnly = true)
    public List<AccountView> accounts() {
        return accounts.findAllByOrderByNameAsc().stream().map(AccountView::of).toList();
    }

    @Transactional
    public AccountView create(AccountRequest request) {
        Checked c = check(request, null);
        if (c.password() == null) {
            throw new IllegalArgumentException("Le mot de passe est obligatoire (pour Gmail : mot de passe d'application)");
        }
        MailAccount account = new MailAccount(c.name());
        apply(account, c);
        account.setPasswordEnc(cipher.encrypt(c.password()));
        return AccountView.of(accounts.save(account));
    }

    @Transactional
    public AccountView update(long id, AccountRequest request) {
        MailAccount account = require(id);
        Checked c = check(request, id);
        boolean moved = !c.host().equalsIgnoreCase(account.getHost()) || !c.username().equals(account.getUsername())
                || !c.folder().equals(account.getFolder());
        apply(account, c);
        if (c.password() != null) {
            account.setPasswordEnc(cipher.encrypt(c.password()));
        }
        if (moved) {
            account.resetPosition();
        }
        account.setLastError(null);
        return AccountView.of(accounts.saveAndFlush(account));
    }

    /** Supprime la boîte et ses mails relevés (les offres importées restent). */
    @Transactional
    public void delete(long id) {
        accounts.delete(require(id));
    }

    public TestResult test(long id) {
        MailAccount account = require(id);
        return fetcher.test(account, cipher.decrypt(account.getPasswordEnc()));
    }

    /** Relève les nouveaux mails des expéditeurs surveillés (lecture seule côté serveur). */
    public FetchResult fetch(long id) {
        MailAccount account = require(id);
        String password = cipher.decrypt(account.getPasswordEnc());
        Outcome outcome;
        try {
            outcome = fetcher.fetch(account, password, Instant.now().minus(initialPeriod));
        } catch (MessagingException | IOException e) {
            String message = MailFetcher.describe(e);
            log.warn("Relève impossible pour la boîte {} : {}", account.getName(), message);
            account.setLastError(message);
            accounts.save(account);
            throw new ConflictException("Relève impossible : " + message);
        }
        int added = store(account.getId(), outcome.kept());
        account.setUidValidity(outcome.uidValidity());
        if (outcome.lastUid() != null) {
            account.setLastUid(outcome.lastUid());
        }
        account.setLastFetchAt(Instant.now());
        account.setLastError(null);
        accounts.save(account);
        return new FetchResult(added, outcome.skipped(), outcome.more(), messages.countByStatus(MailMessage.Status.PENDING));
    }

    /** Enregistre les mails pas encore connus (même Message-ID déjà relevé = ignoré). */
    private int store(Long accountId, List<Fetched> fetched) {
        if (fetched.isEmpty()) {
            return 0;
        }
        Set<String> keys = fetched.stream().map(Fetched::dedupKey).collect(Collectors.toSet());
        Set<String> known = messages.findByAccountIdAndDedupKeyIn(accountId, keys).stream()
                .map(MailMessage::getDedupKey).collect(Collectors.toCollection(HashSet::new));
        List<MailMessage> fresh = fetched.stream()
                .filter(f -> known.add(f.dedupKey()))
                .map(f -> new MailMessage(accountId, truncate(f.dedupKey(), 1000), f.sender(), f.subject(),
                        f.receivedAt(), f.body()))
                .toList();
        messages.saveAll(fresh);
        return fresh.size();
    }

    // ----------------------------------------------------------------- mails

    @Transactional(readOnly = true)
    public List<MailView> mails() {
        return messages.findAllByOrderByReceivedAtDesc().stream().map(MailView::of).toList();
    }

    @Transactional(readOnly = true)
    public MailDetail mail(long id) {
        MailMessage m = requireMail(id);
        return new MailDetail(MailView.of(m), m.getBody());
    }

    @Transactional
    public MailView setStatus(long id, MailMessage.Status status) {
        if (status == null) {
            throw new IllegalArgumentException("Statut obligatoire");
        }
        MailMessage m = requireMail(id);
        m.setStatus(status);
        return MailView.of(messages.saveAndFlush(m));
    }

    /** Prompt d'extraction : CV (pour le score) + les mails à traiter les plus anciens. */
    @Transactional(readOnly = true)
    public MailPrompt prompt(long projectId, Integer limit) {
        int max = limit == null ? MAX_PROMPT_MAILS : Math.max(1, Math.min(limit, MAX_PROMPT_MAILS));
        List<MailMessage> pending = messages.findByStatusOrderByReceivedAtAsc(MailMessage.Status.PENDING, Limit.of(max));
        if (pending.isEmpty()) {
            throw new ConflictException("Aucun mail à traiter : relevez d'abord vos boîtes");
        }
        String prompt = promptBuilder.build(cvContent.get(projectId), pending, SearchService.today());
        long remaining = messages.countByStatus(MailMessage.Status.PENDING) - pending.size();
        return new MailPrompt(prompt, pending.stream().map(MailMessage::getId).toList(), remaining);
    }

    /** Vérifie que les mails existent (avant un import). */
    @Transactional(readOnly = true)
    public Set<Long> requireMails(Collection<Long> ids) {
        Set<Long> wanted = ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> found = messages.findByIdIn(wanted).stream().map(MailMessage::getId).collect(Collectors.toSet());
        if (!found.containsAll(wanted)) {
            throw new NotFoundException("Mail introuvable : relancez « Préparer le prompt »");
        }
        return found;
    }

    /** Après un import : les mails du prompt sont traités, qu'ils aient contenu des offres ou non. */
    @Transactional
    public void markProcessed(Collection<Long> ids) {
        List<MailMessage> found = messages.findByIdIn(ids);
        found.forEach(m -> m.setStatus(MailMessage.Status.PROCESSED));
        messages.saveAll(found);
    }

    // ----------------------------------------------------------------- outils

    private MailAccount require(long id) {
        return accounts.findById(id).orElseThrow(() -> new NotFoundException("Boîte mail introuvable : " + id));
    }

    private MailMessage requireMail(long id) {
        return messages.findById(id).orElseThrow(() -> new NotFoundException("Mail introuvable : " + id));
    }

    private Checked check(AccountRequest r, Long id) {
        if (r == null) {
            throw new IllegalArgumentException("Requête vide");
        }
        String name = required(r.name(), "Le nom de la boîte");
        if (name.length() > 100) {
            throw new IllegalArgumentException("Le nom de la boîte ne doit pas dépasser 100 caractères");
        }
        boolean taken = id == null ? accounts.existsByNameIgnoreCase(name) : accounts.existsByNameIgnoreCaseAndIdNot(name, id);
        if (taken) {
            throw new ConflictException("Une boîte porte déjà ce nom : " + name);
        }
        String host = required(r.host(), "Le serveur IMAP");
        int port = r.port() == null ? 993 : r.port();
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port invalide : " + port);
        }
        String username = required(r.username(), "L'identifiant");
        String folder = SearchCriteria.blankToNull(r.folder());
        String password = r.password() == null || r.password().isBlank() ? null : r.password().strip();
        List<String> senders = SearchCriteria.clean(r.senderFilter()).stream().map(String::toLowerCase).distinct().toList();
        return new Checked(name, host, port, r.ssl() == null || r.ssl(), username, password,
                folder == null ? "INBOX" : folder, senders);
    }

    private static void apply(MailAccount account, Checked c) {
        account.setName(c.name());
        account.setHost(c.host());
        account.setPort(c.port());
        account.setSsl(c.ssl());
        account.setUsername(c.username());
        account.setFolder(c.folder());
        account.setSenderFilter(c.senders());
    }

    private static String required(String value, String label) {
        String clean = SearchCriteria.blankToNull(value);
        if (clean == null) {
            throw new IllegalArgumentException(label + " est obligatoire");
        }
        return clean;
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private record Checked(String name, String host, int port, boolean ssl, String username, String password,
                           String folder, List<String> senders) {
    }
}
