package studybetter.service;

import org.junit.jupiter.api.Test;
import studybetter.TestData;
import studybetter.domain.ConceptMastery;
import studybetter.domain.GradeResult;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MasteryTrackerTest extends TestData {
    @Test
    void updatesPartialCreditWithRecentResultWeightAndLabel() {
        var course = addCourse("EECS3311");
        MasteryTracker tracker = new MasteryTracker();
        tracker.update(new GradeResult(course.getId(), List.of(
                new GradeResult.QuestionResult("Observer", true, "ok"),
                new GradeResult.QuestionResult("Observer", "Observer", "partial", "model", 0.5, 1, "partial", false),
                GradeResult.QuestionResult.pending("pending", "Observer", "answer", "model", 1, "later"),
                new GradeResult.QuestionResult(null, true, "untagged"))));

        ConceptMastery mastery = tracker.getMastery(course.getId()).getFirst();
        assertEquals(2, mastery.getAttempts());
        assertEquals(0.85, mastery.getLevel(), 1e-9);
        assertEquals("Strong", mastery.getLabel());
    }

    @Test
    void sortsWeakestFirstAndFiltersOtherCourses() {
        var a = addCourse("EECS3311");
        var b = addCourse("EECS3411");
        MasteryTracker tracker = new MasteryTracker();
        tracker.update(new GradeResult(a.getId(), List.of(new GradeResult.QuestionResult("Observer", false, "wrong"))));
        tracker.update(new GradeResult(a.getId(), List.of(new GradeResult.QuestionResult("Facade", true, "ok"))));
        tracker.update(new GradeResult(b.getId(), List.of(new GradeResult.QuestionResult("Other", false, "wrong"))));

        assertEquals(List.of("Observer", "Facade"), tracker.getMastery(a.getId()).stream().map(ConceptMastery::getTopic).toList());
        assertEquals(List.of("Observer"), tracker.getWeakConcepts(a.getId()).stream().map(ConceptMastery::getTopic).toList());
        assertEquals(1, tracker.getMastery(b.getId()).size());
    }

    @Test
    void masteryLabelsCoverUntestedWeakDevelopingAndStrongBoundaries() {
        ConceptMastery mastery = new ConceptMastery("course", "topic");
        assertEquals("Untested", mastery.getLabel());
        mastery.record(0.499);
        assertEquals("Weak", mastery.getLabel());

        ConceptMastery developing = new ConceptMastery("course", "topic");
        developing.record(0.5);
        assertEquals("Developing", developing.getLabel());
        developing.record(1.0); // 0.7 * .5 + 0.3 * 1 = .65
        assertEquals("Developing", developing.getLabel());

        ConceptMastery strong = new ConceptMastery("course", "topic");
        strong.record(0.8);
        assertEquals("Strong", strong.getLabel());
    }

    @Test
    void resetKeepsTopicButClearsAttemptsAndLevel() {
        var course = addCourse("EECS3311");
        MasteryTracker tracker = new MasteryTracker();
        tracker.update(new GradeResult(course.getId(), List.of(new GradeResult.QuestionResult("Observer", false, "wrong"))));
        tracker.reset(course.getId(), "observer");

        ConceptMastery mastery = tracker.getMastery(course.getId()).getFirst();
        assertEquals(0, mastery.getAttempts());
        assertEquals("Untested", mastery.getLabel());
    }
}
