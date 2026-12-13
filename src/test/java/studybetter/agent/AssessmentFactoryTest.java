package studybetter.agent;

import org.junit.jupiter.api.Test;
import studybetter.domain.MockExam;
import studybetter.domain.PracticeAssessment;
import studybetter.domain.PracticeSettings;
import studybetter.domain.Quiz;

import static org.junit.jupiter.api.Assertions.*;

class AssessmentFactoryTest {
    @Test
    void createsQuizAndMockExamAliasesCaseInsensitively() {
        assertInstanceOf(Quiz.class, AssessmentFactory.create(" QUIZ ", new PracticeSettings("EECS3311")));
        assertInstanceOf(MockExam.class, AssessmentFactory.create("mock-exam", new PracticeSettings("EECS3311")));
        assertInstanceOf(MockExam.class, AssessmentFactory.create("mock", new PracticeSettings("EECS3311")));
        assertInstanceOf(MockExam.class, AssessmentFactory.create("mockexam", new PracticeSettings("EECS3311")));
    }

    @Test
    void rejectsNullAndUnknownPracticeTypes() {
        assertThrows(IllegalArgumentException.class, () -> AssessmentFactory.create(null, new PracticeSettings("EECS3311")));
        assertThrows(IllegalArgumentException.class, () -> AssessmentFactory.create("flashcards", new PracticeSettings("EECS3311")));
    }
}
