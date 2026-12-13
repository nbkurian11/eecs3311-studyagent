package studybetter.agent;

import org.junit.jupiter.api.Test;
import studybetter.TestData;
import studybetter.domain.AssessmentItem;
import studybetter.domain.ConceptMastery;
import studybetter.domain.Course;
import studybetter.domain.StudyPriority;
import studybetter.domain.StudyTask;
import studybetter.service.DeadlineTracker;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PlanSchedulerTest extends TestData {
    @Test
    void ranksUrgencyAndProgressBoostsAndDropsOutsideHorizon() {
        LocalDate today = LocalDate.of(2030, 4, 10);
        Course course = new Course("EECS3311", "Software Design", "F26");
        ConceptMastery weak = new ConceptMastery(course.getId(), "Observer");
        weak.record(0.2);
        List<DeadlineTracker.Deadline> deadlines = List.of(
                deadline(course, "Today", today, 20),
                deadline(course, "Horizon", today.plusDays(21), 100),
                deadline(course, "Too late", today.plusDays(22), 100),
                deadline(course, "Past", today.minusDays(1), 100));
        ProgressTool.CourseProgress progress = new ProgressTool.CourseProgress(course, 65.0, List.of(weak), 20);

        List<StudyPriority> ranked = PlanScheduler.rank(deadlines, List.of(progress), today);

        assertEquals(3, ranked.size()); // two deadlines in range and one weak-topic priority
        assertEquals("Today", ranked.getFirst().title());
        assertEquals(231.0, ranked.getFirst().score(), 1e-9); // 20*7 boosted for weak topic, grade, and recent study
        assertTrue(ranked.stream().noneMatch(p -> p.title().equals("Too late") || p.title().equals("Past")));
        assertTrue(ranked.stream().anyMatch(p -> p.title().equals("Review Observer")));
    }

    @Test
    void fallbackScheduleRespectsDailyLimitAndAssessmentCutoff() {
        LocalDate start = LocalDate.of(2030, 4, 10);
        StudyPriority urgent = new StudyPriority("EECS3311", "Project", start.plusDays(2), 35, 100, "near due");
        StudyPriority later = new StudyPriority("EECS3311", "Final", start.plusDays(7), 30, 40, "later due");
        StudyPriority weak = new StudyPriority("EECS3311", "Review Observer", null, 0, 10, "weak topic");

        List<StudyTask> tasks = PlanScheduler.fallbackSchedule(List.of(urgent, later, weak), Map.of("EECS3311", List.of("Observer")), start, 7, 90);

        assertFalse(tasks.isEmpty());
        Map<LocalDate, Integer> minutesPerDay = new HashMap<>();
        tasks.forEach(t -> minutesPerDay.merge(t.date(), t.minutes(), Integer::sum));
        assertTrue(minutesPerDay.values().stream().allMatch(minutes -> minutes <= 90));
        assertTrue(tasks.stream().allMatch(t -> !t.date().isBefore(start) && !t.date().isAfter(start.plusDays(6))));
        assertTrue(tasks.stream().filter(t -> t.description().contains("Project"))
                .allMatch(t -> !t.date().isAfter(start.plusDays(1))));
        assertTrue(tasks.stream().allMatch(t -> t.minutes() >= PlanScheduler.MIN_BLOCK));
    }

    @Test
    void fallbackScheduleHandlesOneMinimumSizedDay() {
        LocalDate start = LocalDate.of(2030, 4, 10);
        StudyPriority priority = new StudyPriority("EECS3311", "Project", start, 20, 10, "due today");
        List<StudyTask> tasks = PlanScheduler.fallbackSchedule(List.of(priority), Map.of(), start, 1, 15);
        assertEquals(1, tasks.size());
        assertEquals(15, tasks.getFirst().minutes());
    }

    @Test
    void fitToDailyLimitShortensAndDropsTooSmallRemainders() {
        LocalDate date = LocalDate.of(2030, 4, 10);
        int[] cut = {0};
        List<StudyTask> fitted = PlanScheduler.fitToDailyLimit(List.of(
                new StudyTask(date, "EECS3311", "A", 60, ""),
                new StudyTask(date, "EECS3311", "B", 45, ""),
                new StudyTask(date, "EECS3311", "C", 10, "")), 90, cut);

        assertEquals(2, fitted.size());
        assertEquals(30, fitted.get(1).minutes());
        assertEquals(25, cut[0]);
        assertEquals(90, fitted.stream().mapToInt(StudyTask::minutes).sum());
    }

    private static DeadlineTracker.Deadline deadline(Course course, String title, LocalDate date, double weight) {
        return new DeadlineTracker.Deadline(course, new AssessmentItem(title, date, weight));
    }
}
