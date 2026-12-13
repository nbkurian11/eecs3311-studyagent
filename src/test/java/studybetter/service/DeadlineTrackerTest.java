package studybetter.service;

import org.junit.jupiter.api.Test;
import studybetter.TestData;
import studybetter.domain.AssessmentItem;
import studybetter.domain.Course;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DeadlineTrackerTest extends TestData {
    private static final LocalDate TODAY = LocalDate.of(2030, 4, 10);

    @Test
    void partitionsOverdueDueSoonUpcomingAndUndatedWithInclusiveSevenDayBoundary() {
        Course a = addCourse("EECS3311");
        Course b = addCourse("EECS3411");
        AssessmentItem overdue = item(a, "Past", TODAY.minusDays(1));
        AssessmentItem today = item(a, "Today", TODAY);
        AssessmentItem boundary = item(a, "Boundary", TODAY.plusDays(7));
        AssessmentItem later = item(b, "Later", TODAY.plusDays(8));
        AssessmentItem undated = item(b, "No date", null);
        DeadlineTracker tracker = new DeadlineTracker(() -> TODAY);

        assertEquals(List.of(overdue), items(tracker.getOverdue()));
        assertEquals(List.of(today, boundary, later), items(tracker.getUpcoming(null)));
        assertEquals(List.of(today, boundary), items(tracker.getDueSoon()));
        assertEquals(List.of(undated), items(tracker.getUndated()));
    }

    @Test
    void filtersByCourseCodeCaseInsensitively() {
        Course a = addCourse("EECS3311");
        Course b = addCourse("EECS3411");
        AssessmentItem first = item(a, "A", TODAY.plusDays(1));
        item(b, "B", TODAY.plusDays(1));

        assertEquals(List.of(first), items(new DeadlineTracker(() -> TODAY).getUpcoming("eecs3311")));
        assertTrue(new DeadlineTracker(() -> TODAY).getUpcoming("NOPE").isEmpty());
    }

    @Test
    void markCompleteRemovesItemFromOpenListsAndAddsItToCompleted() {
        Course course = addCourse("EECS3311");
        AssessmentItem item = item(course, "Project", TODAY.minusDays(2));
        DeadlineTracker tracker = new DeadlineTracker(() -> TODAY);

        tracker.markComplete(item.getId());

        assertTrue(tracker.getOverdue().isEmpty());
        assertTrue(tracker.getUndated().isEmpty());
        assertEquals(List.of(item), items(tracker.getCompleted(null)));
        assertThrows(IllegalArgumentException.class, () -> tracker.markComplete("missing"));
    }

    @Test
    void rejectsNegativeDueSoonWindow() {
        DeadlineTracker tracker = new DeadlineTracker(() -> TODAY);
        assertThrows(IllegalArgumentException.class, () -> tracker.setDueSoonDays(-1));
    }

    private static AssessmentItem item(Course course, String title, LocalDate due) {
        AssessmentItem item = new AssessmentItem(title, due, 10);
        course.addItem(item);
        return item;
    }

    private static List<AssessmentItem> items(List<DeadlineTracker.Deadline> deadlines) {
        return deadlines.stream().map(DeadlineTracker.Deadline::item).toList();
    }
}
