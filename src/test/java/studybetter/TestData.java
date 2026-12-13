package studybetter;

import studybetter.domain.Course;
import studybetter.persistence.DataStore;
import studybetter.service.CourseManager;
import org.junit.jupiter.api.BeforeEach;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

/** Shared isolated DataStore for tests. It is created under the system temp directory, never ./data. */
public abstract class TestData {
    private static Path directory;

    @BeforeEach
    protected void resetStore() throws IOException {
        ensureDirectory();
        Files.deleteIfExists(directory.resolve("studybetter.json"));
        DataStore.getInstance().loadAll();
    }

    private static synchronized void ensureDirectory() throws IOException {
        if (directory != null) return;
        directory = Files.createTempDirectory("studybetter-junit-");
        DataStore.setDataDirectory(directory);
        Path cleanupPath = directory;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> deleteTree(cleanupPath)));
    }

    public static Path dataDirectory() throws IOException {
        ensureDirectory();
        return directory;
    }

    protected Course addCourse(String code) {
        return new CourseManager().addCourse(code, code + " Course", "F26");
    }

    private static void deleteTree(Path path) {
        try (var paths = Files.walk(path)) {
            paths.sorted(Comparator.reverseOrder()).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (IOException ignored) { }
            });
        } catch (IOException ignored) { }
    }
}
