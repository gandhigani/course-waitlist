# Course Waitlist

Enrollment, dropping and first-in-first-out waitlist promotion for **one** course offering: a Java 21 command-line
program with an in-memory store and no runtime dependencies.

- A learner who meets the prerequisite gets a seat while seats remain, and otherwise joins the waitlist once.
- When an enrolled learner drops, the earliest eligible waiter is promoted.
- **Prerequisite:** one required course, fixed at startup, must be among the learner's completed courses.
- **Ineligible learners:** a request is rejected. A waiter found ineligible when a seat reaches them is skipped *and
  removed*, and the next is tried; to wait again they must request again, at the end of the queue.

All policies, invariants and trade-offs are in [docs/DESIGN.md](docs/DESIGN.md).

## Set up

Needs a JDK, 21 or newer (check with `java -version`). Maven is not needed: the wrapper downloads it, so the first
build needs internet access. On Windows use `mvnw.cmd` in place of `./mvnw`.

From the project folder, build the program:

```
./mvnw -B clean verify
```

To contribute, also turn on the pre-commit hook, which runs the same build before each commit:

```
git config core.hooksPath .githooks
```

## Run

```
java -jar target/course-waitlist-0.1.0-SNAPSHOT.jar <capacity> <required-course>
```

| Argument | Meaning |
|---|---|
| `<capacity>` | Number of seats, at least 1 |
| `<required-course>` | Course a learner must have completed: 1 to 32 letters, digits, `-` or `_` |

For one seat requiring `CS-101`:

```
java -jar target/course-waitlist-0.1.0-SNAPSHOT.jar 1 CS-101
```

The program prints no prompt. Type one command per line and press Enter. Bad startup arguments print the reason and
the usage, and exit with code 2; a normal session exits with 0.

## Use

| Command | Effect |
|---|---|
| `learner <id> [course...]` | Create a learner, or replace their whole list of completed courses |
| `enroll <id>` | Request a seat |
| `drop <id>` | Give up a seat, or leave the waitlist |
| `status` | Show capacity, then enrolled and waiting learners in order |
| `help` | List the commands |
| `exit` | Quit; end of input (Ctrl-D, or Ctrl-Z then Enter on Windows) also quits |

A learner ID is `L` and five digits, such as `L10001`. Commands, IDs and course codes are case-sensitive. Create a
learner before enrolling them. Blank lines are ignored.

### Example

These lines can be typed, or saved in a file and run with `java -jar ... 1 CS-101 < file`:

```
learner L10001 CS-101
learner L10002 CS-101
learner L10003 CS-101
enroll L10001
enroll L10002
enroll L10003
enroll L10002
learner L10002
drop L10001
drop L10001
enroll 10001
status
exit
```

Output. `learner L10002` cleared their courses, so they lost eligibility while waiting:

```
L10001 saved
L10002 saved
L10003 saved
L10001 enrolled
L10002 waitlisted at position 1
L10003 waitlisted at position 2
L10002 is already waitlisted at position 1
L10002 saved
L10001 dropped; removed as ineligible: [L10002]; L10003 promoted
REJECTED: L10001 is neither enrolled nor waitlisted
ERROR: Learner ID must be 'L' followed by exactly five digits: '10001'
Capacity: 1, enrolled: [L10003], waitlist: []
```

`REJECTED` is a valid command that the rules refuse; `ERROR` is a malformed command. Neither changes anything, and the
session goes on.

## Test

| Purpose | Command |
|---|---|
| Everything: compile, tests, coverage check, jar | `./mvnw -B clean verify` |
| One test class | `./mvnw -B test -Dtest=OfferingStateTest` |
| End to end, through `java -jar` in separate processes | `./mvnw -B test -Dtest='JarEndToEndTest*'` |
| Concurrency | `./mvnw -B test -Dtest=DefaultEnrollmentServiceConcurrencyTest` |

The build fails below 100% line and branch coverage; after `verify`, see `target/site/jacoco/index.html`. The single
exclusion is `Main.main`, which ends the JVM and is tested in a separate process.

## Project layout

| Path | Content |
|---|---|
| `src/main/java/.../domain` | Values, offering state and its invariants |
| `src/main/java/.../application` | Enrollment service, results and ports |
| `src/main/java/.../infrastructure` | In-memory adapters |
| `src/main/java/.../cli` | Parsing, rendering, session and `Main` |
| [docs/DESIGN.md](docs/DESIGN.md) | Design specification and acceptance criteria traceability |
| [docs/AI_USAGE.md](docs/AI_USAGE.md) | AI use record; transcripts in `docs/ai-sessions`, a design prompt in `docs/prompts` |
| [CLAUDE.md](CLAUDE.md) | Engineering rules |
| `.claude/` | Claude Code settings and the `/clear` hook that records each AI session |
| `.githooks/` | Pre-commit gate |

## Limitations and follow-up risks

- **One offering, registration phase only.** No course in progress, completed or failed, and no graduation. This is
  the slice the brief asks for; see [design section 11](docs/DESIGN.md#11-known-limitations).
- State is in memory: it is lost on exit and belongs to one process. A shared store would need transactions.
- Calls from threads of one process are serialised by a lock. It is non-fair, so "earliest" means first accepted.
- A waiter who is briefly ineligible when a seat reaches them loses their place and is not notified.
- Learner records are typed by the operator: there is no authentication and no audit log.
- Promotion scans the waitlist, so a drop takes time proportional to its length in the worst case.
