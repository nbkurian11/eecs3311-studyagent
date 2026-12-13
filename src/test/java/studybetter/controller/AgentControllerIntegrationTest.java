package studybetter.controller;

import org.junit.jupiter.api.Test;
import studybetter.TestData;
import studybetter.domain.AssessmentItem;
import studybetter.domain.GradeResult;
import studybetter.domain.StudySession;
import studybetter.llm.MockLLMClient;
import studybetter.persistence.DataStore;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AgentControllerIntegrationTest extends TestData {
    @Test
    void controllerServicesAndStoreWorkTogetherAcrossReload() {
        AgentController controller = new AgentController(new MockLLMClient(), false);
        var course = controller.addCourse("EECS3311", "Software Design", "F26");
        AssessmentItem exam = controller.addAssessment("EECS3311", "Final", null, 100);
        controller.enterGrade(exam.getId(), 18, 20);
        controller.recordPastTest(new GradeResult(course.getId(), List.of(
                new GradeResult.QuestionResult("Observer", true, "Full marks"))));
        StudySession active = controller.startSession("EECS3311", "Observer");
        StudySession ended = controller.endSession();

        assertEquals(active.getId(), ended.getId());
        assertEquals(90.0, controller.currentGrade("EECS3311").orElseThrow(), 1e-9);
        assertEquals(1, controller.getMastery("EECS3311").getFirst().getAttempts());
        assertEquals(1, controller.getSessions("EECS3311").size());
        assertEquals(1, controller.refreshDashboard().courses().size());

        DataStore.getInstance().loadAll();
        AgentController reloaded = new AgentController(new MockLLMClient(), false);
        assertEquals("Software Design", reloaded.getCourses().getFirst().getName());
        assertEquals(90.0, reloaded.currentGrade("EECS3311").orElseThrow(), 1e-9);
        assertEquals(1, reloaded.getMastery("EECS3311").getFirst().getAttempts());
        assertEquals(1, reloaded.getSessions("EECS3311").size());
    }
}
