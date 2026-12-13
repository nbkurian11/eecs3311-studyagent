package studybetter.persistence;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import studybetter.TestData;
import studybetter.domain.AssessmentItem;
import studybetter.domain.Course;
import studybetter.domain.Material;
import studybetter.domain.Topic;

import java.nio.file.Files;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class DataStoreTest extends TestData {
    @Test
    void savesAndReloadsCourseAggregateInIsolatedTempDirectory() throws Exception {
        DataStore store = DataStore.getInstance();
        Course course = new Course("EECS3311", "Software Design", "F26");
        AssessmentItem assessment = new AssessmentItem("Final", LocalDate.of(2030, 4, 10), 50);
        course.addItem(assessment);
        course.addTopic(new Topic("Observer", 4, 15.0));
        Material notes = new Material("notes", "notes.txt", "txt");
        notes.setText("Subject notifies Observers.");
        course.addMaterial(notes);
        store.getCourses().add(course);
        store.saveAll();

        assertTrue(Files.isRegularFile(TestData.dataDirectory().resolve("studybetter.json")));
        store.loadAll();

        Course loaded = store.getCourses().getFirst();
        assertEquals("EECS3311", loaded.getCode());
        assertEquals("Final", loaded.getItems().getFirst().getTitle());
        assertEquals(LocalDate.of(2030, 4, 10), loaded.getItems().getFirst().getDueDate());
        assertEquals("Observer", loaded.getTopics().getFirst().getName());
        assertEquals("Subject notifies Observers.", loaded.getMaterials().getFirst().getText());
        assertTrue(TestData.dataDirectory().toString().contains("studybetter-junit-"));
    }

    @Test
    void loadsLegacyCourseArrayAndRecoversFromMalformedJson() throws Exception {
        DataStore store = DataStore.getInstance();
        store.getCourses().add(new Course("EECS3311", "Software Design", "F26"));
        store.saveAll();
        var saved = JsonParser.parseString(Files.readString(
                TestData.dataDirectory().resolve("studybetter.json"))).getAsJsonObject();
        Files.writeString(TestData.dataDirectory().resolve("studybetter.json"), saved.get("courses").toString());
        store.loadAll();
        assertEquals("EECS3311", store.getCourses().getFirst().getCode());

        Files.writeString(TestData.dataDirectory().resolve("studybetter.json"), "{not-json");
        store.loadAll();
        assertTrue(store.getCourses().isEmpty());
        assertNotNull(store.getSessions());
        assertNotNull(store.getMastery());
        assertNotNull(store.getPractices());
    }
}
