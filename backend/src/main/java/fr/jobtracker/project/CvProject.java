package fr.jobtracker.project;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

/**
 * Projet de CV : un nom, le PDF source (optionnel) ; le contenu courant est dans les tables du CV
 * (person.project_id) et les versions dans cv_version.
 */
@Entity
@Table(name = "cv_project")
public class CvProject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    /** PDF d'origine, conservé pour mémoire (chargé seulement à la demande). */
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "source_pdf")
    private byte[] sourcePdf;

    @Column(name = "source_pdf_name")
    private String sourcePdfName;

    @Version
    @Column(nullable = false)
    private Integer version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CvProject() {
    }

    public CvProject(String name) {
        this.name = name;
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

    /** Signale une modification du contenu (met à jour la date de modification). */
    public void touch() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public byte[] getSourcePdf() {
        return sourcePdf;
    }

    public void setSourcePdf(byte[] sourcePdf) {
        this.sourcePdf = sourcePdf;
    }

    public String getSourcePdfName() {
        return sourcePdfName;
    }

    public void setSourcePdfName(String sourcePdfName) {
        this.sourcePdfName = sourcePdfName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
