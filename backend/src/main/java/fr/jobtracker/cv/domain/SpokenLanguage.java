package fr.jobtracker.cv.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Langue parlée : "Anglais" + "courant" (+ niveau CECRL optionnel).
 */
@Entity
@Table(name = "spoken_language")
public class SpokenLanguage extends OrderedItem {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_id")
    private Profile profile;

    @Column(nullable = false)
    private String name;

    @Column(name = "level_label", nullable = false)
    private String levelLabel;

    /** A1 à C2, optionnel. */
    @Column(name = "cefr_level")
    private String cefrLevel;

    protected SpokenLanguage() {
    }

    public SpokenLanguage(String name, String levelLabel) {
        this.name = name;
        this.levelLabel = levelLabel;
    }

    public Profile getProfile() {
        return profile;
    }

    void setProfile(Profile profile) {
        this.profile = profile;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getLevelLabel() {
        return levelLabel;
    }

    public void setLevelLabel(String levelLabel) {
        this.levelLabel = levelLabel;
    }

    public String getCefrLevel() {
        return cefrLevel;
    }

    public void setCefrLevel(String cefrLevel) {
        this.cefrLevel = cefrLevel;
    }
}
