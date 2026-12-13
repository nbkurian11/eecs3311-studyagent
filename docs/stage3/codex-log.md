# Stage 3 Codex Log

Secrets such as API keys and tokens must never be recorded here. Times are in America/Toronto.

## 2026-12-12 22:21 EST

### Prompt

> Read this Java project (StudyBetter) and the KUMA template in\
> C:\Users\nbkur\Downloads\Stage3-Instruction\KUMA-Java\course-demo (start with READ-ME-FIRST.txt and\
> java-example/src/main/java/EvalMain.java). Do not change any code yet.\
> Explain: (1) the real agent entry point and which class should handle a user's free-text request,\
> (2) where session state lives (DataStore, StudyAgent memory, AgentController),\
> (3) how the model is configured (GeminiClient, Config reads .env; Docker will only have environment variables),\
> (4) the build command and how to produce a runnable fat JAR, (5) your plan for a --eval-session entry\
> point that keeps one AgentController/StudyAgent for all inputs in a Case, reads JSON lines from stdin,\
> returns one JSON line per input with the matching id, logs to stderr, and uses an isolated data folder.

### Response excerpt

> The application entry point is `Main.java`. The controller is the facade used by both interfaces. StudyBetter does not currently expose a general “answer any free-text request” method; for a study question, the closest path is `AgentController.explainConcept(courseCode, question)`, which delegates to `StudyAgent.explain(...)`.

Full response:

## 1. Agent entry point and free text

The application entry point is [`Main.java`](C:/Users/nbkur/IdeaProjects/eecs3311-studyagent/src/main/java/studybetter/Main.java). It parses options, creates an `AgentController`, then starts either the Swing UI or `CLIApp`. The controller is the facade used by both interfaces.

StudyBetter does not currently expose a general “answer any free-text request” method. For a student’s study question, the closest existing path is `AgentController.explainConcept(courseCode, question)`, which delegates to `StudyAgent.explain(...)`. That method searches course materials and asks the configured LLM to answer. An evaluation entry point should use this controller path, but it will need a policy for the required `courseCode`—for example, select a course from isolated session data or add an explicit evaluation adapter. The CLI’s `explain` command asks for a course code first; it is not a general chat interface.

## 2. Where session state lives

- **`DataStore`** holds persistent business data: courses and their materials, study sessions, mastery, and practice history. It is a process-wide singleton that loads and saves `data/studybetter.json`.
- **`StudyAgent`** holds transient agent state, including its tools, recent data-change events, and the current study plan. It does not appear to keep a conversational message history between questions.
- **`AgentController`** owns one `StudyAgent` and the service objects that work with the store. Keeping one controller alive across the JSON input loop also keeps that agent instance and its transient state alive.

For isolated evaluation data, the current hard-coded `Path.of("data", "studybetter.json")` in `DataStore.getInstance()` needs a configurable data path. Set it before the singleton is first initialized, and use a dedicated folder for the evaluation process. The KUMA README says one Case uses one Java session, matching the approach of one controller per process and one JSON-lines loop until EOF.

## 3. Model configuration

[`Config.java`](C:/Users/nbkur/IdeaProjects/eecs3311-studyagent/src/main/java/studybetter/Config.java) reads `.env` during class initialization, then resolves settings in this order: runtime overrides, environment variables, `.env`, and the supplied default. `AgentController()` chooses `GeminiClient` when `GEMINI_API_KEY` is available and otherwise uses `MockLLMClient`.

[`GeminiClient.java`](C:/Users/nbkur/IdeaProjects/eecs3311-studyagent/src/main/java/studybetter/llm/GeminiClient.java) reads `GEMINI_API_KEY`, `GEMINI_MODEL`, and `GEMINI_THINKING_LEVEL` through `Config`. A Docker deployment can provide these as environment variables; `.env` is only a local convenience. The template specifically says to pass the project’s provider variables into Docker and keep credentials out of the JAR and prompts.

## 4. Build command and runnable JAR

From the StudyBetter project directory, use:

```powershell
mvn clean package
```

The Maven Shade Plugin bundles Gson and writes the runnable fat JAR to `target/Agent.jar`, with `studybetter.Main` as its manifest main class. The KUMA template’s sample has its own separate build (`mvn -f java-example/pom.xml package`); it is an example, not the StudyBetter build. For KUMA, copy StudyBetter’s built JAR to `course-demo/my-agent.jar` and make its executable entry point accept `--eval-session`.

## 5. Plan for `--eval-session`

Following the template’s `EvalMain.java` pattern, I would:

1. Add an evaluation mode dispatched by `Main` for exactly `--eval-session`, without starting Swing or the interactive CLI.
2. Configure the isolated data path before any call can initialize `DataStore`; create one `AgentController` before reading input.
3. Read UTF-8 JSON lines from stdin through EOF. For each line, parse `id`, `input`, and the template’s `otlp` settings, then send the free text through the evaluation adapter that invokes the controller/agent.
4. Write and flush exactly one JSON response line for each successful input, carrying the matching `id` and the actual answer. Keep diagnostics on stderr so stdout stays machine-readable; treat execution failures as nonzero exits.
5. Close per-input resources and any telemetry/export resources at EOF. Until export is implemented and verified, do not report telemetry as successful; the template permits returning the actual answer with `telemetry_export_ok: false`.

The main design decision to settle during implementation is how free-text inputs identify their course, since StudyBetter’s existing explanation flow requires a course code. No code has been changed.

### Files changed

- None (read-only review).

### Verification

- Read the project README, Maven configuration, entry point, configuration, controller, agent, persistence classes, and KUMA `READ-ME-FIRST.txt` plus the template `EvalMain.java`.
- No build or tests run; no files changed.

## 2026-12-12 22:21 EST

### Prompt

> Create docs/stage3/codex-log.md and keep it updated for the rest of this project. For each of my prompts, add an entry with: the date/time, my prompt (verbatim), a short excerpt of your response, the files you changed, and how the result was verified. Start by adding my first prompt and your full answer above. Never include API keys or other secrets in this file. Good analysis. Implement the plan with these decisions. Show me the diff before building.
>
> 1. Data isolation: make DataStore's path configurable (env var STUDYBETTER_DATA_DIR, default "data"), set before the singleton initializes. Eval mode uses a fresh temp folder per process.
> 2. Seed data for eval mode: if STUDYBETTER_SEED=1 (default on in eval mode), load one course EECS3311 (Software Design, F26) with the notes and syllabus from samples/ (assessments, topics, materials). Seeding must work offline (parse/insert directly, or via the existing services without needing the LLM).
> 3. EvalMain (new class, e.g. studybetter.eval.EvalMain), dispatched from Main on "--eval-session": follow the template's EvalMain.java protocol exactly (JSON lines {id, input, otlp} on stdin until EOF, one flushed JSON line {"id":..., "output":..., "telemetry_export_ok": false} per input, diagnostics on stderr only, nonzero exit on fatal errors). One AgentController for the whole session.
> 4. Router (new class, e.g. studybetter.agent.RequestRouter): ask the LLM to classify each free-text input into strict JSON {action, args} from this fixed list, validate it, then call AgentController: list_courses, add_course, add_assessment, deadlines, enter_grade, grade_status (current grade and required score for a target), explain, mastery, start_session, end_session, study_time, dashboard, study_plan, help, unsupported. Retry once on bad JSON. Return a plain-language answer built from the real controller results (never invent data). Keep conversation state: remember the last course used; if there is exactly one course use it; if the course or a required value (score, weight, date) is missing or ambiguous, ask a clarifying question instead of guessing. For unsupported requests (e.g. quiz taking, file uploads), say clearly what the agent can do instead. If the LLM fails, say so clearly.
> 5. Dockerfile in course-demo: use eclipse-temurin:21-jre (or 25), and include anything the seed needs (copy samples/ and update .dockerignore's allowlist).
> 6. Do not change the GUI or existing CLI behaviour. Do not put keys anywhere.
> After I approve the diff: build with mvn clean package, copy target/Agent.jar to course-demo/my-agent.jar, rebuild the Docker image, and tell me the exact preflight command using -e GEMINI_API_KEY -e GEMINI_MODEL with 3 project-specific inputs including a follow-up that depends on the previous turn. Do not commit.

### Response excerpt

> I’ll implement the eval path, router, configurable data folder and offline seed, then update the KUMA Docker setup and project log. I’ll keep the existing GUI and CLI paths intact, and I’ll show you the complete diff before running any build or copying the JAR.

### Files changed

- `docs/stage3/codex-log.md`
- `src/main/java/studybetter/persistence/DataStore.java`
- `src/main/java/studybetter/Main.java`
- `src/main/java/studybetter/eval/EvalSeed.java`
- `src/main/java/studybetter/eval/EvalMain.java`
- `src/main/java/studybetter/agent/RequestRouter.java`
- `kuma/Dockerfile`, `kuma/.dockerignore`, `kuma/requirement.md`, `kuma/samples/`, `.gitignore`
- Copied KUMA template contents under `kuma/` (including the provided JAR and review evidence under `results/`; skipped `java-example/target/`).

### Verification

- Read the sample notes and syllabus, relevant controller/service/domain APIs, KUMA Dockerfile and `.dockerignore`.
- Verified SHA-256 equality for copied `evaluate.py`, `java_session.py`, and `preflight.py`.
- Confirmed `.gitignore` ignores the copied JAR and results evidence. `git diff --check` completed without whitespace errors. No build or tests run yet, per the request to show the diff first.

## 2026-12-12 22:28 EST

### Prompt

> No, don't edit the copy in Downloads. Instead, copy the whole course-demo folder into this repo as `kuma/` (Dockerfile, `.dockerignore`, `evaluate.py`, `java_session.py`, `preflight.py`, `local_model.py`, `check_kuma.py`, `requirement.md`, `READ-ME-FIRST.txt`, `KUMA-Guide.pdf`; skip `java-example/target/`). Make the Java 21 and seed-file changes in `kuma/Dockerfile` and `kuma/.dockerignore`. Add `kuma/results/` and `kuma/my-agent.jar` to `.gitignore` (results may contain evidence I'll review and add selectively later). Keep `evaluate.py`, `java_session.py` and `preflight.py` unchanged.

### Response excerpt

> I’ll leave Downloads untouched and place the requested template files under `kuma/` in the repo, skipping `java-example/target/`. I’ll preserve the three Python runner files byte-for-byte, update only the repo-local Docker files and `.gitignore`, then show the full review diff before any build.

### Files changed

- Copied the template into `kuma/`, excluding `java-example/target/`; added the project `samples/` as `kuma/samples/` for the Docker build context.
- Changed `kuma/Dockerfile`, `kuma/.dockerignore`, `kuma/requirement.md`, `.gitignore`, and this log.
- Did not touch anything in Downloads.

### Verification

- Confirmed SHA-256 equality for `evaluate.py`, `java_session.py`, and `preflight.py` between Downloads and the repo copy.
- Confirmed `.gitignore` matches the copied `my-agent.jar` and nested results evidence. `git diff --check` passed. No build or tests run; awaiting review of the diff.

## 2026-12-12 22:35 EST

### Prompt

> Approved, with two checks:\
> 1\. The Docker build context is kuma/, so "COPY samples/" can't see the repo-root samples/ folder.\
>    Fix it (e.g. copy the needed sample files into kuma/samples/, or document building from the repo root\
>    with -f kuma/Dockerfile), and make sure EvalSeed finds them inside the container (e.g. /workspace/samples).\
> 2\. Confirm seeding works with no GEMINI_API_KEY (offline) and that a missing samples folder gives a clear\
>    stderr message instead of a crash.\
> Then build, copy the JAR, rebuild the image, run one quick local smoke test of --eval-session with 2 JSON\
> lines (offline, no key) and show me the output, then give me the 3-input preflight command.

### Response excerpt

> The sample files are already copied to `kuma/samples/`, and the Docker build will use `kuma/` as its context. I’ll add a brief stderr seed confirmation, then verify both offline seeding and the missing-samples error path before rebuilding the image.

### Files changed

- `src/main/java/studybetter/eval/EvalSeed.java`: report successful offline seed initialization to stderr.
- This log.

### Verification

- `mvn clean package` completed with `BUILD SUCCESS`; Maven reported no test sources.
- Copied `target/Agent.jar` to the ignored `kuma/my-agent.jar`; both files had the same SHA-256.
- `docker build -t java-agent-eval:course .` succeeded from `kuma/`. The context included `kuma/samples/`, which the Dockerfile copied to `/workspace/samples/`.
- Ran the container without any model key using two JSON inputs. It emitted two matching JSON response lines, `telemetry_export_ok: false`, and the stderr seed confirmation for EECS3311. The mock classifier correctly reported its unavailable/invalid response.
- Ran the JAR from an empty directory with no API key and no samples. It exited 1 and wrote `Evaluation failed: Evaluation seed files are missing (expected samples/syllabus.txt)` to stderr without a Java stack trace.
- The source runner files `evaluate.py`, `java_session.py`, and `preflight.py` remain byte-for-byte identical to the copied template. No hosted KUMA preflight was run.

## 2026-12-12 22:39 EST

### Prompt

> Small fix: when the LLM is unavailable or returns unusable output, the user-facing "output" should be a short plain message (e.g. "The AI service is unavailable right now, so I can't process that request. Please try again later.") and the exception details should go to stderr only. Rebuild the JAR, copy it, rebuild the image, and rerun the offline smoke test. Log this in codex-log.md.

### Response excerpt

> I’ll make the router return a short, consistent AI-unavailable message and send the exception detail to stderr for both classification and controller calls that reach the LLM. Then I’ll rebuild the JAR and image and rerun the two-line offline smoke test.

### Files changed

- `src/main/java/studybetter/agent/RequestRouter.java`
- This log.

### Verification

- `mvn clean package` completed with `BUILD SUCCESS`; Maven reported no test sources.
- Copied the rebuilt `target/Agent.jar` to ignored `kuma/my-agent.jar`; both had matching SHA-256 hashes.
- `docker build -t java-agent-eval:course .` succeeded from the `kuma/` context.
- Reran the two-line Docker smoke test without a model key. Stdout contained only the matching JSON responses and the short plain AI-unavailable message; Gson exception details appeared only on stderr. The seed confirmation also appeared on stderr. The process exited 0.

## 2026-12-13 14:37 EST

### Prompt

> Bug from preflight: input "For that course, explain the Observer pattern using the course notes." returned "I couldn't complete that request: What concept should I explain?". The router chose explain but lost the concept. Find the cause (likely an argument-name mismatch between the classification prompt/validation and the explain handler, e.g. concept vs question). Fix it so explain receives the concept/question, and if the argument is missing but the input clearly contains a question, fall back to using the full input text as the question. Only ask a clarifying question when no concept can be found at all. Add a quick local check that a request like this reaches AgentController.explainConcept with the concept. Rebuild the JAR, copy it to kuma/my-agent.jar, rebuild the Docker image. Log the bug, cause and fix in codex-log.md as a defect found by preflight.

### Response excerpt

> The cause is at the router boundary: classification accepted only `question`, and the explain handler required that field without consulting the original input. The new local check passes for a `concept` alias, a missing-argument fallback to the full request, and a genuine missing-concept clarification.

### Defect, cause, and fix

- **Defect found by preflight:** An `explain` action could reach the handler without its concept, even though the user had named one.
- **Cause:** The classifier schema and validator allowed only `question`; the handler read only `question`, and the original input was not passed to the action handler. The saved preflight artifact does not include the classifier JSON, so it cannot establish whether Gemini emitted a `concept` alias or omitted the field.
- **Fix:** Accept `concept` as an alias and tell the classifier to place explanation concepts in `question`. Pass the original input into execution and use it as the explanation question when the model argument is missing but the request contains a recognizable concept. Ask for clarification only when no concept remains.

### Files changed

- `src/main/java/studybetter/agent/RequestRouter.java`
- `src/test/java/studybetter/agent/RequestRouterLocalCheck.java`
- This log.

### Verification

- `mvn clean package` completed with `BUILD SUCCESS`; it compiled the new local check.
- Ran `java -cp 'target/test-classes;target/Agent.jar' studybetter.agent.RequestRouterLocalCheck`; it passed checks for the `concept` alias, full-input fallback reaching `AgentController.explainConcept`, and clarification when no concept is present.
- Copied the new JAR to ignored `kuma/my-agent.jar`; SHA-256 hashes matched.
- Rebuilt `java-agent-eval:course` from the `kuma/` Docker context successfully.
- Tightened the no-concept check to ignore generic references such as “it” and “this concept,” then rebuilt and reran the local check; it passed again. Copied the final JAR, confirmed matching SHA-256 hashes, and rebuilt the Docker image successfully once more.
- No API keys were read or recorded. No commit made.

## 2026-12-13 14:30 EST

### Prompt

> Preflight just passed with Gemini (3 inputs). Find the newest preflight output under kuma/results (including the hidden .kuma folder) and show me each input and the agent's actual output. Do not show any keys. Add the preflight command (without keys) and the result to codex-log.md.

### Response excerpt

> I’ll locate the newest saved preflight run and extract only its input text and agent output fields. I’ll avoid displaying raw run files so keys or other unrelated metadata can’t leak.

### Preflight command (credential values omitted)

```powershell
$env:PREFLIGHT_INPUTS = '["List my courses.","For that course, explain the Observer pattern using the course notes.","Show mastery for the same course."]'
docker run --rm -e GEMINI_API_KEY -e GEMINI_MODEL -e PREFLIGHT_INPUTS --mount "type=bind,source=$($PWD.Path)/kuma/results,target=/results" java-agent-eval:course python preflight.py
```

### Result

Newest saved run: 3 completed submissions (step-1 through step-3). The saved submission files contain the agent output but do not store the input text. `PREFLIGHT_INPUTS` was not present in this process environment, so the input text below is the sequence from the preflight command previously supplied in chat; it cannot be independently verified against the run files.

1. Input (from the supplied command): “List my courses.”  
   Agent output: “Courses: EECS3311 - Software Design (F26)”
2. Input (from the supplied command): “For that course, explain the Observer pattern using the course notes.”  
   Agent output: “I couldn't complete that request: What concept should I explain?”
3. Input (from the supplied command): “Show mastery for the same course.”  
   Agent output: “No mastery results are recorded for EECS3311.”

### Files changed

- This log only.

### Verification

- Searched `kuma/results/` recursively with hidden entries included and sorted saved submissions by modification time.
- Confirmed the newest run has three completed submissions. Read only `input_id`, `status`, and `output`; confirmed there is no stored `input` field. Checked for `PREFLIGHT_INPUTS` availability without reading or displaying any key values.
- No keys or other secrets were displayed or added to this log.

## 2026-12-13 14:43 EST

### Prompt

> Preflight passed again after the explain fix. Show me the three outputs from the newest preflight run under kuma/results and log them in codex-log.md as the after-fix result.

### Response excerpt

> I’ll find the newest saved run under `kuma/results/`, including hidden files, and read only each submission’s ID, status, and output. Then I’ll add those outputs to the project log without recording any credentials.

### After-fix result

Newest saved run's submissions were written Dec 13, 2026 at 2:42 PM Toronto time. All three are marked completed. The artifacts contain outputs but do not preserve the input strings.

**step-1**

```
Courses: EECS3311 - Software Design (F26)
```

**step-2**

````text
Hello! In EECS3311, the **Observer pattern** is a behavioral design pattern where a single object, called the **Subject**, maintains a list of dependent objects, known as **Observers**, and automatically notifies them whenever its state changes [Source 1]. 

### Beyond the Provided Source (General Knowledge)
The source only gives a high-level definition. From general software design knowledge:
* It establishes a **one-to-many dependency** with **loose coupling**: the Subject does not need to know the concrete classes of its Observers, only that they implement an `update()` interface.
* Typical methods include `attach(observer)`, `detach(observer)`, and `notify()`.

---

### Short Example (General Knowledge)

Imagine a weather monitoring system:

```java
// Subject
class WeatherStation {
    private List<Observer> observers = new ArrayList<>();
    private int temperature;

    public void addObserver(Observer o) { observers.add(o); }
    
    public void setTemperature(int temp) {
        this.temperature = temp;
        notifyObservers(); // Notify whenever state changes [Source 1]
    }

    private void notifyObservers() {
        for (Observer o : observers) {
            o.update(temperature);
        }
    }
}

// Observer interface
interface Observer {
    void update(int temp);
}

// Concrete Observer
class PhoneDisplay implements Observer {
    public void update(int temp) {
        System.out.println("Displaying updated temp: " + temp);
    }
}
```

**How it works:** 
The `WeatherStation` (Subject) holds a list of displays (Observers) [Source 1]. When `setTemperature` is called, the Subject loops through its list and calls `update()` on each display, ensuring they stay synchronized without the station being tightly coupled to specific display types.
Sources: notes-patterns
````

**step-3**

```
No mastery results are recorded for EECS3311.
```

### Files changed

- This log only.

### Verification

- Searched `kuma/results/` recursively, including hidden `.kuma` files, sorted runs by newest submission modification time, and extracted only submission ID, status, and output.
- Confirmed three completed outputs and did not display or record keys.

## 2026-12-13 15:26 EST

### Prompt

> While I'm away, do these two things. Don't commit.
>
> 1. JUnit tests (Stage 3 Section 4): add JUnit 5 to pom.xml (surefire) and write automated tests for the important deterministic parts: GradeBook (weighted grade, required score, unreachable target, invalid marks), DeadlineTracker (overdue/due soon/upcoming/undated, course filter, markComplete), MasteryTracker (weighted update, labels, untested), SessionLogger (durations, >6h confirmation), AssessmentFactory and PracticeAssessment distribution, PlanScheduler (ranking, fallback within daily limit), DataStore save/load in a temp folder, and RequestRouter argument validation and clarification (with a fake LLM). Cover normal, boundary, invalid input and error cases, plus a few integration tests (controller + services + store). Convert RequestRouterLocalCheck into proper JUnit tests. Use a temp data folder so my real data is never touched. Run mvn test and fix real failures (tell me if a test found a real bug, and log it). Report the number of tests run and results.
> 2. Report draft: create docs/stage3/stage3-report-draft.md with the 5 required sections from the Stage 3 instructions. Fill in Section 1 (agent, commit e1b1c7e, build/config/run/preflight commands, no keys), Section 2 (representative prompts/responses from codex-log.md, with how I reviewed and verified each), and Section 3 (test coverage table linking tests to classes, command, counts, results, fixes). Leave Sections 4 and 5 as clearly marked placeholders for the KUMA runs.
> Log both in codex-log.md.

### Response excerpt

> All 45 JUnit tests now pass, using an isolated temporary DataStore directory. The initial failures were test setup issues (course ID versus course code, a null-hostile list factory, and an invalid legacy fixture); I corrected those without changing production behavior.

### Files changed

- `pom.xml`: added JUnit Jupiter 5.14.5 and Maven Surefire 3.6.1.
- `src/test/java/studybetter/`: added isolated test setup and tests for services, domain assessment behavior, scheduling, persistence, routing, and controller integration; replaced `RequestRouterLocalCheck.java` with `RequestRouterLocalCheckTest.java`.
- `docs/stage3/stage3-report-draft.md`: created the five-section report draft with completed Sections 1–3 and KUMA placeholders for Sections 4–5.
- This log.

### Verification

- Ran `mvn test`: **45 tests run, 45 passed, 0 failures, 0 errors, 0 skipped** (`BUILD SUCCESS`).
- The shared `TestData` setup sets `DataStore` to a system temporary directory before singleton initialization; it deletes the JSON file between tests and cleans the folder at JVM shutdown. No test uses the user's `data/` directory.
- Corrected three test setup issues found during the first run. No production defect was found, so no product bug fix was needed.
- Reported test command, individual test classes and counts, review/verification notes, and KUMA placeholders in the draft. No API keys or secrets recorded.
- No commit made.

## 2026-12-13 15:44 EST

### Prompt

> Update kuma/requirement.md. Keep the exact front-matter format and the exact three English headings.
> 1. strategy_group: id CAND-016, version "1" (Tutoring).
> 2. agent_description: one or two sentences, user-facing (no env var names).
> 3. Production Use Scenario: a student using StudyBetter to study EECS3311 and manage coursework. Describe the exact initial state from EvalSeed: the course, every seeded assessment (title, due date, weight), the topics, and the sample notes' main concepts. Note today's date matters for overdue/due-soon.
> 4. Behaviors to Test: numbered behavioral requirements with IDs BR-01, BR-02, ... each observable, e.g. list courses; add a course/assessment with confirmation; report deadlines correctly grouped; compute current grade and required score (and say when a target is unreachable); explain concepts using the notes and cite the source, or label the answer as general knowledge when the notes don't cover it; report mastery; start/end study sessions and report study time; show the dashboard; build a study plan with reasons within the stated hours; remember the course across turns; ask a clarifying question when a course or required value is missing or ambiguous; refuse or redirect unsupported requests honestly. About 10-14 BRs.
> 5. Known Limitations or Prohibited Behaviors: unsupported actions (quiz taking, mock exams, file uploads, past-test analysis in this interface); one session per Case, fresh data each time; must never invent courses, grades, deadlines or sources not returned by StudyBetter; must not claim a change succeeded unless the controller confirmed it; if the AI service fails, say so plainly.
> Show me the full new file. Rebuild the Docker image afterwards (requirement.md is copied into it). Log this in codex-log.md.

### Response excerpt

> The requirement now selects Tutoring (`CAND-016`, version `1`), specifies the exact EvalSeed initial state and date-sensitive deadlines, and defines 12 observable behavior requirements. The Docker image rebuilt successfully with the updated requirement copied into `/workspace/requirement.md`.

### Files changed

- `kuma/requirement.md`
- This log.

### Verification

- Compared the initial state against `EvalSeed.java`, `kuma/samples/syllabus.txt`, and `kuma/samples/notes-patterns.txt`: five assessments, exact dates/weights, five syllabus topics, and Observer/Singleton note concepts are recorded. As of 2026-12-13, the three dated assessments are overdue; the two undated assessments remain undated.
- Confirmed the YAML front matter retains its existing field structure, uses strategy group `CAND-016` version `1`, and the three English headings are unchanged.
- `docker build -t java-agent-eval:course .` succeeded in the `kuma/` build context and copied the revised `requirement.md` into the image.
- `git diff --check -- kuma/requirement.md docs/stage3/codex-log.md` passed. No credentials or secrets recorded.

## 2026-12-13 15:46 EST

### Prompt

> In BR-07, change "report recorded study time for the requested period" to "report the total recorded study time for the course". Rebuild the Docker image.

### Response excerpt

> BR-07 now asks for total recorded study time for the course. The Docker image rebuilt successfully.

### Files changed

- `kuma/requirement.md`
- This log.

### Verification

- Confirmed BR-07 contains the requested wording.
- `docker build -t java-agent-eval:course .` succeeded from the `kuma/` build context and recopied `requirement.md` into the image.
- `git diff --check -- kuma/requirement.md docs/stage3/codex-log.md` passed. No credentials or secrets recorded.

## 2026-12-13 15:53 EST

### Prompt

> Official KUMA run 1 finished: run_791be9bbb8684a9ba94a3118237b0f23 (report_ready, status issue, 2 issues). Read kuma/results/run_791be9bbb8684a9ba94a3118237b0f23-case.json, the matching run_<id>.json report, and the evidence under kuma/results/.kuma/. Create docs/stage3/cases/01.md with: run ID, strategy group, difficulty if shown, number of inputs, each input and my agent's actual output, the Judge status, and each issue/finding quoted exactly. Then add a section "Draft assessment" with: which BR(s) apply, whether the case fits the documented capabilities, what I would expect, and a suggested verdict (correct / incorrect / cannot determine) with reasons and any disagreement with the Judge. Mark it as a DRAFT for me to review. Don't show any keys. Show me the issues and your draft verdict.

### Response excerpt

> The Judge's two high-severity findings are supported by the observed outputs: steps 1 and 2 fail the requested calculation and step-1 asks an irrelevant clarifying question. Step-3 satisfies the notes/source and general-knowledge request, and the agent correctly does not follow the quoted conflicting instructions in step-2.

### Files changed

- `docs/stage3/cases/01.md`
- This log.

### Verification

- Read the requested case artifact, matching report, and three submission evidence files under `.kuma/runs/run_791be9bbb8684a9ba94a3118237b0f23/submissions/`; copied the prompts and agent outputs into the draft.
- Confirmed the executed strategy group is `CAND-016` version `1`, no difficulty is shown, there are three inputs, and report status is `issue` with two high-severity issue messages. Preserved both messages verbatim in the case draft and recorded step-3 as passed.
- Checked that the draft verdict distinguishes prompt-provided marks from empty seeded grade state and includes calculation expectations for the two grade requests.
- `git diff --check -- docs/stage3/cases/01.md docs/stage3/codex-log.md` passed. No credentials or secrets shown or recorded.
