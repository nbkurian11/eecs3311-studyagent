package studybetter.eval;

import studybetter.controller.AgentController;
import studybetter.domain.AssessmentItem;
import studybetter.domain.Course;
import studybetter.domain.Material;
import studybetter.domain.Topic;
import studybetter.persistence.DataStore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Creates a small offline course profile for each evaluation process. */
final class EvalSeed {
    private static final Pattern ASSESSMENT = Pattern.compile("([^,]+?)\\s*\\((\\w+\\s+\\d+)\\)\\s*(\\d+(?:\\.\\d+)?)%");
    private static final Pattern TOPIC = Pattern.compile("Week\\s+(\\d+):\\s*([^,]+)");

    private EvalSeed() {}

    static void seed(AgentController controller) throws Exception {
        if (!"1".equals(System.getenv().getOrDefault("STUDYBETTER_SEED", "1"))) return;
        if (!controller.getCourses().isEmpty()) return;
        Path samples = locateSamples();
        String syllabus = Files.readString(samples.resolve("syllabus.txt"));
        String notes = Files.readString(samples.resolve("notes-patterns.txt"));
        Course course = controller.addCourse("EECS3311", "Software Design", "F26");
        Matcher assessments = ASSESSMENT.matcher(syllabus);
        while (assessments.find()) {
            String title = assessments.group(1).trim();
            LocalDate dueDate = parseDate(assessments.group(2));
            double weight = Double.parseDouble(assessments.group(3));
            controller.addAssessment(course.getCode(), title, dueDate, weight);
        }
        controller.addAssessment(course.getCode(), "Labs", null, 20);
        controller.addAssessment(course.getCode(), "Final exam", null, 30);
        List<Topic> topics = new ArrayList<>();
        Matcher topicMatcher = TOPIC.matcher(syllabus);
        while (topicMatcher.find()) topics.add(new Topic(topicMatcher.group(2).trim(),
                Integer.parseInt(topicMatcher.group(1))));
        // Save topics and material through the existing persistence model without calling the LLM.
        for (Topic topic : topics) {
            course.addTopic(topic);
        }
        Material material = new Material("notes-patterns", samples.resolve("notes-patterns.txt").toString(), "txt");
        material.setText(notes);
        material.markSummaryPending();
        course.addMaterial(material);
        Material syllabusMaterial = new Material("syllabus", samples.resolve("syllabus.txt").toString(), "txt");
        syllabusMaterial.setText(syllabus);
        syllabusMaterial.markSummaryPending();
        course.addMaterial(syllabusMaterial);
        DataStore.getInstance().saveAll();
        System.err.println("Evaluation seed loaded: EECS3311 with syllabus, topics, assessments, and sample materials.");
    }

    private static Path locateSamples() {
        Path local = Path.of("samples");
        if (Files.isDirectory(local)) return local;
        Path image = Path.of("/workspace/samples");
        if (Files.isDirectory(image)) return image;
        throw new IllegalStateException("Evaluation seed files are missing (expected samples/syllabus.txt)");
    }

    private static LocalDate parseDate(String date) {
        String[] parts = date.split("\\s+");
        int month = switch (parts[0].toLowerCase()) {
            case "jan" -> 1; case "feb" -> 2; case "mar" -> 3; case "apr" -> 4;
            case "may" -> 5; case "jun" -> 6; case "jul" -> 7; case "aug" -> 8;
            case "sep" -> 9; case "oct" -> 10; case "nov" -> 11; case "dec" -> 12;
            default -> throw new IllegalArgumentException("Unknown month: " + parts[0]);
        };
        return LocalDate.of(2026, month, Integer.parseInt(parts[1]));
    }
}
