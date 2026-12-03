package fr.jobtracker.cv.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.List;

/**
 * Contenu du CV dans une langue donnée.
 */
@Entity
@Table(name = "profile")
public class Profile extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "person_id")
    private Person person;

    /** Code ISO 639-1 (colonne CHAR(2)). */
    @Column(nullable = false, length = 2)
    private String language = "fr";

    @Column(nullable = false)
    private String label;

    @Column(nullable = false)
    private String headline;

    /** Accroche, en Markdown minimal (**gras**). */
    private String summary;

    private String availability;

    @Column(name = "is_default", nullable = false)
    private boolean defaultProfile;

    @OneToMany(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder")
    private List<SkillCategory> skillCategories = new ArrayList<>();

    @OneToMany(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder")
    private List<SpokenLanguage> spokenLanguages = new ArrayList<>();

    @OneToMany(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder")
    private List<Experience> experiences = new ArrayList<>();

    @OneToMany(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder")
    private List<Education> educations = new ArrayList<>();

    public void addSkillCategory(SkillCategory category) {
        category.setProfile(this);
        category.setDisplayOrder(skillCategories.size());
        skillCategories.add(category);
    }

    public void addSpokenLanguage(SpokenLanguage spokenLanguage) {
        spokenLanguage.setProfile(this);
        spokenLanguage.setDisplayOrder(spokenLanguages.size());
        spokenLanguages.add(spokenLanguage);
    }

    public void addExperience(Experience experience) {
        experience.setProfile(this);
        experience.setDisplayOrder(experiences.size());
        experiences.add(experience);
    }

    public void addEducation(Education education) {
        education.setProfile(this);
        education.setDisplayOrder(educations.size());
        educations.add(education);
    }

    public Person getPerson() {
        return person;
    }

    void setPerson(Person person) {
        this.person = person;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getHeadline() {
        return headline;
    }

    public void setHeadline(String headline) {
        this.headline = headline;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getAvailability() {
        return availability;
    }

    public void setAvailability(String availability) {
        this.availability = availability;
    }

    public boolean isDefaultProfile() {
        return defaultProfile;
    }

    public void setDefaultProfile(boolean defaultProfile) {
        this.defaultProfile = defaultProfile;
    }

    public List<SkillCategory> getSkillCategories() {
        return skillCategories;
    }

    public List<SpokenLanguage> getSpokenLanguages() {
        return spokenLanguages;
    }

    public List<Experience> getExperiences() {
        return experiences;
    }

    public List<Education> getEducations() {
        return educations;
    }
}
