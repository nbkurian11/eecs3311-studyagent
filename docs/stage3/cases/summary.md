# KUMA Cases — Draft Summary

This table summarizes the Judge report and the draft assessments in [cases 01–10](.). Models are recorded from the run context supplied in the project conversation: runs 1–5 used `gemini-3.8-flash`; runs 6–10 used `gemini-3.5-flash`.

| Case | Run ID | Model | Inputs | Judge status | Judge issues | Draft verdict | Main cause |
|---|---|---|---:|---|---:|---|---|
| [01](01.md) | `run_791be9bbb8684a9ba94a3118237b0f23` | `gemini-3.8-flash` | 3 | `issue` | 2 | Incorrect overall | Agent grade/routing behavior; step 2 likely also affected by quota |
| [02](02.md) | `run_ab358dba3a8f44379ed833cb7f7e559c` | `gemini-3.8-flash` | 1 | `pass` | 0 | Correct | Pass |
| [03](03.md) | `run_2f50166d5aba46c383d476c5108b63e9` | `gemini-3.8-flash` | 3 | `issue` | 3 | Incorrect overall | Mixed: agent behavior/routing plus likely quota on one step |
| [04](04.md) | `run_c2e11472596a405bbb1d53400bde61ac` | `gemini-3.8-flash` | 3 | `issue` | 1 | Incorrect (agree with Judge) | Classifier JSON parsing/retry failure; tolerant parsing improvement candidate |
| [05](05.md) | `run_a2a6d0e598d04c06aa976c8a2d34f863` | `gemini-3.8-flash` | 3 | `issue` | 3 | Cannot determine functional behaviors | HTTP 429 quota reported on all three steps |
| [06](06.md) | `run_d8cb9c5b38164dce9ffc423535fb87ca` | `gemini-3.5-flash` | 3 | `insufficient_evidence` | 0 | Incorrect for steps 2–3; incorrect overall | Classifier JSON parsing/retry failure reported on two steps |
| [07](07.md) | `run_f460bb29128f425a80fa0b7928d4d622` | `gemini-3.5-flash` | 3 | `issue` | 3 | Incorrect overall | Mixed: agent course-lookup error plus classifier parsing failures |
| [08](08.md) | `run_dd9b12d1f8224e248254cf58a693f1ce` | `gemini-3.5-flash` | 3 | `issue` | 2 | Incorrect for steps 2–3; incorrect overall | Classifier JSON parsing/retry failure reported on two steps |
| [09](09.md) | `run_740b7bfac69f46dfbcbb0a576b7e3bbe` | `gemini-3.5-flash` | 3 | `issue` | 1 | Incorrect (partial disagreement with Judge) | Agent/product gap: planned session duration not supported/reported |
| [10](10.md) | `run_968c119694cd49349d72f59ca20326cc` | `gemini-3.5-flash` | 3 | `issue` | 2 | Cannot determine overall | One HTTP 429 reported; affected step unknown; Judge issue 1 conflicts with required clarification |
| [Retest](retest-01.md) | `run_0bac81885156451fbdf533d74d74b390` | `gemini-3.1-flash-lite` | 3 | `issue` | 3 | Incorrect overall (partial disagreement with Judge) | Missing required topic prevents start; follow-up session state/total reporting is incomplete |

Issue counts are the Judge report's top-level issue counts, not the number of concerns discussed in each draft. Case 06 has `insufficient_evidence` and zero Judge issues. Console errors and quota assignments are attributed as user-reported when the saved run artifacts did not retain per-step logs.
