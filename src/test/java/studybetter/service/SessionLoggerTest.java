package studybetter.service;

import org.junit.jupiter.api.Test;
import studybetter.TestData;
import studybetter.domain.StudySession;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class SessionLoggerTest extends TestData {
    @Test
    void recordsDurationAndRejectsInvalidSessionTransitions() {
        var course = addCourse("EECS3311");
        AtomicReference<LocalDateTime> clock = new AtomicReference<>(LocalDateTime.of(2030, 1, 1, 9, 0));
        SessionLogger logger = new SessionLogger(clock::get);
        assertThrows(IllegalStateException.class, logger::end);
        assertThrows(IllegalArgumentException.class, () -> logger.start("unknown", "Observer"));

        StudySession active = logger.start(course.getId(), "Observer pattern");
        assertTrue(active.isActive());
        assertThrows(IllegalStateException.class, () -> logger.start(course.getId(), "second"));
        clock.set(clock.get().plusMinutes(95));
        StudySession finished = logger.end();

        assertFalse(finished.isActive());
        assertEquals(95, finished.getMinutes());
        assertEquals(95, logger.totalMinutes(course.getId()));
        assertTrue(logger.getActiveSession().isEmpty());
    }

    @Test
    void sixHoursIsAllowedButMoreThanSixHoursNeedsConfirmation() {
        var course = addCourse("EECS3311");
        LocalDateTime start = LocalDateTime.of(2030, 1, 1, 9, 0);
        SessionLogger logger = new SessionLogger(() -> start);

        StudySession exactlySix = logger.addPastSession(course.getId(), "six hours", start, start.plusHours(6));
        StudySession overSix = logger.addPastSession(course.getId(), "over six", start, start.plusHours(6).plusMinutes(1));

        assertFalse(logger.needsConfirmation(exactlySix));
        assertTrue(logger.needsConfirmation(overSix));
    }

    @Test
    void rejectsEndBeforeStartForPastSession() {
        var course = addCourse("EECS3311");
        LocalDateTime start = LocalDateTime.of(2030, 1, 1, 9, 0);
        SessionLogger logger = new SessionLogger(() -> start);
        assertThrows(IllegalArgumentException.class,
                () -> logger.addPastSession(course.getId(), "bad", start, start.minusMinutes(1)));
    }
}
