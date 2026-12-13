package studybetter.agent;

import org.junit.jupiter.api.Test;
import studybetter.TestData;
import studybetter.controller.AgentController;
import studybetter.domain.Explanation;
import studybetter.llm.LLMClient;
import studybetter.llm.MockLLMClient;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class RequestRouterParsingRegressionTest extends TestData {

    @Test
    void parsesJsonInsideMarkdownFenceWithoutRetry() {
        AtomicInteger calls = new AtomicInteger();
        String answer = new RequestRouter(controllerWithOneCourse(), prompt -> {
            calls.incrementAndGet();
            return "```json\n{\"action\":\"list_courses\",\"args\":{}}\n```";
        }).answer("List my courses.");

        assertTrue(answer.contains("EECS3311 - Software Design (F26)"));
        assertEquals(1, calls.get());
    }

    @Test
    void extractsJsonWhenModelAddsTextBeforeAndAfterIt() {
        AtomicInteger calls = new AtomicInteger();
        String answer = new RequestRouter(controllerWithOneCourse(), prompt -> {
            calls.incrementAndGet();
            return "Classification result:\n{\"action\":\"list_courses\",\"args\":{}}\nEnd of result.";
        }).answer("List my courses.");

        assertTrue(answer.contains("EECS3311 - Software Design (F26)"));
        assertEquals(1, calls.get());
    }

    @Test
    void parsesJsonOnSecondLineInsteadOfTreatingItAsUnavailable() {
        AtomicInteger calls = new AtomicInteger();
        String answer = new RequestRouter(controllerWithOneCourse(), prompt -> {
            calls.incrementAndGet();
            return "Here is the JSON you requested:\n{\"action\":\"list_courses\",\"args\":{}}";
        }).answer("List my courses.");

        assertTrue(answer.contains("EECS3311 - Software Design (F26)"));
        assertEquals(1, calls.get());
    }

    @Test
    void resolvesCombinedCourseCodeAndNameFromClassifierArgument() {
        RecordingController controller = controllerWithOneCourse();
        String answer = new RequestRouter(controller,
                prompt -> explainJson("EECS3311 Software Design")).answer("Explain Observer for EECS3311 Software Design.");

        assertEquals("EXPLAIN_OK", answer);
        assertEquals("EECS3311", controller.lastCourse);
        assertEquals("Observer pattern", controller.lastQuestion);
    }

    @Test
    void resolvesCourseByNameWhenClassifierOmitsCourseCode() {
        RecordingController controller = controllerWithOneCourse();
        String answer = new RequestRouter(controller,
                prompt -> explainJson("Software Design")).answer("Explain Observer for Software Design.");

        assertEquals("EXPLAIN_OK", answer);
        assertEquals("EECS3311", controller.lastCourse);
    }

    private RecordingController controllerWithOneCourse() {
        RecordingController controller = new RecordingController();
        controller.addCourse("EECS3311", "Software Design", "F26");
        return controller;
    }

    private static String explainJson(String course) {
        return "{\"action\":\"explain\",\"args\":{\"course\":" + quote(course)
                + ",\"question\":\"Observer pattern\"}}";
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static final class RecordingController extends AgentController {
        private String lastCourse;
        private String lastQuestion;

        private RecordingController() {
            super(new MockLLMClient(), false);
        }

        @Override
        public Explanation explainConcept(String courseCode, String question) {
            lastCourse = courseCode;
            lastQuestion = question;
            return new Explanation(question, "EXPLAIN_OK", List.of(), false);
        }
    }
}
