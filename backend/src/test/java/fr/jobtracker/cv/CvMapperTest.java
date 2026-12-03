package fr.jobtracker.cv;

import fr.jobtracker.TestData;
import fr.jobtracker.cv.document.CvDocument;
import fr.jobtracker.cv.document.CvDocumentValidator;
import fr.jobtracker.cv.domain.Person;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CvMapperTest {

    private final CvMapper mapper = new CvMapper();

    @Test
    void allerRetourSansPerte() {
        CvDocument original = new CvDocumentValidator().validateOrThrow(TestData.document());

        Person person = mapper.toEntity(original, 7L);
        CvDocument back = mapper.toDocument(person);

        assertThat(person.getProjectId()).isEqualTo(7L);
        assertThat(back).isEqualTo(original);
    }
}
