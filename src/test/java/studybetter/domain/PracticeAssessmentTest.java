package studybetter.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PracticeAssessmentTest {
    @Test
    void quizDistributesQuestionsEvenlyAndReportsTopicCoverage() {
        Course course = courseWithTopics(new Topic("Observer", 1), new Topic("Singleton", 2), new Topic("Factory", 3));
        PracticeSettings settings = new PracticeSettings(course.getCode()).setNumQuestions(5)
                .setTopics(List.of("observer", "Singleton", "Factory"));
        Map<String, Integer> seen = new LinkedHashMap<>();
        Quiz quiz = new Quiz(settings);

        quiz.build(course, collectingGenerator(seen));

        assertEquals(Map.of("Observer", 2, "Singleton", 2, "Factory", 1), seen);
        assertEquals(5, quiz.getQuestions().size());
        assertEquals(List.of("Observer", "Singleton", "Factory"), quiz.getTopics());
        assertEquals("Quiz: Observer, Singleton, Factory", quiz.getTitle());

        Quiz sparse = new Quiz(new PracticeSettings(course.getCode()).setNumQuestions(2)
                .setTopics(List.of("Observer", "Singleton", "Factory")));
        sparse.build(course, collectingGenerator(new LinkedHashMap<>()));
        assertTrue(sparse.getWarnings().stream().anyMatch(w -> w.contains("not covered")));
    }

    @Test
    void mockExamDistributesBySyllabusWeightsAcrossGeneratorBatches() {
        Course course = courseWithTopics(new Topic("UML", 1, 60.0), new Topic("Patterns", 2, 30.0),
                new Topic("Testing", 3, 10.0));
        PracticeSettings settings = new PracticeSettings(course.getCode()).setNumQuestions(10).setTimeLimitMinutes(90);
        Map<String, Integer> seen = new LinkedHashMap<>();
        MockExam exam = new MockExam(settings);

        exam.build(course, collectingGenerator(seen));

        assertEquals(Map.of("UML", 6, "Patterns", 3, "Testing", 1), seen);
        assertEquals(10, exam.getQuestions().size());
        assertEquals(90, exam.getTimeLimitMinutes());
        assertFalse(exam.isPartial());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 31})
    void rejectsQuestionCountsOutsideSupportedRange(int count) {
        Course course = courseWithTopics(new Topic("Observer", 1));
        Quiz quiz = new Quiz(new PracticeSettings(course.getCode()).setNumQuestions(count).setTopics(List.of("Observer")));
        assertThrows(IllegalArgumentException.class, () -> quiz.build(course, collectingGenerator(new LinkedHashMap<>())));
    }

    @Test
    void rejectsInvalidDifficultyAndMissingQuizTopics() {
        Course course = courseWithTopics(new Topic("Observer", 1));
        Quiz badDifficulty = new Quiz(new PracticeSettings(course.getCode()).setDifficulty("expert").setTopics(List.of("Observer")));
        assertThrows(IllegalArgumentException.class, () -> badDifficulty.build(course, collectingGenerator(new LinkedHashMap<>())));
        Quiz noTopics = new Quiz(new PracticeSettings(course.getCode()));
        assertThrows(IllegalArgumentException.class, () -> noTopics.build(course, collectingGenerator(new LinkedHashMap<>())));
        Quiz noWeakTopics = new Quiz(new PracticeSettings(course.getCode()).setUseWeakTopics(true));
        assertThrows(IllegalStateException.class, () -> noWeakTopics.build(course, collectingGenerator(new LinkedHashMap<>())));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 301})
    void rejectsMockExamTimeLimitsOutsideRange(int minutes) {
        Course course = courseWithTopics(new Topic("Observer", 1));
        MockExam exam = new MockExam(new PracticeSettings(course.getCode()).setTimeLimitMinutes(minutes));
        assertThrows(IllegalArgumentException.class, () -> exam.build(course, collectingGenerator(new LinkedHashMap<>())));
    }

    @Test
    void rejectsMockExamWithNoCoveredTopics() {
        Course course = new Course("EECS3311", "Software Design", "F26");
        MockExam exam = new MockExam(new PracticeSettings(course.getCode()));
        assertThrows(IllegalStateException.class, () -> exam.build(course, collectingGenerator(new LinkedHashMap<>())));
    }

    @Test
    void answerSubmissionValidatesCountAndPreventsDuplicateSubmission() {
        Course course = courseWithTopics(new Topic("Observer", 1));
        Quiz quiz = new Quiz(new PracticeSettings(course.getCode()).setNumQuestions(2).setTopics(List.of("Observer")));
        quiz.build(course, collectingGenerator(new LinkedHashMap<>()));
        assertThrows(IllegalArgumentException.class, () -> quiz.submitAnswers(List.of("A")));
        GradeResult grade = new GradeResult(course.getId(), List.of());
        assertThrows(IllegalStateException.class, () -> quiz.setResult(grade));

        quiz.submitAnswers(java.util.Arrays.asList(" A ", null));
        assertEquals(List.of("A", ""), quiz.getAnswers());
        assertEquals(1, quiz.getAnsweredCount());
        assertThrows(IllegalStateException.class, () -> quiz.submitAnswers(List.of("A", "B")));
        quiz.setResult(grade);
        assertTrue(quiz.isGraded());
    }

    private static Course courseWithTopics(Topic... topics) {
        Course course = new Course("EECS3311", "Software Design", "F26");
        for (Topic topic : topics) course.addTopic(topic);
        return course;
    }

    private static QuestionGenerator collectingGenerator(Map<String, Integer> allCounts) {
        return (course, counts, difficulty, purpose) -> {
            counts.forEach((topic, count) -> allCounts.merge(topic, count, Integer::sum));
            List<Question> questions = counts.entrySet().stream().flatMap(e -> java.util.stream.IntStream.range(0, e.getValue())
                    .mapToObj(i -> new Question(e.getKey() + " question " + i, List.of("one", "two"), "A", e.getKey(), difficulty)))
                    .toList();
            return new QuestionGenerator.QuestionBatch(questions, List.of());
        };
    }
}
