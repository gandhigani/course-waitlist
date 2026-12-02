# CLAUDE.md

Rules for anyone, human or AI, changing this repository. `docs/DESIGN.md` says **what** to build and in which order;
this file says **how**. If the two conflict, or a request conflicts with either, stop and ask.

## 1. Project

Enrollment, drop and FIFO waitlist promotion for **one** course offering: a Java 21 command-line program with an
in-memory store. It is a bounded assessment; correctness, focused tests and evidence of review beat feature count.

Out of scope, do not add: frontend, HTTP API, database, course catalog, multiple offerings or terms, payments,
authentication, deployment, configurable policy engine, dependency-injection framework.

## 2. Commands

| Purpose | Command |
|---|---|
| Full gate (compile, tests, coverage, jar) | `./mvnw -B clean verify` |
| One test class | `./mvnw -B test -Dtest=ClassName` |
| One nested group | `./mvnw -B test -Dtest='ClassName$NestedName'` |
| Coverage report | `target/site/jacoco/index.html` after `verify` |
| Run (available from design step 8) | `java -jar target/course-waitlist-0.1.0-SNAPSHOT.jar` |

JDK 21 or newer is required. Code is compiled with `--release 21`, so do not use later APIs or preview features.

## 3. Workflow

One Claude Code session covers one step of `docs/DESIGN.md`. For each micro-feature in that step:

1. **Read** its row in the plan, the rules it relies on and the code it touches.
2. **Interface first.** Write or extend the interface and its Javadoc contract before any implementation.
3. **Red.** Write the tests, run them and see them fail for the expected reason.
4. **Green.** Write the least code that passes.
5. **Refactor** with tests green.
6. **Document** in the same change: Javadoc, plus `docs/DESIGN.md` or `README.md` if behaviour, API or commands changed.
7. **Gate.** Run `./mvnw -B clean verify` before committing; the pre-commit hook repeats it.
8. **Review** `git diff` against section 9, then commit.
9. Stop at the end of the step and report. Do not start the next step unasked.

Ask instead of guessing when a rule is missing from the design. Agreed changes go into `docs/DESIGN.md` in the same commit.

## 4. Commits

- **One micro-feature per commit.** If the subject needs "and", split it.
- A commit contains the code, its tests and its documentation. Never commit code "with tests to follow".
- A commit contains nothing unrelated. Refactoring of existing code is its own `refactor:` commit.
- **Every commit must pass the full gate.** Compile, all tests and coverage, in the state being committed.
  Stage only intended files, and leave no unstaged source changes that the passing build depended on.
- The gate is enforced by `.githooks/pre-commit`, which runs `./mvnw -q -B clean verify` and blocks the commit on
  failure, or when `src`, `pom.xml`, `.mvn` or `mvnw` has unstaged or untracked changes.
  Enable it once per clone with `git config core.hooksPath .githooks`. Check that it is set before the first commit of
  a session.
- Never disable, edit or bypass the hook without an explicit request from the user.
- Never bypass the gate: no `-DskipTests`, `-Dmaven.test.skip`, `-Djacoco.skip`, `--no-verify`, disabled tests,
  lowered thresholds or coverage exclusions beyond those section 7 allows. If it fails, fix the cause or report the failure.
- Claude commits only when the user asked for commits in that session. It never pushes, amends, rebases, resets or
  force-updates without an explicit request.
- Format: Conventional Commits, imperative, subject of at most 72 characters.

```
feat(application): reject enrollment when prerequisite is missing

Why the change is needed and any decision worth recording.

Design: step 4.2
```

Types: `feat`, `fix`, `test`, `refactor`, `docs`, `build`, `chore`. Scopes: `domain`, `application`, `infrastructure`, `cli`.

A bug fix starts with a failing test that reproduces the bug, committed together with the fix.

## 5. Architecture

Base package `com.courseregistration.waitlist`.

| Package | Holds | May depend on |
|---|---|---|
| `domain` | Immutable values, offering state, invariants | JDK |
| `application` | Service interface, results, ports, service implementation | `domain` |
| `infrastructure` | In-memory port implementations | `application`, `domain` |
| `cli` | Parsing, rendering, loop, `Main` (wiring) | all of the above |

- No dependency cycles. Only `Main` names concrete implementations; everything else takes interfaces.
- **Interface first** at behaviour boundaries: the service and its ports. Values (records, enums) and
  package-internal helpers do not need an interface. Do not add one for a class that is not a boundary.
- Constructor injection. No static mutable state, singletons or service locators.
- All enrollment rules live in `domain` and `application`. The CLI only translates text to calls and results to text.
- Each class has one reason to change. Default to package-private; make public only what another package uses.
- No abstraction for a hypothetical future need.
- No new runtime dependency. A new test dependency or build plugin needs user approval.

## 6. Java

**Values and immutability**
- Records for values and results. Validate in the compact constructor; defensively copy collections
  with `List.copyOf` / `Set.copyOf` (`Set.copyOf` does not keep order, so ordered data uses `List`).
- Wrap identifiers (`LearnerId`), do not pass raw strings across boundaries.
- Fields `private final`; classes `final` unless designed for extension.

**Types**
- Sealed interface plus records for closed outcomes; handle with exhaustive `switch` and **no `default`**, so a new
  outcome fails compilation.
- `Optional` only as a return type or as a component of a result record (`Dropped.promoted`).
- Never return or accept `null`; check with `Objects.requireNonNull(x, "x")`.
- Return empty collections, never `null`. No raw types. `@SuppressWarnings` needs a comment saying why.
- `var` only when the type is obvious from the right-hand side.

**Errors**
- Expected business outcomes (full, duplicate, ineligible, not enrolled) are **result values**, not exceptions.
- Exceptions signal programming errors or broken invariants: `IllegalArgumentException`, `IllegalStateException`,
  `NullPointerException` from `requireNonNull`. Messages name the offending value.
- Never catch `Exception` or `Throwable`, swallow an exception, or use one for control flow.
- Validate first and mutate last, so a failure leaves state unchanged.

**Concurrency**
- Every read-decide-write on offering state happens under the one service lock: `lock()`, then `try`/`finally unlock()`.
- No check-then-act outside the lock. No I/O or printing while holding it.
- Document thread-safety in the Javadoc of every stateful class.

**Style**
- Follow `.editorconfig`: 4 spaces, 120 columns, no wildcard imports.
- Intent-revealing names, no abbreviations. Methods do one thing; aim for at most 20 lines and 3 parameters.
- Guard clauses over nesting. No magic values, dead code, commented-out code or `TODO`.
- Streams for clear transformations, loops when there are side effects.
- Inject `InputStream`/`PrintStream` (or reader/writer); only `Main` touches `System.in`, `System.out`, `System.exit`.
- Compiler warnings are errors (`-Xlint:all`). Fix them, do not suppress them.

## 7. Tests

JUnit and AssertJ. No mocking library: use the real in-memory adapters or a small hand-written fake.

- **100% line and branch coverage**, enforced by the build. This is a floor: a covered line whose result is not
  asserted is untested.
- Coverage applies to production Java in `src/main/java` only. Hooks, scripts, configuration and compiler-generated
  members (such as record accessors) need no coverage tests.
- **Exclusions only for genuinely unreachable code**, such as a defensive default on an exhaustive sealed switch, where
  no input can reach it. Hard-to-test is not unreachable. Prefer code that needs no exclusion: an exhaustive switch
  without `default` already counts as covered.
  - Isolate the unreachable code in the smallest possible method annotated `@ExcludeFromCoverageGenerated`, with a comment
    directly above it saying why it cannot be reached. JaCoCo ignores methods carrying a class-retained annotation whose
    name contains `Generated`; add that annotation only when first needed.
  - One approved exception that is reachable: `Main.main`, a single line calling `System.exit(run(...))`, which would stop
    the test JVM. It carries the same annotation and comment; `run` is fully covered, and a separate-process test checks
    the exit codes. Any other exception needs user approval.
  - Never annotate a class, exclude files in the POM or lower `coverage.minimum`. Report every exclusion in the step summary.
- Test through the interface contract, not private methods. Mirror the production package; name classes `XxxTest`.
- Methods describe behaviour (`promotesEarliestEligibleLearner`). Group by operation with `@Nested`. Arrange, act,
  assert; one behaviour per test. `@ParameterizedTest` for input tables.
- **Assert the result and the full resulting state.** For every rejected or duplicate request, assert the state is
  equal to the state before.
- Each micro-feature covers, where they apply: happy path; boundaries (capacity 1, last seat, empty and single-entry
  waitlist); invalid input (null, blank, malformed, too long); duplicates and repeats; ordering; eligibility changing
  while waiting; failure of a collaborator leaving state unchanged; concurrent callers.
- Deterministic and independent: no sleeps, wall clock, unseeded randomness, network, shared state or order dependence.
  Concurrency tests coordinate with latches and bounded waits.
- Never weaken, delete or disable a test to get green. If a test is wrong, say why and change it explicitly.
- Check that a new test can fail: break the rule it protects, see red, restore.

## 8. Documentation

- Every public or protected type and member in production code has Javadoc; `-Xdoclint` fails the build otherwise.
- Interfaces carry the contract: meaning, preconditions, each outcome, state effects, thread-safety. Implementations
  document only what differs.
- Comments explain **why**. Delete comments that restate code.
- `docs/DESIGN.md` is the source of truth for rules and invariants; keep it in step with the code.
- `README.md` holds setup, run and test commands and known limitations. Run every command you document.

**AI use record** (`docs/AI_USAGE.md`, `docs/ai-sessions/`)
- Drafts come from the `/clear` hook. **The user alone** confirms Accepted/Edited/Rejected and removes `DRAFT`.
- Claude must not invent prompts, decisions, human review or verification results.
- Report verification as the command run and its actual outcome, so it can be recorded.
- Never put credentials, secrets or personal data in prompts, code, tests, logs or docs. Identify learners by
  invented ID numbers such as `L10001`, never by name.

## 9. Definition of done

- [ ] Matches its design row, and nothing beyond it was added
- [ ] Interface contract written before implementation
- [ ] Happy path and applicable edge cases tested; new tests were seen failing first
- [ ] Rejected requests proven to leave state unchanged
- [ ] `./mvnw -B clean verify` passes with no warnings and full coverage
- [ ] Package dependencies respected; nothing needlessly public
- [ ] Javadoc, design and README updated where affected
- [ ] No secrets, dead code, `TODO`s or unrelated changes
- [ ] Exactly one micro-feature in the commit
