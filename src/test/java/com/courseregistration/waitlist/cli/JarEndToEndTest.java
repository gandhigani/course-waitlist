package com.courseregistration.waitlist.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Runs the program as a user does: {@code java -jar}, text in, text and an exit code out.
 *
 * <p>The packaged jar does not exist yet when tests run, so this assembles one from the same classes and main class.
 */
class JarEndToEndTest {

    private static final String USAGE = "Usage: java -jar <jar> <capacity> <required-course>";

    @TempDir
    private static Path jarDirectory;
    private static Path jar;

    @TempDir
    private Path runDirectory;

    @BeforeAll
    static void assembleJar() throws IOException, URISyntaxException {
        jar = jarDirectory.resolve("course-waitlist.jar");
        Path classes = Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        // Set by the POM from the property that names the real jar's main class.
        manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, System.getProperty("main.class"));
        try (OutputStream file = Files.newOutputStream(jar);
                JarOutputStream target = new JarOutputStream(file, manifest);
                Stream<Path> paths = Files.walk(classes)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                target.putNextEntry(new JarEntry(classes.relativize(path).toString().replace('\\', '/')));
                Files.copy(path, target);
            }
        }
    }

    @Nested
    class Happy {

        @Test
        void enrollsWhileSeatsRemainThenWaitlists() throws Exception {
            assertSession("2",
                    List.of(
                            "learner L10001 CS-101",
                            "learner L10002 CS-100 CS-101",
                            "learner L10003 CS-101",
                            "enroll L10001",
                            "enroll L10002",
                            "enroll L10003",
                            "status"),
                    List.of(
                            "L10001 saved",
                            "L10002 saved",
                            "L10003 saved",
                            "L10001 enrolled",
                            "L10002 enrolled",
                            "L10003 waitlisted at position 1",
                            "Capacity: 2, enrolled: [L10001, L10002], waitlist: [L10003]"));
        }

        @Test
        void promotesInQueueOrderUntilNobodyWaits() throws Exception {
            assertFullSession(
                    List.of("drop L10001", "status", "drop L10002", "status", "drop L10003", "drop L10004", "status"),
                    List.of(
                            "L10001 dropped; L10002 promoted",
                            "Capacity: 1, enrolled: [L10002], waitlist: [L10003, L10004]",
                            "L10002 dropped; L10003 promoted",
                            "Capacity: 1, enrolled: [L10003], waitlist: [L10004]",
                            "L10003 dropped; L10004 promoted",
                            "L10004 dropped",
                            "Capacity: 1, enrolled: [], waitlist: []"));
        }

        @Test
        void followsTheDesignWorkedExample() throws Exception {
            assertFullSession(
                    List.of(
                            "learner L10002",
                            "drop L10001",
                            "status",
                            "learner L10002 CS-101",
                            "enroll L10002",
                            "status",
                            "drop L10003",
                            "status"),
                    List.of(
                            "L10002 saved",
                            "L10001 dropped; removed as ineligible: [L10002]; L10003 promoted",
                            "Capacity: 1, enrolled: [L10003], waitlist: [L10004]",
                            "L10002 saved",
                            "L10002 waitlisted at position 2",
                            "Capacity: 1, enrolled: [L10003], waitlist: [L10004, L10002]",
                            "L10003 dropped; L10004 promoted",
                            "Capacity: 1, enrolled: [L10004], waitlist: [L10002]"));
        }

        @Test
        void reopensTheSeatWhenEveryWaiterIsIneligible() throws Exception {
            assertFullSession(
                    List.of("learner L10002", "learner L10003", "learner L10004", "drop L10001", "status"),
                    List.of(
                            "L10002 saved",
                            "L10003 saved",
                            "L10004 saved",
                            "L10001 dropped; removed as ineligible: [L10002, L10003, L10004]",
                            "Capacity: 1, enrolled: [], waitlist: []"));
        }

        @Test
        void letsWaiterLeaveTheQueue() throws Exception {
            assertFullSession(
                    List.of("drop L10003", "status"),
                    List.of(
                            "L10003 left the waitlist",
                            "Capacity: 1, enrolled: [L10001], waitlist: [L10002, L10004]"));
        }

        @Test
        void letsDroppedLearnerRejoinAtTheEnd() throws Exception {
            assertFullSession(
                    List.of("drop L10001", "enroll L10001", "status"),
                    List.of(
                            "L10001 dropped; L10002 promoted",
                            "L10001 waitlisted at position 3",
                            "Capacity: 1, enrolled: [L10002], waitlist: [L10003, L10004, L10001]"));
        }

        @Test
        void keepsEnrolledLearnerWhoLosesEligibility() throws Exception {
            assertFullSession(
                    List.of("learner L10001", "status"),
                    List.of(
                            "L10001 saved",
                            "Capacity: 1, enrolled: [L10001], waitlist: [L10002, L10003, L10004]"));
        }

        @Test
        void stopsAtExit() throws Exception {
            assertFullSession(List.of("exit", "drop L10001", "status"), List.of());
        }

        @Test
        void stopsAtEndOfInput() throws Exception {
            assertSession("1", List.of(), List.of());
        }

        @Test
        void listsCommandsInHelp() throws Exception {
            assertSession("1", List.of("help"), List.of(
                    "learner <id> [course...]  create or replace a learner's completed courses",
                    "enroll <id>               request a seat",
                    "drop <id>                 give up a seat or leave the waitlist",
                    "status                    show capacity, enrolled and waitlist in order",
                    "help                      show this help",
                    "exit                      quit"));
        }
    }

    @Nested
    class Failure {

        private static final String UNCHANGED = "Capacity: 1, enrolled: [L10001], waitlist: [L10002, L10003, L10004]";

        @Test
        void rejectsRequestsAndKeepsTheState() throws Exception {
            assertFullSession(
                    List.of(
                            "enroll L99999", "status",
                            "drop L99999", "status",
                            "learner L10005 CS-100",
                            "enroll L10005", "status",
                            "drop L10005", "status",
                            "enroll L10001", "status",
                            "enroll L10003", "status"),
                    List.of(
                            "REJECTED: L99999 is not a known learner", UNCHANGED,
                            "REJECTED: L99999 is not a known learner", UNCHANGED,
                            "L10005 saved",
                            "REJECTED: L10005 has not completed the required course", UNCHANGED,
                            "REJECTED: L10005 is neither enrolled nor waitlisted", UNCHANGED,
                            "L10001 is already enrolled", UNCHANGED,
                            "L10003 is already waitlisted at position 2", UNCHANGED));
        }

        @Test
        void rejectsIneligibleLearnerWhileSeatIsOpen() throws Exception {
            assertSession("1",
                    List.of("learner L10001", "enroll L10001", "status"),
                    List.of(
                            "L10001 saved",
                            "REJECTED: L10001 has not completed the required course",
                            "Capacity: 1, enrolled: [], waitlist: []"));
        }

        @Test
        void rejectsRepeatedDropAndKeepsTheState() throws Exception {
            assertFullSession(
                    List.of("drop L10001", "status", "drop L10001", "status"),
                    List.of(
                            "L10001 dropped; L10002 promoted",
                            "Capacity: 1, enrolled: [L10002], waitlist: [L10003, L10004]",
                            "REJECTED: L10001 is neither enrolled nor waitlisted",
                            "Capacity: 1, enrolled: [L10002], waitlist: [L10003, L10004]"));
        }

        @ParameterizedTest
        @CsvSource(quoteCharacter = '"', value = {
            "jump, Unknown command: 'jump'",
            "ENROLL L10001, Unknown command: 'ENROLL'",
            "enroll, Usage: enroll <id>",
            "drop L10001 L10002, Usage: drop <id>",
            "learner, Usage: learner <id> [course...]",
            "status now, Usage: status",
            "exit now, Usage: exit",
            "enroll l10001, Learner ID must be 'L' followed by exactly five digits: 'l10001'",
            "drop Alice, Learner ID must be 'L' followed by exactly five digits: 'Alice'",
            "learner L10002 CS.101, \"Course code must be 1 to 32 letters, digits, '-' or '_': 'CS.101'\""
        })
        void reportsMalformedCommandAndKeepsTheState(String line, String reason) throws Exception {
            // The drop shows that records are intact too: L10002 is still eligible.
            assertFullSession(
                    List.of(line, "", "status", "drop L10001"),
                    List.of("ERROR: " + reason, UNCHANGED, "L10001 dropped; L10002 promoted"));
        }

        @ParameterizedTest
        @CsvSource(quoteCharacter = '"', value = {
            "\"\", Expected 2 arguments but got 0",
            "1, Expected 2 arguments but got 1",
            "1 CS-101 CS-102, Expected 2 arguments but got 3",
            "one CS-101, Capacity must be a whole number up to 2147483647: 'one'",
            "0 CS-101, Capacity must be at least 1: 0",
            "-1 CS-101, Capacity must be at least 1: -1",
            "1 CS.101, \"Course code must be 1 to 32 letters, digits, '-' or '_': 'CS.101'\""
        })
        void rejectsBadStartupArguments(String arguments, String reason) throws Exception {
            List<String> words = arguments.isEmpty() ? List.of() : List.of(arguments.split(" "));

            assertThat(start(words, List.of("status")))
                    .isEqualTo(new ProgramRun(2, List.of(), List.of("ERROR: " + reason, USAGE)));
        }
    }

    /** Runs the lines after a prologue that leaves L10001 enrolled and L10002 to L10004 waiting for the one seat. */
    private void assertFullSession(List<String> input, List<String> expectedOutput) throws Exception {
        List<String> prologue = List.of(
                "learner L10001 CS-101",
                "learner L10002 CS-101",
                "learner L10003 CS-101",
                "learner L10004 CS-101",
                "enroll L10001",
                "enroll L10002",
                "enroll L10003",
                "enroll L10004");
        List<String> prologueOutput = List.of(
                "L10001 saved",
                "L10002 saved",
                "L10003 saved",
                "L10004 saved",
                "L10001 enrolled",
                "L10002 waitlisted at position 1",
                "L10003 waitlisted at position 2",
                "L10004 waitlisted at position 3");
        assertSession("1", concat(prologue, input), concat(prologueOutput, expectedOutput));
    }

    private void assertSession(String capacity, List<String> input, List<String> expectedOutput) throws Exception {
        assertThat(start(List.of(capacity, "CS-101"), input))
                .isEqualTo(new ProgramRun(0, expectedOutput, List.of()));
    }

    private ProgramRun start(List<String> arguments, List<String> input) throws Exception {
        return ProgramRun.of(runDirectory, concat(List.of("-jar", jar.toString()), arguments), input);
    }

    private static List<String> concat(List<String> first, List<String> second) {
        List<String> all = new ArrayList<>(first);
        all.addAll(second);
        return all;
    }
}
