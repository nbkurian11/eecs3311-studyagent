package studybetter.agent;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import studybetter.controller.AgentController;
import studybetter.domain.AssessmentItem;
import studybetter.domain.Course;
import studybetter.domain.Explanation;
import studybetter.domain.StudyPlan;
import studybetter.llm.LLMClient;
import studybetter.service.GradeBook;
import studybetter.service.ProgressDashboard;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Classifies natural-language requests, validates the result, and executes supported actions via the facade. */
public final class RequestRouter {
    private static final String AI_UNAVAILABLE = "The AI service is unavailable right now, so I can't process that request. Please try again later.";
    private static final String CLASSIFICATION_UNUSABLE = "I couldn't understand that request. Please rephrase it and try again.";
    private static final Pattern COURSE_CODE = Pattern.compile("(?i)(?<![A-Z0-9])[A-Z]+\\d+[A-Z0-9]*(?![A-Z0-9])");
    private static final String ACTIONS = "list_courses, add_course, add_assessment, deadlines, enter_grade, " +
            "grade_status, explain, mastery, start_session, end_session, study_time, dashboard, study_plan, help, unsupported";
    private static final List<String> ARGUMENTS = List.of("course", "code", "name", "term", "title", "weight",
            "date", "score", "out_of", "target", "question", "concept", "topic", "hours_per_day");
    private final AgentController controller;
    private final LLMClient llm;
    private String lastCourse;

    public RequestRouter(AgentController controller, LLMClient llm) {
        this.controller = controller;
        this.llm = llm;
    }

    public String answer(String input) {
        JsonObject request;
        try {
            request = classify(input);
        } catch (studybetter.llm.LLMException e) {
            System.err.println("AI request failed: " + safeMessage(e));
            return AI_UNAVAILABLE;
        } catch (ClassificationException e) {
            System.err.println("Request classification failed: " + safeMessage(e));
            return CLASSIFICATION_UNUSABLE;
        } catch (RuntimeException e) {
            System.err.println("Request classification failed: " + safeMessage(e));
            return CLASSIFICATION_UNUSABLE;
        }
        String action = string(request, "action");
        JsonObject args = request.has("args") && request.get("args").isJsonObject()
                ? request.getAsJsonObject("args") : new JsonObject();
        try {
            return execute(action, args, input);
        } catch (studybetter.llm.LLMException e) {
            System.err.println("AI request failed: " + safeMessage(e));
            return AI_UNAVAILABLE;
        } catch (RuntimeException e) {
            return "I couldn't complete that request: " + safeMessage(e);
        }
    }

    private JsonObject classify(String input) {
        String prompt = """
                Classify this student request for a study tracking agent. Reply with one JSON object only,
                exactly {"action":"...","args":{...}}. Allowed actions: %s.
                Use args keys course, code, name, term, title, weight, date, score, out_of, target,
                question (or concept for an explanation), topic, hours_per_day. For explain, copy the requested
                concept into question. Use JSON null for values not stated. Never infer unstated values,
                including dates, weights, scores, names, or course selections.
                Use "unsupported" for requests outside those actions and "help" for capability questions.
                Previous course for pronouns such as 'that class': %s
                Request: %s
                """.formatted(ACTIONS, lastCourse == null ? "none" : lastCourse, input);
        String reply = llm.generate(prompt);
        try { return parseClassification(reply); }
        catch (RuntimeException first) {
            String retry = llm.generate(prompt + "\nYour last reply was invalid. Return strict JSON with a valid action and args object.");
            try { return parseClassification(retry); }
            catch (RuntimeException second) { throw new ClassificationException(safeMessage(second), second); }
        }
    }

    private static JsonObject parseClassification(String text) {
        JsonElement parsed = JsonParser.parseString(extractFirstJsonObject(text));
        if (!parsed.isJsonObject()) throw new IllegalArgumentException("Expected JSON object");
        JsonObject object = parsed.getAsJsonObject();
        String action = string(object, "action");
        if (!List.of(ACTIONS.split(", ")).contains(action) || !object.has("args") || !object.get("args").isJsonObject())
            throw new IllegalArgumentException("Invalid action or args");
        for (var entry : object.getAsJsonObject("args").entrySet()) {
            if (!ARGUMENTS.contains(entry.getKey()) || (!entry.getValue().isJsonNull()
                    && !entry.getValue().isJsonPrimitive()))
                throw new IllegalArgumentException("Invalid argument: " + entry.getKey());
        }
        return object;
    }

    /** Extracts the first balanced JSON object, ignoring markdown fences and surrounding prose. */
    private static String extractFirstJsonObject(String text) {
        if (text == null) throw new IllegalArgumentException("Model returned no classification text");
        int start = -1;
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (start < 0) {
                if (ch == '{') {
                    start = i;
                    depth = 1;
                    inString = false;
                    escaped = false;
                }
                continue;
            }
            if (inString) {
                if (escaped) escaped = false;
                else if (ch == '\\') escaped = true;
                else if (ch == '"') inString = false;
                continue;
            }
            if (ch == '"') inString = true;
            else if (ch == '{') depth++;
            else if (ch == '}' && --depth == 0) return text.substring(start, i + 1);
        }
        throw new IllegalArgumentException("No complete JSON object found in model response");
    }

    private static final class ClassificationException extends RuntimeException {
        private ClassificationException(String message, Throwable cause) { super(message, cause); }
    }

    private String execute(String action, JsonObject a, String input) {
        return switch (action) {
            case "list_courses" -> listCourses();
            case "add_course" -> addCourse(a);
            case "add_assessment" -> addAssessment(a);
            case "deadlines" -> deadlines(course(a));
            case "enter_grade" -> enterGrade(a);
            case "grade_status" -> gradeStatus(a);
            case "explain" -> explain(a, input);
            case "mastery" -> { String c = course(a); yield controller.getMastery(c).isEmpty()
                    ? "No mastery results are recorded for " + c + "."
                    : "Mastery for " + c + ": " + String.join("; ", controller.getMastery(c).stream().map(Object::toString).toList()); }
            case "start_session" -> { String c = course(a); String topic = required(a, "topic", "What topic should I record for the study session?");
                controller.startSession(c, topic); yield "Started a study session for " + c + " on " + topic + "."; }
            case "end_session" -> { var ended = controller.endSession(); yield "Ended the " + ended.getTopic() + " session (" + ended.getMinutes() + " minutes)."; }
            case "study_time" -> { String c = optionalString(a, "course"); yield c == null
                    ? "Total recorded study time: " + controller.getSessions(null).stream().mapToInt(s -> s.getMinutes()).sum() + " minutes."
                    : "Recorded study time for " + course(a) + ": " + controller.totalStudyMinutes(c) + " minutes."; }
            case "dashboard" -> dashboard(controller.refreshDashboard());
            case "study_plan" -> studyPlan(a);
            case "help" -> "I can list courses, add courses or assessments, report deadlines and grades, explain course concepts, show mastery and study time, manage study sessions, show the dashboard, and create a study plan. I can't take quizzes or upload files through this chat.";
            case "unsupported" -> "I can't perform that request here. I can help with courses, assessments, deadlines, grades, explanations from your materials, mastery, study sessions, study time, the dashboard, and a study plan.";
            default -> "I can't perform that request. Ask for help to see supported actions.";
        };
    }

    private String addCourse(JsonObject a) {
        String code = required(a, "code", "What course code should I add?");
        String name = required(a, "name", "What is the course name?");
        String term = required(a, "term", "What term should I record?");
        Course c = controller.addCourse(code, name, term); lastCourse = c.getCode();
        return "Added " + c + ".";
    }
    private String listCourses() {
        List<Course> courses = controller.getCourses();
        if (courses.size() == 1) lastCourse = courses.getFirst().getCode();
        return courses.isEmpty() ? "There are no courses yet."
                : "Courses: " + String.join("; ", courses.stream().map(Course::toString).toList());
    }
    private String addAssessment(JsonObject a) {
        String c = course(a), title = required(a, "title", "What is the assessment title?");
        String weightText = required(a, "weight", "What percentage of the course is this assessment worth?");
        String dateText = optionalString(a, "date");
        if (dateText == null) return "What is the due date for " + title + " (YYYY-MM-DD), or should it have no due date?";
        LocalDate date = dateText.equalsIgnoreCase("none") ? null : LocalDate.parse(dateText);
        AssessmentItem item = controller.addAssessment(c, title, date, Double.parseDouble(weightText));
        return "Added " + item.getTitle() + " to " + c + " (" + item.getWeight() + "%, due " + (date == null ? "no date" : date) + ").";
    }
    private String deadlines(String c) {
        var d = controller.getDeadlines(c);
        List<String> rows = new java.util.ArrayList<>();
        d.overdue().forEach(x -> rows.add("Overdue: " + x)); d.dueSoon().forEach(x -> rows.add("Due soon: " + x));
        d.upcoming().forEach(x -> rows.add("Upcoming: " + x)); d.undated().forEach(x -> rows.add("Undated: " + x));
        return rows.isEmpty() ? "No deadlines found." : String.join("\n", rows);
    }
    private String enterGrade(JsonObject a) {
        String c = course(a), title = required(a, "title", "Which assessment should I grade?");
        String score = required(a, "score", "What score did you receive?");
        String outOf = required(a, "out_of", "What was the score out of?");
        Course course = controller.findCourse(c);
        List<AssessmentItem> matches = course.getItems().stream()
                .filter(i -> i.getTitle().equalsIgnoreCase(title)).toList();
        if (matches.isEmpty()) throw new IllegalArgumentException("No assessment titled " + title + " in " + c);
        if (matches.size() > 1) throw new IllegalArgumentException("Which assessment titled " + title + " do you mean?");
        AssessmentItem item = matches.getFirst();
        controller.enterGrade(item.getId(), Double.parseDouble(score), Double.parseDouble(outOf));
        return "Recorded " + score + "/" + outOf + " for " + title + " in " + c + ".";
    }
    private String gradeStatus(JsonObject a) {
        String c = course(a); OptionalDouble current = controller.currentGrade(c);
        String result = current.isPresent() ? String.format("Current grade for %s is %.1f%%.", c, current.getAsDouble()) : "No grades are recorded for " + c + ".";
        String target = optionalString(a, "target");
        if (target == null) return result + " What target final percentage should I calculate?";
        GradeBook.RequiredScore needed = controller.requiredScore(c, Double.parseDouble(target));
        return result + " " + needed + " to reach " + target + "%.";
    }
    private String explain(JsonObject a, String input) {
        String c = course(a);
        String question = optionalString(a, "question");
        if (question == null) question = optionalString(a, "concept");
        if (question == null && containsConcept(input)) question = input.trim();
        if (question == null) throw new IllegalArgumentException("What concept should I explain?");
        Explanation e = controller.explainConcept(c, question); lastCourse = c;
        return e.getText() + (e.getSources().isEmpty() ? "" : "\nSources: " + String.join(", ", e.getSources()));
    }

    private static boolean containsConcept(String input) {
        String remainder = input.toLowerCase().replaceAll(
                "\\b(explain|describe|teach|tell|me|about|please|can|could|would|you|for|that|this|it|itself|the|a|an|using|with|from|in|of|my|course|class|concept|topic|thing|something|what|is|how|why|does|do|notes?|materials?|patterns?)\\b",
                " ").replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
        return !remainder.isEmpty();
    }
    private String studyPlan(JsonObject a) {
        String value = optionalString(a, "hours_per_day");
        if (value == null) return "How many hours per day are available for the study plan?";
        StudyPlan p = controller.generateStudyPlan(Double.parseDouble(value));
        return "Study plan for " + p.getStartDate() + " through " + p.getEndDate() + ":\n" +
                String.join("\n", p.getTasks().stream().map(t -> t.date() + " | " + t.courseCode() + " | " + t.minutes() + " min | " + t.description()).toList()) +
                (p.getNotes().isEmpty() ? "" : "\nNotes: " + String.join("; ", p.getNotes()));
    }
    private static String dashboard(ProgressDashboard.Stats d) {
        return "Dashboard: " + d.totalStudyMinutes() + " total study minutes; " + d.courses().size() + " courses; " +
                d.overdue().size() + " overdue deadlines; " + d.upcoming().size() + " upcoming deadlines.";
    }
    private String course(JsonObject a) {
        String c = optionalString(a, "course"); if (c == null) c = optionalString(a, "code");
        if (c == null && lastCourse != null) c = lastCourse;
        if (c == null && controller.getCourses().size() == 1) c = controller.getCourses().getFirst().getCode();
        if (c == null) throw new IllegalArgumentException("Which course do you mean?");
        lastCourse = resolveCourse(c); return lastCourse;
    }
    private String resolveCourse(String selector) {
        List<Course> courses = controller.getCourses();
        List<Course> exactMatches = courses.stream()
                .filter(c -> c.getCode().equalsIgnoreCase(selector) || c.getName().equalsIgnoreCase(selector))
                .toList();
        if (exactMatches.size() == 1) return exactMatches.getFirst().getCode();
        if (exactMatches.size() > 1) throw new IllegalArgumentException("Which course do you mean?");

        Set<Course> codeMatches = new LinkedHashSet<>();
        Matcher matcher = COURSE_CODE.matcher(selector);
        while (matcher.find()) {
            for (Course course : courses) {
                if (course.getCode().equalsIgnoreCase(matcher.group())) codeMatches.add(course);
            }
        }
        if (codeMatches.size() == 1) return codeMatches.iterator().next().getCode();
        if (codeMatches.size() > 1) throw new IllegalArgumentException("Which course do you mean?");
        return controller.findCourse(selector).getCode();
    }
    private static String required(JsonObject a, String key, String question) {
        String s = optionalString(a, key); if (s == null) throw new IllegalArgumentException(question); return s;
    }
    private static String optionalString(JsonObject a, String key) {
        JsonElement e = a.get(key); return e == null || e.isJsonNull() ? null : e.getAsString().trim().isEmpty() ? null : e.getAsString().trim();
    }
    private static String string(JsonObject o, String key) { return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : ""; }
    private static String safeMessage(Throwable t) { return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage(); }
}
