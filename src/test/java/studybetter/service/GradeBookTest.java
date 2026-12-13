package studybetter.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import studybetter.TestData;
import studybetter.domain.AssessmentItem;
import studybetter.domain.Course;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class GradeBookTest extends TestData {
    @Test
    void calculatesWeightedGradeFromGradedItemsOnly() {
        Course course = addCourse("EECS3311");
        AssessmentItem lab = new AssessmentItem("Labs", null, 30);
        AssessmentItem exam = new AssessmentItem("Exam", null, 70);
        course.addItem(lab);
        course.addItem(exam);
        GradeBook grades = new GradeBook();

        grades.enterGrade(lab.getId(), 80, 100);
        grades.enterGrade(exam.getId(), 40, 50);

        assertEquals(80.0, grades.currentGrade(course.getId()).orElseThrow(), 1e-9);
    }

    @Test
    void requiredScoreUsesRemainingWeightAndReportsUnreachableTarget() {
        Course course = addCourse("EECS3311");
        AssessmentItem done = new AssessmentItem("Midterm", null, 40);
        course.addItem(done);
        course.addItem(new AssessmentItem("Final", null, 60));
        GradeBook grades = new GradeBook();
        grades.enterGrade(done.getId(), 80, 100);

        GradeBook.RequiredScore reachable = grades.requiredScore(course.getId(), 75);
        assertEquals(71.6666667, reachable.neededPercent(), 1e-6);
        assertTrue(reachable.achievable());

        GradeBook.RequiredScore unreachable = grades.requiredScore(course.getId(), 100);
        assertEquals(113.3333333, unreachable.neededPercent(), 1e-6);
        assertFalse(unreachable.achievable());
    }

    @Test
    void currentGradeIsEmptyUntilAnyAssessmentIsGraded() {
        Course course = addCourse("EECS3311");
        course.addItem(new AssessmentItem("Exam", null, 100));
        assertTrue(new GradeBook().currentGrade(course.getId()).isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"-1,100", "101,100", "1,0"})
    void rejectsInvalidMarks(double score, double outOf) {
        Course course = addCourse("EECS3311");
        AssessmentItem item = new AssessmentItem("Exam", LocalDate.now(), 100);
        course.addItem(item);

        assertThrows(IllegalArgumentException.class,
                () -> new GradeBook().enterGrade(item.getId(), score, outOf));
    }

    @Test
    void requiredScoreReportsMissingWeightsAndNoRemainingItems() {
        Course course = addCourse("EECS3311");
        GradeBook grades = new GradeBook();
        assertThrows(IllegalStateException.class, () -> grades.requiredScore(course.getId(), 80));

        AssessmentItem item = new AssessmentItem("Exam", null, 100);
        course.addItem(item);
        grades.enterGrade(item.getId(), 90, 100);
        assertThrows(IllegalStateException.class, () -> grades.requiredScore(course.getId(), 80));
    }

    @Test
    void rejectsUnknownAssessmentId() {
        addCourse("EECS3311");
        assertThrows(IllegalArgumentException.class,
                () -> new GradeBook().enterGrade("missing", 10, 20));
    }
}
