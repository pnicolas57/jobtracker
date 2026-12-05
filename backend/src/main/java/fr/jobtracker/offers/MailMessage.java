package fr.jobtracker.offers;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

/** Mail d'alerte relevé dans une boîte : texte nettoyé (liens conservés), à transformer en offres. */
@Entity
@Table(name = "mail_message")
public class MailMessage {

    /** Étape de traitement d'un mail d'alerte. */
    public enum Status {
        /** À traiter : sera mis dans le prochain prompt d'extraction */
        PENDING,
        /** Offres extraites et importées */
        PROCESSED,
        /** Écarté à la main */
        IGNORED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "dedup_key", nullable = false, length = 1000)
    private String dedupKey;

    private String sender;

    private String subject;

    @Column(name = "received_at")
    private Instant receivedAt;

    @Column(nullable = false)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.PENDING;

    @Version
    @Column(nullable = false)
    private Integer version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MailMessage() {
    }

    public MailMessage(Long accountId, String dedupKey, String sender, String subject, Instant receivedAt, String body) {
        this.accountId = accountId;
        this.dedupKey = dedupKey;
        this.sender = sender;
        this.subject = subject;
        this.receivedAt = receivedAt;
        this.body = body;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getAccountId() {
        return accountId;
    }

    public String getDedupKey() {
        return dedupKey;
    }

    public String getSender() {
        return sender;
    }

    public String getSubject() {
        return subject;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public String getBody() {
        return body;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
