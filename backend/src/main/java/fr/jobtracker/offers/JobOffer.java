package fr.jobtracker.offers;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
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
import org.hibernate.annotations.ColumnTransformer;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Offre d'emploi importée (V1 : recherche web par Claude, JSON collé dans l'appli). */
@Entity
@Table(name = "job_offer")
public class JobOffer {

    /** Origine de l'offre. V1 : uniquement la recherche web par Claude. */
    public static final String SOURCE_CLAUDE_SEARCH = "CLAUDE_SEARCH";
    /** Offre extraite d'un mail d'alerte (LinkedIn, Indeed...). */
    public static final String SOURCE_MAIL_ALERT = "MAIL_ALERT";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "search_id")
    private Long searchId;

    @Column(name = "mail_message_id")
    private Long mailMessageId;

    @Column(nullable = false, length = 30)
    private String source;

    @Column(nullable = false)
    private String title;

    private String company;

    private String location;

    @Column(name = "contract_type", length = 20)
    private String contractType;

    private String remote;

    @Column(name = "salary_min")
    private Integer salaryMin;

    @Column(name = "salary_max")
    private Integer salaryMax;

    @Column(name = "salary_text")
    private String salaryText;

    @Convert(converter = StringListConverter.class)
    private List<String> technologies = List.of();

    @Column(name = "experience_required")
    private String experienceRequired;

    private String summary;

    private String url;

    private String site;

    @Column(name = "published_on")
    private LocalDate publishedOn;

    @Column(name = "match_score")
    private Short matchScore;

    @Column(name = "match_reason")
    private String matchReason;

    @Column(name = "to_verify", nullable = false)
    private boolean toVerify;

    @Column(name = "verify_note")
    private String verifyNote;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OfferStatus status = OfferStatus.SPOTTED;

    @Column(length = 1)
    private String priority;

    private String notes;

    @Column(name = "dedup_key", nullable = false, length = 1000)
    private String dedupKey;

    /** Objet JSON reçu, converti en JSONB à l'écriture. */
    @Column(columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String raw;

    @Version
    @Column(nullable = false)
    private Integer version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected JobOffer() {
    }

    public JobOffer(String source, String title, String dedupKey) {
        this.source = source;
        this.title = title;
        this.dedupKey = dedupKey;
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

    public Long getSearchId() {
        return searchId;
    }

    public void setSearchId(Long searchId) {
        this.searchId = searchId;
    }

    public Long getMailMessageId() {
        return mailMessageId;
    }

    public void setMailMessageId(Long mailMessageId) {
        this.mailMessageId = mailMessageId;
    }

    public String getSource() {
        return source;
    }

    public String getTitle() {
        return title;
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getContractType() {
        return contractType;
    }

    public void setContractType(String contractType) {
        this.contractType = contractType;
    }

    public String getRemote() {
        return remote;
    }

    public void setRemote(String remote) {
        this.remote = remote;
    }

    public Integer getSalaryMin() {
        return salaryMin;
    }

    public void setSalaryMin(Integer salaryMin) {
        this.salaryMin = salaryMin;
    }

    public Integer getSalaryMax() {
        return salaryMax;
    }

    public void setSalaryMax(Integer salaryMax) {
        this.salaryMax = salaryMax;
    }

    public String getSalaryText() {
        return salaryText;
    }

    public void setSalaryText(String salaryText) {
        this.salaryText = salaryText;
    }

    public List<String> getTechnologies() {
        return technologies;
    }

    public void setTechnologies(List<String> technologies) {
        this.technologies = technologies == null ? List.of() : List.copyOf(technologies);
    }

    public String getExperienceRequired() {
        return experienceRequired;
    }

    public void setExperienceRequired(String experienceRequired) {
        this.experienceRequired = experienceRequired;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getSite() {
        return site;
    }

    public void setSite(String site) {
        this.site = site;
    }

    public LocalDate getPublishedOn() {
        return publishedOn;
    }

    public void setPublishedOn(LocalDate publishedOn) {
        this.publishedOn = publishedOn;
    }

    public Short getMatchScore() {
        return matchScore;
    }

    public void setMatchScore(Short matchScore) {
        this.matchScore = matchScore;
    }

    public String getMatchReason() {
        return matchReason;
    }

    public void setMatchReason(String matchReason) {
        this.matchReason = matchReason;
    }

    public boolean isToVerify() {
        return toVerify;
    }

    public void setToVerify(boolean toVerify) {
        this.toVerify = toVerify;
    }

    public String getVerifyNote() {
        return verifyNote;
    }

    public void setVerifyNote(String verifyNote) {
        this.verifyNote = verifyNote;
    }

    public OfferStatus getStatus() {
        return status;
    }

    public void setStatus(OfferStatus status) {
        this.status = status;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getDedupKey() {
        return dedupKey;
    }

    public String getRaw() {
        return raw;
    }

    public void setRaw(String raw) {
        this.raw = raw;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
