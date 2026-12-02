package com.courseregistration.waitlist.cli;

import com.courseregistration.waitlist.application.DefaultEnrollmentService;
import com.courseregistration.waitlist.application.EnrollmentService;
import com.courseregistration.waitlist.application.LearnerDirectory;
import com.courseregistration.waitlist.application.PrerequisiteRule;
import com.courseregistration.waitlist.application.RequiredCourseRule;
import com.courseregistration.waitlist.domain.CourseCode;
import com.courseregistration.waitlist.domain.OfferingState;
import com.courseregistration.waitlist.infrastructure.InMemoryLearnerDirectory;
import com.courseregistration.waitlist.infrastructure.InMemoryOfferingStore;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Entry point: checks the startup arguments, wires the application and runs one session. */
public final class Main {

    private static final int SUCCESS = 0;
    private static final int BAD_ARGUMENTS = 2;
    private static final int ARGUMENT_COUNT = 2;
    private static final String USAGE = "Usage: java -jar <jar> <capacity> <required-course>";

    private Main() {
    }

    /**
     * Starts the program and ends the JVM with its exit code: 0 after a session, 2 for bad startup arguments.
     *
     * @param args the capacity and the required course
     */
    // Calls System.exit, which would stop the test JVM. MainProcessTest checks it in a separate process.
    @ExcludeFromCoverageGenerated
    public static void main(String[] args) {
        System.exit(run(args, System.in, System.out, System.err));
    }

    /**
     * Runs the program without ending the JVM. Bad startup arguments print the reason and the usage to {@code err}
     * and nothing is read.
     *
     * @param args the capacity and the required course
     * @param in the commands, in UTF-8
     * @param out receives the replies
     * @param err receives startup errors
     * @return the exit code
     */
    static int run(String[] args, InputStream in, PrintStream out, PrintStream err) {
        EnrollmentService service;
        InMemoryLearnerDirectory directory = new InMemoryLearnerDirectory();
        try {
            service = createService(args, directory);
        } catch (IllegalArgumentException badArgument) {
            err.println("ERROR: " + badArgument.getMessage());
            err.println(USAGE);
            return BAD_ARGUMENTS;
        }
        BufferedReader commands = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        new Session(service, directory::save).run(commands, out);
        return SUCCESS;
    }

    private static EnrollmentService createService(String[] args, LearnerDirectory directory) {
        if (args.length != ARGUMENT_COUNT) {
            throw new IllegalArgumentException(
                    "Expected " + ARGUMENT_COUNT + " arguments but got " + args.length);
        }
        OfferingState initial = new OfferingState(parseCapacity(args[0]), List.of(), List.of());
        PrerequisiteRule prerequisite = new RequiredCourseRule(new CourseCode(args[1]));
        return new DefaultEnrollmentService(directory, prerequisite, new InMemoryOfferingStore(initial));
    }

    private static int parseCapacity(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException notANumber) {
            throw new IllegalArgumentException(
                    "Capacity must be a whole number up to " + Integer.MAX_VALUE + ": '" + text + "'", notANumber);
        }
    }
}
