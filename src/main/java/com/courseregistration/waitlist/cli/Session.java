package com.courseregistration.waitlist.cli;

import com.courseregistration.waitlist.application.EnrollmentService;
import com.courseregistration.waitlist.domain.Learner;
import java.io.BufferedReader;
import java.io.PrintStream;
import java.util.Iterator;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Runs commands from a text input, one per line, until told to exit or the input ends.
 *
 * <p>Not thread-safe: run one session per instance at a time.
 */
final class Session {

    private static final String HELP = """
            learner <id> [course...]  create or replace a learner's completed courses
            enroll <id>               request a seat
            drop <id>                 give up a seat or leave the waitlist
            status                    show capacity, enrolled and waitlist in order
            help                      show this help
            exit                      quit""";

    private final CommandParser parser = new CommandParser();
    private final ResultRenderer renderer = new ResultRenderer();
    private final EnrollmentService service;
    private final Consumer<Learner> learnerRecords;

    /**
     * Creates a session.
     *
     * @param service handles enroll, drop and status
     * @param learnerRecords receives each record the {@code learner} command creates or replaces
     * @throws NullPointerException if an argument is null
     */
    Session(EnrollmentService service, Consumer<Learner> learnerRecords) {
        this.service = Objects.requireNonNull(service, "service");
        this.learnerRecords = Objects.requireNonNull(learnerRecords, "learnerRecords");
    }

    /**
     * Runs the session. A command that is not well-formed prints {@code ERROR: <reason>} and changes nothing.
     *
     * <p>Lines are read only as needed: nothing after an {@code exit} line is read.
     *
     * @param in the commands
     * @param out receives the replies
     * @throws NullPointerException if an argument is null
     * @throws java.io.UncheckedIOException if reading fails
     */
    void run(BufferedReader in, PrintStream out) {
        Objects.requireNonNull(in, "in");
        Objects.requireNonNull(out, "out");
        Iterator<String> lines = in.lines().iterator();
        boolean running = true;
        while (running && lines.hasNext()) {
            running = execute(parser.parse(lines.next()), out);
        }
    }

    /** Returns whether the session goes on. */
    private boolean execute(Command command, PrintStream out) {
        switch (command) {
            case Command.SaveLearner save -> out.println(save(save.learner()));
            case Command.Enroll enroll -> out.println(renderer.render(enroll.id(), service.enroll(enroll.id())));
            case Command.Drop drop -> out.println(renderer.render(drop.id(), service.drop(drop.id())));
            case Command.Status ignored -> out.println(renderer.render(service.status()));
            case Command.Help ignored -> out.println(HELP);
            case Command.Invalid invalid -> out.println("ERROR: " + invalid.reason());
            case Command.Blank ignored -> { }
            case Command.Exit ignored -> {
                return false;
            }
        }
        return true;
    }

    private String save(Learner learner) {
        learnerRecords.accept(learner);
        return learner.id().value() + " saved";
    }
}
