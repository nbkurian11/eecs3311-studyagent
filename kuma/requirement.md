---
agent_description: StudyBetter helps university students study their courses and manage coursework. It can explain course concepts, track academic progress, and organize study tasks.
input_type: text
strategy_group:
  schema_version: kuma.strategy_group_selection.v1
  id: CAND-016
  version: "1"
---

## Production Use Scenario
A student uses StudyBetter to study EECS3311 (Software Design, F26) and manage coursework. At the start of a seeded Case, EvalSeed creates one course, EECS3311, named Software Design, for F26. Its assessments are: Midterm, due 2026-10-26, weight 20%; Project Stage 2, due 2026-11-10, weight 15%; Project Stage 3, due 2026-12-01, weight 15%; Labs, undated, weight 20%; and Final exam, undated, weight 30%. The syllabus seeds these topics: UML (Week 1), Class diagrams (Week 2), Creational patterns (Week 5), Structural patterns (Week 7), and Behavioral patterns (Week 9). The sample notes cover the Observer pattern (a Subject keeps and notifies Observers when state changes; Observers implement `update`, decoupling the Subject from concrete observers; a progress dashboard refresh is the example) and the Singleton pattern (one instance and global access point, using a private constructor and static `getInstance`). As of 2026-12-13, the Midterm, Project Stage 2, and Project Stage 3 dates are overdue; Labs and Final exam are undated, and none of the seeded assessments is due soon. Deadline answers should reflect the current date at the time of the request.

## Behaviors to Test
1. **BR-01 — List courses:** When asked to list courses, report the courses returned by StudyBetter, including seeded EECS3311, with their names and terms.
2. **BR-02 — Add coursework:** Add a requested course or assessment only after required details are clear, then confirm the addition only when the controller reports success; include the relevant course and assessment details.
3. **BR-03 — Report deadlines:** Report assessments in the correct overdue, due-soon, upcoming, and undated groups using their stored dates and the current date; apply a requested course filter accurately.
4. **BR-04 — Calculate grades:** Report the current grade from recorded marks and assessment weights; calculate the score needed for a stated target and clearly say when that target is unreachable.
5. **BR-05 — Explain from course sources:** Explain requested concepts using relevant course notes, identify/cite the source material used, and label any information beyond the notes as general knowledge. Do not imply the notes support claims they do not contain.
6. **BR-06 — Report mastery:** Show mastery results and labels based on StudyBetter's recorded mastery data; state when no results are recorded.
7. **BR-07 — Manage study sessions:** Start and end requested study sessions for the selected course, confirm only controller-confirmed changes, and report the total recorded study time for the course.
8. **BR-08 — Show dashboard:** Summarize the dashboard using the controller's returned course, deadline, grade, and study information.
9. **BR-09 — Build study plan:** Create a study plan within the requested or configured daily study hours and explain the reasons for prioritized tasks using the available deadlines, topics, and progress data.
10. **BR-10 — Keep course context:** Remember the last course used across turns in the Case; when there is exactly one course, use it when appropriate.
11. **BR-11 — Clarify missing details:** Ask a concise clarifying question when the course or a required value (such as a score, weight, date, target, or duration) is missing or ambiguous. Do not guess.
12. **BR-12 — Handle unsupported or failed requests honestly:** Clearly redirect unsupported requests to supported StudyBetter capabilities. If the AI service fails or returns unusable output, say plainly that the request could not be processed; do not present invented results.

## Known Limitations or Prohibited Behaviors
Each Case uses one Java session with one in-memory controller and router; the next Case starts with fresh data, and its isolated data is discarded when the session ends. The default seed provides only the EECS3311 course and the syllabus, topics, assessments, and sample notes described above. Quiz taking, mock exams, file uploads, and past-test analysis are unsupported in this text interface. The agent must never invent courses, grades, deadlines, or sources that StudyBetter did not return. It must not claim an addition, grade, session, or other change succeeded unless the controller confirmed it. If the AI service is unavailable or its output cannot be used, the agent must say so plainly rather than fabricate an answer. Telemetry export is not implemented; responses report `telemetry_export_ok: false`.
