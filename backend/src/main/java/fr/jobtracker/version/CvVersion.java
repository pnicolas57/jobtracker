package fr.jobtracker.version;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnTransformer;

import java.time.Instant;

/** Instantané figé du contenu d'un projet (cv.json en JSONB) et de la photo du moment. */
@Entity
@Table(name = "cv_version")
public class CvVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(nullable = false, length = 150)
    private String label;

    /** JSON texte, converti en JSONB à l'écriture. */
    @Basic(fetch = FetchType.LAZY)
    @Column(nullable = false, columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String content;

    @Basic(fetch = FetchType.LAZY)
    private byte[] photo;

    @Column(name = "photo_content_type")
    private String photoContentType;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CvVersion() {
    }

    public CvVersion(Long projectId, String label, String content, byte[] photo, String photoContentType) {
        this.projectId = projectId;
        this.label = label;
        this.content = content;
        this.photo = photo;
        this.photoContentType = photoContentType;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getContent() {
        return content;
    }

    public byte[] getPhoto() {
        return photo;
    }

    public String getPhotoContentType() {
        return photoContentType;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
