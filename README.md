- `.claude/` — Claude Code settings and a `/clear` hook that records each AI session (see docs/AI_USAGE.md).

## Run

```
./mvnw -B clean verify
java -jar target/course-waitlist-0.1.0-SNAPSHOT.jar <capacity> <required-course>
```

For example, `... 1 CS-101` starts a session for an offering with one seat that requires `CS-101`. Type `help` for the
commands; `exit` or end of input quits. Commands, IDs and course codes are case-sensitive.
