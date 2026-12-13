package studybetter.agent;

import studybetter.controller.AgentController;
import studybetter.domain.Explanation;
import studybetter.llm.MockLLMClient;
import studybetter.persistence.DataStore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Standalone regression check; run after package with target/test-classes and target/Agent.jar on the classpath. */
public final class RequestRouterLocalCheck {
    private static final String INPUT = "For that course, explain the Observer pattern using the course notes.";

    private RequestRouterLocalCheck() {}

    public static void main(String[] args) throws Exception {
        Path dataDir = Files.createTempDirectory("studybetter-router-check-");
        try {
            DataStore.setDataDirectory(dataDir);
            RecordingController controller = new RecordingController();
            controller.addCourse("EECS3311", "Software Design", "F26");

            RequestRouter conceptAlias = new RequestRouter(controller,
                    prompt -> "{\"action\":\"explain\",\"args\":{\"course\":\"EECS3311\",\"concept\":\"Observer pattern\"}}");
            require("LOCAL_CHECK_OK".equals(conceptAlias.answer(INPUT)), "concept alias did not reach controller");
            require("Observer pattern".equals(controller.lastQuestion), "wrong concept argument: " + controller.lastQuestion);

            RequestRouter missingArgument = new RequestRouter(controller,
                    prompt -> "{\"action\":\"explain\",\"args\":{\"course\":\"EECS3311\"}}");
            require("LOCAL_CHECK_OK".equals(missingArgument.answer(INPUT)), "input fallback did not reach controller");
            require(INPUT.equals(controller.lastQuestion), "full input was not used as fallback");

            int callsBeforeClarification = controller.explainCalls;
            String clarification = missingArgument.answer("For that course, explain using the notes.");
            require(clarification.contains("What concept should I explain?"), "missing concept did not request clarification");
            require(controller.explainCalls == callsBeforeClarification, "controller called without a concept");

            System.out.println("RequestRouter local check PASS (concept alias, full-input fallback, and clarification).");
        } finally {
            try (var paths = Files.walk(dataDir)) {
                paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                    try { Files.deleteIfExists(path); } catch (Exception ignored) { }
                });
            }
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class RecordingController extends AgentController {
        private String lastQuestion;
        private int explainCalls;

        private RecordingController() {
            super(new MockLLMClient(), false);
        }

        @Override
        public Explanation explainConcept(String courseCode, String question) {
            explainCalls++;
            lastQuestion = question;
            return new Explanation(question, "LOCAL_CHECK_OK", List.of(), false);
        }
    }
}
