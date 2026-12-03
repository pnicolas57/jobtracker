package fr.jobtracker.cv;

import fr.jobtracker.cv.document.CvDocument;
import fr.jobtracker.cv.domain.ContractType;
import fr.jobtracker.cv.domain.DatePrecision;
import fr.jobtracker.cv.domain.Education;
import fr.jobtracker.cv.domain.EducationType;
import fr.jobtracker.cv.domain.Experience;
import fr.jobtracker.cv.domain.ExperienceItem;
import fr.jobtracker.cv.domain.OrderedItem;
import fr.jobtracker.cv.domain.Person;
import fr.jobtracker.cv.domain.Profile;
import fr.jobtracker.cv.domain.Skill;
import fr.jobtracker.cv.domain.SkillCategory;
import fr.jobtracker.cv.domain.SpokenLanguage;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;

/**
 * Conversion {@link CvDocument} (cv.json) ↔ entités. Un projet contient une personne et un profil
 * (le profil par défaut) ; « visible » correspond à la colonne {@code active}.
 */
@Component
public class CvMapper {

    public static final String DEFAULT_PROFILE_LABEL = "CV principal";

    /** Construit une nouvelle personne (non persistée) à partir d'un document normalisé et validé. */
    public Person toEntity(CvDocument doc, Long projectId) {
        Person person = new Person();
        person.setProjectId(projectId);
        CvDocument.PersonData p = doc.person();
        person.setFirstName(p.firstName());
        person.setLastName(p.lastName());
        person.setEmail(p.email());
        person.setPhone(p.phone());
        person.setCity(p.city());
        person.setLinkedinUrl(p.linkedinUrl());
        person.setGithubUrl(p.githubUrl());
        person.setWebsiteUrl(p.websiteUrl());

        Profile profile = new Profile();
        profile.setLanguage(doc.profile().language());
        profile.setLabel(DEFAULT_PROFILE_LABEL);
        profile.setDefaultProfile(true);
        profile.setHeadline(doc.profile().headline());
        profile.setSummary(doc.profile().summary());
        profile.setAvailability(doc.profile().availability());
        person.addProfile(profile);

        for (CvDocument.SkillCategoryData c : doc.skillCategories()) {
            SkillCategory category = new SkillCategory(c.name());
            category.setActive(c.visible());
            for (String name : c.skills()) {
                category.addSkill(new Skill(name));
            }
            profile.addSkillCategory(category);
        }
        for (CvDocument.LanguageData l : doc.languages()) {
            SpokenLanguage language = new SpokenLanguage(l.name(), l.level());
            language.setCefrLevel(l.cefr());
            language.setActive(l.visible());
            profile.addSpokenLanguage(language);
        }
        for (CvDocument.ExperienceData e : doc.experiences()) {
            Experience experience = new Experience();
            experience.setJobTitle(e.jobTitle());
            experience.setCompany(e.company());
            experience.setLocation(e.location());
            experience.setTeamName(e.teamName());
            experience.setTeamSize(e.teamSize() == null ? null : e.teamSize().shortValue());
            experience.setContext(e.context());
            experience.setContractType(e.contractType() == null ? null : ContractType.valueOf(e.contractType()));
            experience.setStartDate(YearMonth.parse(e.start()).atDay(1));
            experience.setEndDate(e.end() == null ? null : YearMonth.parse(e.end()).atDay(1));
            experience.setActive(e.visible());
            for (CvDocument.ItemData i : e.items()) {
                ExperienceItem item = new ExperienceItem(i.text());
                item.setActive(i.visible());
                experience.addItem(item);
            }
            profile.addExperience(experience);
        }
        for (CvDocument.EducationData ed : doc.educations()) {
            Education education = new Education();
            education.setType(EducationType.valueOf(ed.type()));
            education.setTitle(ed.title());
            education.setInstitution(ed.institution());
            education.setDescription(ed.description());
            if (ed.date() != null && ed.date().length() == 4) {
                education.setEndDate(LocalDate.of(Integer.parseInt(ed.date()), 1, 1));
                education.setDatePrecision(DatePrecision.YEAR);
            } else if (ed.date() != null) {
                education.setEndDate(YearMonth.parse(ed.date()).atDay(1));
                education.setDatePrecision(DatePrecision.MONTH);
            }
            education.setActive(ed.visible());
            profile.addEducation(education);
        }
        return person;
    }

    /** Document complet (éléments masqués compris) à partir d'une personne et de son profil par défaut. */
    public CvDocument toDocument(Person person) {
        Profile profile = defaultProfile(person);
        return new CvDocument(
                CvDocument.CURRENT_SCHEMA_VERSION,
                new CvDocument.PersonData(person.getFirstName(), person.getLastName(), person.getEmail(),
                        person.getPhone(), person.getCity(), person.getLinkedinUrl(), person.getGithubUrl(),
                        person.getWebsiteUrl()),
                new CvDocument.ProfileData(profile.getLanguage(), profile.getHeadline(), profile.getSummary(),
                        profile.getAvailability()),
                sorted(profile.getSkillCategories()).stream()
                        .map(c -> new CvDocument.SkillCategoryData(c.getName(),
                                sorted(c.getSkills()).stream().filter(OrderedItem::isActive).map(Skill::getName).toList(),
                                c.isActive()))
                        .toList(),
                sorted(profile.getSpokenLanguages()).stream()
                        .map(l -> new CvDocument.LanguageData(l.getName(), l.getLevelLabel(), l.getCefrLevel(), l.isActive()))
                        .toList(),
                sorted(profile.getExperiences()).stream()
                        .map(e -> new CvDocument.ExperienceData(e.getJobTitle(), e.getCompany(), e.getLocation(),
                                e.getTeamName(), e.getTeamSize() == null ? null : e.getTeamSize().intValue(),
                                e.getContext(), e.getContractType() == null ? null : e.getContractType().name(),
                                YearMonth.from(e.getStartDate()).toString(),
                                e.getEndDate() == null ? null : YearMonth.from(e.getEndDate()).toString(),
                                sorted(e.getItems()).stream()
                                        .map(i -> new CvDocument.ItemData(i.getContent(), i.isActive())).toList(),
                                e.isActive()))
                        .toList(),
                sorted(profile.getEducations()).stream()
                        .map(ed -> new CvDocument.EducationData(ed.getType().name(), ed.getTitle(),
                                ed.getInstitution(), ed.getDescription(), educationDate(ed), ed.isActive()))
                        .toList());
    }

    public static Profile defaultProfile(Person person) {
        return person.getProfiles().stream()
                .filter(Profile::isDefaultProfile)
                .findFirst()
                .orElseGet(() -> person.getProfiles().getFirst());
    }

    private static String educationDate(Education ed) {
        LocalDate date = ed.getEndDate() != null ? ed.getEndDate() : ed.getStartDate();
        if (date == null) {
            return null;
        }
        return ed.getDatePrecision() == DatePrecision.MONTH
                ? YearMonth.from(date).toString()
                : String.valueOf(date.getYear());
    }

    private static <T extends OrderedItem> List<T> sorted(List<T> items) {
        return items.stream().sorted(Comparator.comparingInt(OrderedItem::getDisplayOrder)).toList();
    }
}
