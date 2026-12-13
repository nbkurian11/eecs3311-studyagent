# Stage 3 Report Draft

## 1. Project and local setup

StudyBetter is a Java 21 study-planning agent. The application entry point is `studybetter.Main`; its `--eval-session` mode starts `studybetter.eval.EvalMain`. In an evaluation Case, one `AgentController` and `RequestRouter` process all JSON-lines inputs. `DataStore` persists application data, while eval mode sets it to a fresh temporary folder before the singleton initializes and removes that folder at EOF. By default, eval mode seeds EECS3311 (Software Design, F26) from `samples/` without calling the LLM.

This report describes the implementation at commit `e1b1c7e`; the changes documented here are uncommitted.

Build the runnable fat JAR from the repository root:

```bash
mvn clean package
```

The output is `target/Agent.jar`, with Gson bundled. For local model configuration, `Config` accepts environment variables and an optional `.env` file. `GEMINI_API_KEY` and `GEMINI_MODEL` should be supplied through the environment; no credentials are included in this report. Run the evaluation session with:

```bash
java -jar target/Agent.jar --eval-session
```

Each stdin line is a JSON object containing `id`, `input`, and `otlp`. The process returns one flushed JSON line per input with the same `id`, the controller-backed answer, and `telemetry_export_ok: false`. Diagnostics go to stderr. The template Docker build context is `kuma/`:

```bash
docker build -t java-agent-eval:course kuma/
```

Credential-free PowerShell preflight command (it forwards locally configured environment variables; do not put their values in a command transcript):

```powershell
$env:PREFLIGHT_INPUTS = '["List my courses.","For that course, explain the Observer pattern using the course notes.","Show mastery for the same course."]'
docker run --rm -e GEMINI_API_KEY -e GEMINI_MODEL -e PREFLIGHT_INPUTS --mount "type=bind,source=$($PWD.Path)/kuma/results,target=/results" java-agent-eval:course python preflight.py
```

`kuma/requirement.md` describes the supported text requests and limitations. Evaluation requires an available Gemini model for request classification and AI explanations; deterministic services and seed loading work offline.

## 2. Codex collaboration

The implementation was reviewed through diffs before builds. The first project review established that `Main` is the entry point and `AgentController` is the facade; the evaluation adapter was then implemented without changing GUI or existing CLI behavior. The user reviewed the implementation diff before authorizing the build and Docker smoke test.

Representative prompts and outcomes recorded in [`codex-log.md`](codex-log.md):

| Prompt | Response/outcome | User review and verification |
| --- | --- | --- |
| “Read this Java project (StudyBetter) and the KUMA template … Do not change any code yet.” | Identified `Main`, `AgentController`, the `DataStore`/agent/controller state split, model configuration, fat JAR build, and JSON-lines eval plan. | Read-only architecture analysis; no files changed or build run, as requested. |
| “Bug from preflight: input ‘For that course, explain the Observer pattern using the course notes.’ returned …” | Found the explain argument mismatch and added a `concept` alias plus full-input fallback when the concept is recognizable. | User reran Gemini preflight; the after-fix output explained Observer from the sample notes. A local controller spy also verified the concept reached `explainConcept`. |
| “Preflight just passed with Gemini (3 inputs). Show me the three outputs from the newest preflight run …” | Reported course listing, Observer explanation, and the empty mastery status. | Read the newest saved submissions under `kuma/results/`, including hidden `.kuma` files; only output fields were extracted and no credentials were shown. |

The preflight evidence records completed outputs but does not preserve the input strings. The associated inputs above are those supplied in the preflight command, as noted in the project log.

## 3. Deterministic tests

Run all automated tests from the repository root:

```bash
mvn test
```

JUnit 5/Surefire ran **45 tests: 45 passed, 0 failures, 0 errors, 0 skipped**. Tests use a dedicated system temporary folder for `DataStore`; they do not use or modify the user's `data/` directory. `RequestRouterLocalCheck` was replaced with JUnit tests using deterministic fake LLM responses and a recording controller.

| Test class | Classes and behaviors covered | Result |
| --- | --- | --- |
| `GradeBookTest` | `GradeBook`: weighted current grade, required score and unreachable target, missing weights/no remaining work, invalid marks and IDs | 8 passed |
| `DeadlineTrackerTest` | `DeadlineTracker`: overdue/due soon/upcoming/undated boundaries, course filters, completion and invalid window | 4 passed |
| `MasteryTrackerTest` | `MasteryTracker`: weighted updates, labels/boundaries, sorting/filtering, untested and reset behavior | 4 passed |
| `SessionLoggerTest` | `SessionLogger`: durations, state transitions, invalid course/dates, over-six-hour confirmation boundary | 3 passed |
| `AssessmentFactoryTest` | `AssessmentFactory`: supported aliases and invalid types | 2 passed |
| `PracticeAssessmentTest` | `Quiz`, `MockExam`, `PracticeAssessment`: weighted topic distribution, sparse coverage, settings boundaries, answer submission and grading state | 9 passed |
| `PlanSchedulerTest` | `PlanScheduler`: ranking, fallback choices, daily limits and task fitting/cutoff | 4 passed |
| `DataStoreTest` | `DataStore`: aggregate save/reload, legacy course-array load and malformed JSON recovery | 2 passed |
| `RequestRouterLocalCheckTest` | `RequestRouter`: argument aliases/validation, retry, clarification, unsupported action and unavailable LLM using fake responses | 8 passed |
| `AgentControllerIntegrationTest` | `AgentController` with services and isolated `DataStore`, including persistence across reload | 1 passed |
| **Total** |  | **45 passed** |

The first test run exposed test setup mistakes (using course code where `GradeBook` expects course ID, constructing an immutable list with a null element, and producing a legacy fixture through an unconfigured Gson instance). These were corrected in tests; no production defect was found. The final `mvn test` completed with `BUILD SUCCESS`.

## 4. KUMA evaluation and case analyses — placeholder

**To complete after the required KUMA evaluation runs.** Add the run details, representative cases, actual inputs and outputs, and analysis of observed behavior here.

## 5. Improvements and retest results — placeholder

**To complete after KUMA evaluation and any resulting improvements/retests.** Record identified limitations, changes made, and before/after retest evidence here.
