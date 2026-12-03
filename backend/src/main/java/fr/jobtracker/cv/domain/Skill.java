package fr.jobtracker.cv.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.List;

/**
 * Compétence d'une catégorie.
 */
@Entity
@Table(name = "skill")
public class Skill extends OrderedItem {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private SkillCategory category;

    @Column(nullable = false)
    private String name;

    /** Niveau optionnel de 1 à 5 (SMALLINT). */
    private Short level;

    /** Tableau PostgreSQL TEXT[]. */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false)
    private List<String> tags = new ArrayList<>();

    protected Skill() {
    }

    public Skill(String name) {
        this.name = name;
    }

    public SkillCategory getCategory() {
        return category;
    }

    void setCategory(SkillCategory category) {
        this.category = category;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Short getLevel() {
        return level;
    }

    public void setLevel(Short level) {
        this.level = level;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
    }
}
