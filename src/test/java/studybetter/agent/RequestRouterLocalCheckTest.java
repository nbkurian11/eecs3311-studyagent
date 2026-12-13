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

class RequestRouterLocalCheckTest extends TestData {
    private static final String INPUT = "For that course, explain the Observer pattern using the course notes.";

    @Test
    void acceptsConceptAliasAndPassesItToController() {
        RecordingController controller = controllerWithOneCourse();
        RequestRouter router = new RequestRouter(controller,
                prompt -> explainJson("\"concept\":\"Observer pattern\""));

        assertEquals("LOCAL_CHECK_OK", router.answer(INPUT));
        assertEquals("EECS3311", controller.lastCourse);
        assertEquals("Observer pattern", controller.lastQuestion);
        assertEquals(1, controller.explainCalls);
    }

    @Test
    void fallsBackToFullInputWhenQuestionArgumentIsMissingButConceptIsPresent() {
        RecordingController controller = controllerWithOneCourse();
        RequestRouter router = new RequestRouter(controller,
                prompt -> explainJson("\"course\":\"EECS3311\""));

        assertEquals("LOCAL_CHECK_OK", router.answer(INPUT));
        assertEquals(INPUT, controller.lastQuestion);
        assertEquals(1, controller.explainCalls);
    }

    @Test
    void asksForClarificationOnlyWhenNoConceptCanBeFound() {
        RecordingController controller = controllerWithOneCourse();
        RequestRouter router = new RequestRouter(controller,
                prompt -> explainJson("\"course\":\"EECS3311\""));

        String answer = router.answer("For that course, explain using the notes.");

        assertTrue(answer.contains("What concept should I explain?"));
        assertEquals(0, controller.explainCalls);
    }

    @Test
    void retriesOnceWhenClassificationContainsAnUnknownArgument() {
        RecordingController controller = controllerWithOneCourse();
        AtomicInteger calls = new AtomicInteger();
        LLMClient llm = prompt -> calls.getAndIncrement() == 0
                ? "{\"action\":\"help\",\"args\":{\"unknown\":\"value\"}}"
                : "{\"action\":\"help\",\"args\":{}}";

        assertTrue(new RequestRouter(controller, llm).answer("What can you do?").contains("I can list courses"));
        assertEquals(2, calls.get());
    }

    @Test
    void rejectsNonPrimitiveArgumentValuesAndRetries() {
        RecordingController controller = controllerWithOneCourse();
        AtomicInteger calls = new AtomicInteger();
        LLMClient llm = prompt -> calls.getAndIncrement() == 0
                ? "{\"action\":\"deadlines\",\"args\":{\"course\":{\"code\":\"EECS3311\"}}}"
                : "{\"action\":\"help\",\"args\":{}}";

        assertTrue(new RequestRouter(controller, llm).answer("Help me").contains("I can list courses"));
        assertEquals(2, calls.get());
    }

    @Test
    void asksWhichCourseWhenSeveralCoursesExistAndClassifierLeavesItBlank() {
        RecordingController controller = controllerWithOneCourse();
        controller.addCourse("EECS3411", "Algorithms", "F26");
        RequestRouter router = new RequestRouter(controller,
                prompt -> "{\"action\":\"deadlines\",\"args\":{}}");

        assertTrue(router.answer("Show deadlines.").contains("Which course do you mean?"));
    }

    @Test
    void asksForRephrasingAfterTwoUnusableClassificationReplies() {
        RecordingController controller = controllerWithOneCourse();
        AtomicInteger calls = new AtomicInteger();
        LLMClient llm = prompt -> { calls.incrementAndGet(); return "not JSON"; };

        assertEquals("I couldn't understand that request. Please rephrase it and try again.",
                new RequestRouter(controller, llm).answer("List my courses."));
        assertEquals(2, calls.get());
    }

    @Test
    void keepsUnavailableMessageForActualLlmFailure() {
        RecordingController controller = controllerWithOneCourse();
        LLMClient llm = prompt -> { throw new studybetter.llm.LLMException("HTTP 429: quota exceeded"); };

        assertEquals("The AI service is unavailable right now, so I can't process that request. Please try again later.",
                new RequestRouter(controller, llm).answer("List my courses."));
    }

    @Test
    void reportsUnsupportedActionPlainly() {
        RecordingController controller = controllerWithOneCourse();
        RequestRouter router = new RequestRouter(controller,
                prompt -> "{\"action\":\"unsupported\",\"args\":{}}");
        assertTrue(router.answer("Upload a PDF and make me a quiz.").contains("I can't perform that request here"));
    }

    private RecordingController controllerWithOneCourse() {
        RecordingController controller = new RecordingController();
        controller.addCourse("EECS3311", "Software Design", "F26");
        return controller;
    }

    private static String explainJson(String args) {
        String normalized = args.startsWith("\"course\"") ? args : "\"course\":\"EECS3311\"," + args;
        return "{\"action\":\"explain\",\"args\":{" + normalized + "}}";
    }

    private static final class RecordingController extends AgentController {
        private String lastCourse;
        private String lastQuestion;
        private int explainCalls;

        private RecordingController() {
            super(new MockLLMClient(), false);
        }

        @Override
        public Explanation explainConcept(String courseCode, String question) {
            explainCalls++;
            lastCourse = courseCode;
            lastQuestion = question;
            return new Explanation(question, "LOCAL_CHECK_OK", List.of(), false);
        }
    }
}
