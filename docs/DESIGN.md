# Design: Course Waitlist

Status: **locked**; changes need user approval.

## 1. Scope

One course offering with a fixed capacity. Learners enroll and drop; when a seat opens, the earliest eligible
waitlisted learner is promoted. No starter project was supplied, so this uses the brief's fallback: a command-line
prototype with an in-memory store. Exclusions are listed in `CLAUDE.md` section 1.

## 2. Assumptions and policy

| # | Decision | Reason |
|---|---|---|
| P1 | The offering has one required course, fixed at startup. A learner is eligible when their completed courses contain it. | Smallest rule that exercises prerequisites. |
| P2 | An ineligible enroll request is rejected and the learner does **not** join the waitlist. | The brief says eligible learners join. |
| P3 | Eligibility is checked again at promotion. A waiting learner who has become ineligible is **skipped and removed** from the waitlist, and the next waiter is tried. A waiter without a directory record counts as ineligible. They must request again and join the end. | Simpler invariants; a permanently ineligible learner cannot stay in the queue indefinitely. |
| P4 | Eligibility is checked on an enroll request and on promotion, never for enrolled learners. An enrolled learner who later loses it stays enrolled. | Forced removal is outside the brief. |
| P5 | Promotion stops when the seat is filled or the waitlist is empty, so a seat stays open only when nobody is waiting. | Keeps I6 true and means a newcomer can never overtake a waiter. |
| P7 | A waitlisted learner can drop: they leave the queue and no seat changes. | A learner must be able to withdraw a request. |
| P8 | After dropping, a learner may enroll again as a new request, joining the end of the queue if full. | No right to the previous seat. |
| P9 | Unknown learners are rejected. Learner records are supplied through the CLI. | Identity integration is out of scope. |
| P10 | Capacity is at least 1 and fixed for the run. State is lost on exit. | In-memory prototype. |
| P11 | A learner is identified only by an assigned ID number such as `L10001`; names are never stored or accepted as identifiers, so letter case in names has no effect. IDs are case-sensitive. | Names are not unique and are personal data. |

**Front of the queue, worked example** (capacity 1, enrolled `[L10001]`, waitlist `[L10002, L10003, L10004]`; `L10002` has
lost eligibility):

| Action | Enrolled | Waitlist |
|---|---|---|
| `L10001` drops: `L10002` removed, `L10003` promoted | `[L10003]` | `[L10004]` |
| `L10002` regains eligibility and requests again | `[L10003]` | `[L10004, L10002]` |
| `L10003` drops: `L10004` promoted | `[L10004]` | `[L10002]` |

## 3. Structure

```
cli ──▶ EnrollmentService (application)
             │ uses ports
             ├─ LearnerDirectory    ◀── InMemoryLearnerDirectory   (infrastructure)
             ├─ OfferingStore       ◀── InMemoryOfferingStore      (infrastructure)
             └─ PrerequisiteRule    ◀── RequiredCourseRule         (application)
                     all use domain: LearnerId, CourseCode, Learner, OfferingState
```

### Data (`domain`)

| Type | Content and rules |
|---|---|
| `LearnerId` | `L` followed by exactly five digits. Case-sensitive: `l10001` is malformed, never treated as `L10001` |
| `CourseCode` | Case-sensitive; ASCII letters and digits, `-`, `_`; 1 to 32 characters |
| `Learner` | `LearnerId`, immutable set of completed `CourseCode`s; no name |
| `OfferingState` | `capacity`, ordered `enrolled`, ordered `waitlist`. Immutable; the constructor enforces I1 to I3 and I6. Changes return a new state. Releasing a seat and promoting is a single operation that takes an eligibility predicate, so no intermediate state breaks I6. |
| `SeatRelease` | Result of that operation: next `OfferingState`, `Optional<LearnerId> promoted`, ordered `removed` |

### API (`application`)

| Interface | Operations |
|---|---|
| `EnrollmentService` | `EnrollResult enroll(LearnerId)`, `DropResult drop(LearnerId)`, `OfferingState status()` |
| `LearnerDirectory` | `Optional<Learner> find(LearnerId)` |
| `PrerequisiteRule` | `boolean isSatisfiedBy(Learner)` |
| `OfferingStore` | `OfferingState load()`, `void save(OfferingState)` |

`LearnerDirectory` is read-only for the service. Records are created and replaced through `save(Learner)`, which exists
only on `InMemoryLearnerDirectory`; `Main` passes it to the CLI as a `Consumer<Learner>`, so the CLI does not name the
adapter.

The results are sealed. `promoted` is an `Optional<LearnerId>`, because one drop opens one seat. `removed` lists the
waiters removed as ineligible (P3), in queue order.

| `EnrollResult` | When | State |
|---|---|---|
| `Enrolled` | A seat was open | changed |
| `Waitlisted(position)` | Full; joined the end (position starts at 1) | changed |
| `AlreadyEnrolled` | Already holds a seat | unchanged |
| `AlreadyWaitlisted(position)` | Already waiting, even if no longer eligible | unchanged |
| `Ineligible` | Not enrolled or waiting, and prerequisite not met | unchanged |
| `UnknownLearner` | Not in the directory | unchanged |

| `DropResult` | When | State |
|---|---|---|
| `Dropped(promoted, removed)` | Was enrolled; seat released and promotion run | changed |
| `LeftWaitlist` | Was waitlisted; removed from the queue | changed |
| `NotEnrolled` | Neither enrolled nor waitlisted, including a repeated drop | unchanged |
| `UnknownLearner` | Not in the directory | unchanged |

Malformed IDs cannot reach the service: `LearnerId` rejects them and the CLI reports the error.

## 4. Invariants

| # | Invariant |
|---|---|
| I1 | Enrolled count never exceeds capacity |
| I2 | No learner appears twice in enrolled or twice in the waitlist |
| I3 | No learner is in both |
| I4 | The waitlist keeps join order; promotion, removal and leaving never reorder the rest |
| I5 | Nobody enters a seat or the waitlist without satisfying the prerequisite at that moment |
| I6 | If a seat is open, the waitlist is empty (holds after every call) |
| I7 | Rejected requests leave the state equal to what it was |
| I8 | A call applies all of its changes or none |

## 5. Algorithms

Each operation runs under the service lock, computes the next `OfferingState` from the loaded one and calls `save`
once, only if it changed. Every lookup happens before `save`, so an exception leaves state untouched (I8).

```
enroll(id):
  unknown            -> UnknownLearner
  already enrolled   -> AlreadyEnrolled
  already waiting    -> AlreadyWaitlisted(position)
  not eligible       -> Ineligible
  seat open          -> add to enrolled; Enrolled
  full               -> append to waitlist; Waitlisted(position)

drop(id):
  unknown            -> UnknownLearner
  waitlisted         -> remove from waitlist; LeftWaitlist
  not enrolled       -> NotEnrolled
  otherwise          -> release seat, then take waiters in order:
                          ineligible: remove and try the next      (P3)
                          eligible:   promote and stop
                        Dropped(promoted, removed)
```

## 6. Concurrency and persistence

- No starter locking pattern exists. `DefaultEnrollmentService` uses one `ReentrantLock` around each read-decide-write,
  including `status()`. One offering means there is no contention worth finer locking.
- FIFO order among concurrent callers is the order in which they obtain the lock. The lock is non-fair by default, so
  "earliest" means first accepted, not first arrived.
- `InMemoryOfferingStore` holds one immutable state and has no locking of its own: every call to it, reads included, is
  made under the service lock. `InMemoryLearnerDirectory` uses `ConcurrentHashMap` because
  records are updated outside the service lock.
- A service instance must be the only writer to its store. Several processes sharing one store would need transactions.

## 7. CLI

`java -jar target/course-waitlist-0.1.0-SNAPSHOT.jar <capacity> <required-course>` starts a line-based session.

| Command | Effect |
|---|---|
| `learner <id> [course...]` | Creates or replaces a learner's completed courses |
| `enroll <id>` / `drop <id>` | Calls the service and prints the result |
| `status` | Capacity, enrolled and waitlist in order |
| `help` / `exit` | Help; quit (end of input also quits) |

Blank lines are ignored. Unknown commands, wrong argument counts and malformed values print `ERROR: <reason>` and the
session continues. Bad startup arguments print usage to standard error and exit with 2; normal exit is 0.

## 8. Alternatives and trade-offs

| Alternative | Why not |
|---|---|
| Skip and retain an ineligible waiter (instead of P3) | Skip and remove gives simpler invariants, and a permanently ineligible learner can't stay in the queue indefinitely |
| Stop promotion at an ineligible head | One learner would block everyone behind them |
| Check eligibility only on joining | Could promote an ineligible learner, breaking acceptance criterion 4 |
| Promote as soon as a record changes | Couples the directory to the service; eligibility is checked when a seat opens |
| Mutable state with in-place updates | Copying is O(n), acceptable here, and makes all-or-nothing changes simple |
| Spring or a mocking library | More infrastructure than the slice needs |

## 9. Implementation plan

Each numbered row is one commit containing code, tests and documentation, gated by the pre-commit hook. One step is
one Claude Code session, ended with `/clear`. The **exit check** is the independent human verification of the step.

### Step 0: scaffold (this change)
Maven wrapper and POM, package structure, pre-commit hook, `CLAUDE.md`, this document.
**Exit check:** `./mvnw -B clean verify` passes; open questions resolved; hook active (`git config core.hooksPath`
prints `.githooks`); user approval.
**Commits, after approval:** `build:` scaffold and hook; `docs:` `CLAUDE.md`; `docs:` design, prompts and README.

### Step 1: domain values
| Commit | Micro-feature | Tests |
|---|---|---|
| 1.1 | Value types `LearnerId`, `CourseCode`, `Learner`; set `surefire.failIfNoTests` to `true` | `LearnerId`: `L00000`, `L99999`, null, blank, name, digits only, lowercase `l`, four and six digits, non-ASCII digits, surrounding and inner space. `CourseCode`: valid, null, blank, inner space, illegal character, non-ASCII letter and digit, 32 and 33 characters, case-sensitive equality. Learner: empty courses, null elements, defensive copy, unmodifiable |

**Exit check:** loosen one validation; a test must fail.

### Step 2: offering state
| Commit | Micro-feature | Tests |
|---|---|---|
| 2.1 | `OfferingState` construction (I1 to I3, I6), enroll and waitlist changes, queries | Capacity 1, 0, negative; over capacity; duplicate in each list; in both; waitlist with an open seat; defensive copies; last seat; full; already present; waitlist order and position; absent learner |
| 2.2 | Drop with promotion (`SeatRelease`), and leaving the waitlist | Drop: only one, middle, absent; empty waitlist; eligible head; ineligible head, middle, all; predicate throws. Leave: head, middle, tail, absent. Rest keep order; original state unchanged |

**Exit check:** no operation can produce a state that violates I1 to I3 or I6.

### Step 3: contracts and adapters
| Commit | Micro-feature | Tests |
|---|---|---|
| 3.1 | Ports `PrerequisiteRule`, `LearnerDirectory`, `OfferingStore` with `RequiredCourseRule` and the in-memory adapters | Rule: has it, lacks it, no courses, several courses, null. Directory: found, unknown, replaced, null, concurrent saves. Store: initial load, save then load, null |

**Exit check:** `application` imports nothing from `infrastructure` or `cli`.

### Step 4: enroll
`EnrollmentService` and the results grow with the behaviour, so no commit has untested outcomes.

| Commit | Micro-feature | Tests | AC |
|---|---|---|---|
| 4.1 | Service interface with `enroll` and `status`; enroll while seats remain; reject unknown learner | First and last seat; unknown leaves state unchanged; null | 1, 5 |
| 4.2 | Reject missing prerequisite | With seats open and when full; state unchanged | 4 |
| 4.3 | Waitlist when full | First and later positions; ineligible when full does not join | 2 |
| 4.4 | Duplicate requests | Already enrolled; already waiting, eligible and no longer eligible; state unchanged | 2 |

**Exit check:** remove the duplicate check; tests must fail.

### Step 5: drop and promotion
| Commit | Micro-feature | Tests | AC |
|---|---|---|---|
| 5.1 | Drop and promote: release the seat, remove ineligible waiters, promote the earliest eligible one | Empty waitlist: seat reopens, learner may enroll again. FIFO: capacity 1; several drops promote in order; dropped learner rejoins at the end. Ineligible head, middle, all; `removed` order; section 2 worked example; removed learner requests again. Directory fake throws during promotion: state unchanged, service still usable | 3, 4, 5 |
| 5.2 | Reject invalid drops | Unknown, never enrolled, repeated; state unchanged | 5 |
| 5.3 | Leave the waitlist (`LeftWaitlist`) | Head, middle, tail; repeat returns `NotEnrolled`; seats unchanged; rest keep order | 5 |

**Exit check:** reverse promotion order, then skip the eligibility check; tests must fail each time.
Then trace the section 5 pseudocode against the code.

Step 6 was removed with P6; later steps keep their numbers.

### Step 7: concurrency
| Commit | Micro-feature | Tests | AC |
|---|---|---|---|
| 7.1 | Service lock | Many learners for few seats: exact enrolled count, no duplicates or losses; same learner many times: one record; concurrent drops and queue departures: seats refilled, invariants hold | 6 |

**Exit check:** remove the lock; the test must fail in repeated runs. Restore it.

### Step 8: CLI
| Commit | Micro-feature | Tests |
|---|---|---|
| 8.1 | Command parsing | Every command; blank, unknown, missing and extra arguments, malformed ID, extra whitespace |
| 8.2 | Result rendering | Every outcome, including `LeftWaitlist`; drops with and without promotion and removals |
| 8.3 | Session loop; takes the service and a `Consumer<Learner>` for the `learner` command | `exit`, end of input, continues after an error; `learner` passes the record to the consumer, a malformed one passes nothing |
| 8.4 | `Main`: startup arguments, wiring (passes `InMemoryLearnerDirectory.save` as the consumer), end-to-end run | Valid; missing, non-numeric, zero and negative capacity; bad course; exit codes through a separate process. `main` is one line, `System.exit(run(...))`, and the only approved coverage exclusion; `run` is fully covered. Scripted session covering AC 1 to 5 through text input, including replacing a learner's record, leaving the queue and a removed waiter |
| 8.5 | Jar end-to-end test, with no production code and one POM line passing the main class to tests: each test starts a separate `java -jar` process on a jar the test assembles from the compiled classes and the POM's main class, because the real jar is packaged only after the test phase | Happy: enroll, waitlist, FIFO promotion, removed waiter (section 2 worked example), leaving the queue, rejoining after a drop, `exit` and end of input. Failure: unknown and ineligible learner, duplicates, invalid and repeated drops, malformed commands, each followed by `status` proving the state unchanged and the session usable; bad startup arguments. Every test asserts the full standard output, standard error and exit code |

**Exit check:** run the jar by hand with the section 2 worked example.

### Step 9: submission
| Commit | Micro-feature |
|---|---|
| 9.1 | `README.md`: setup, hook, run and test commands, verified from a fresh clone; limitations and follow-up risks |
| 9.2 | `docs/AI_USAGE.md` reviewed by the human; transcripts checked for secrets and personal data |

**Exit check:** fresh clone, `./mvnw -B clean verify`, and every deliverable in the brief is present.

## 10. Acceptance criteria traceability

| AC | Design | Steps |
|---|---|---|
| 1 Enroll with capacity | P1, I1, I5 | 4.1 |
| 2 Waitlist once, no duplicates | I2, I3 | 4.3, 4.4 |
| 3 Drop promotes earliest eligible | I4, I6 | 5.1 |
| 4 Ineligible policy | P2, P3, I5 | 4.2, 5.1 |
| 5 Clear results, no corruption | P7, I6, I7, I8 | 4.1, 5.1, 5.2, 5.3, 8.1 |
| 6 Tests, concurrency | Section 6 | all; 7.1 |
| 7 AI use record | `CLAUDE.md` section 8 | every session; 9.2 |

## 11. Known limitations

- **One course offering only.** Each run handles a single offering; there is no catalog and no second course or term.
- **Registration phase only.** The program simulates enrolling, waiting, dropping and promotion. What happens afterwards
  is not coded: no course in progress, completed or failed, and no graduation. A seat opens only through a drop. The
  completed courses of a learner are operator input for the prerequisite; nothing here adds to them, and the offering has
  no code of its own, so a learner who already took it is not detected.
- Both limits are deliberate and match the brief: its problem statement and scope boundaries ask for one offering's
  enrollment, drop and waitlist-promotion slice, and no acceptance criterion (section 10) needs a later phase.
- State is in memory and lost on exit; one process only.
- Temporary ineligibility can cost a waiting learner their place (P3). It is noticed only when promotion reaches them,
  and they are not notified; only the dropping caller's result lists removals.
- Promotion scans the waitlist, O(n) in the worst case per drop.
- Learner records are entered by the operator and not authenticated; there is no audit log.
- Learner IDs allow at most 100,000 learners (`L00000` to `L99999`).
- The rubric `Course-Registration-Rubric-Score.md` was not supplied, so the work is checked against the brief only.
