package com.courseregistration.waitlist.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class MainTest {

    private static final String USAGE = "Usage: java -jar <jar> <capacity> <required-course>";

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    @Nested
    class StartupArguments {

        @ParameterizedTest
        @ValueSource(strings = {"1", "30"})
        void acceptsCapacityAndCourse(String capacity) {
            assertThat(run(List.of("status"), capacity, "CS-101")).isZero();
            assertThat(lines(out)).containsExactly("Capacity: " + capacity + ", enrolled: [], waitlist: []");
            assertThat(lines(err)).isEmpty();
        }

        @Test
        void rejectsNoArguments() {
            assertRejected("Expected 2 arguments but got 0");
        }

        @Test
        void rejectsMissingCourse() {
            assertRejected("Expected 2 arguments but got 1", "1");
        }

        @Test
        void rejectsExtraArgument() {
            assertRejected("Expected 2 arguments but got 3", "1", "CS-101", "CS-102");
        }

        @ParameterizedTest
        @ValueSource(strings = {"one", "", "1.5", "2147483648"})
        void rejectsNonNumericCapacity(String capacity) {
            assertRejected("Capacity must be a whole number up to 2147483647: '" + capacity + "'", capacity, "CS-101");
        }

        @ParameterizedTest
        @ValueSource(strings = {"0", "-1"})
        void rejectsCapacityBelowOne(String capacity) {
            assertRejected("Capacity must be at least 1: " + capacity, capacity, "CS-101");
        }

        @ParameterizedTest
        @CsvSource({"''", "CS 101", "CS.101"})
        void rejectsMalformedCourse(String course) {
            assertRejected("Course code must be 1 to 32 letters, digits, '-' or '_': '" + course + "'", "1", course);
        }

        private void assertRejected(String reason, String... arguments) {
            assertThat(run(List.of("status"), arguments)).isEqualTo(2);
            assertThat(lines(out)).isEmpty();
            assertThat(lines(err)).containsExactly("ERROR: " + reason, USAGE);
        }
    }

    @Nested
    class ScriptedSession {

        @Test
        void coversAcceptanceCriteriaThroughText() {
            List<String> script = List.of(
                    "learner L10001 CS-101",
                    "learner L10002 CS-101 CS-102",
                    "learner L10003 CS-101",
                    "learner L10004 CS-101",
                    "learner L10005 CS-102",
                    "enroll L10001",                // AC 1
                    "enroll L10005",                // AC 4
                    "enroll L10002",                // AC 2
                    "enroll L10003",
                    "enroll L10004",
                    "enroll L10002",
                    "learner L10002 CS-102",        // loses eligibility while waiting
                    "drop L10001",                  // AC 3 and 4
                    "status",
                    "drop L10004",                  // leaves the queue
                    "drop L10004",                  // AC 5
                    "enroll L99999",
                    "drop L99999",
                    "learner L10002 CS-101",
                    "enroll L10002",
                    "status",
                    "exit");

            assertThat(run(script, "1", "CS-101")).isZero();
            assertThat(lines(out)).containsExactly(
                    "L10001 saved",
                    "L10002 saved",
                    "L10003 saved",
                    "L10004 saved",
                    "L10005 saved",
                    "L10001 enrolled",
                    "REJECTED: L10005 has not completed the required course",
                    "L10002 waitlisted at position 1",
                    "L10003 waitlisted at position 2",
                    "L10004 waitlisted at position 3",
                    "L10002 is already waitlisted at position 1",
                    "L10002 saved",
                    "L10001 dropped; removed as ineligible: [L10002]; L10003 promoted",
                    "Capacity: 1, enrolled: [L10003], waitlist: [L10004]",
                    "L10004 left the waitlist",
                    "REJECTED: L10004 is neither enrolled nor waitlisted",
                    "REJECTED: L99999 is not a known learner",
                    "REJECTED: L99999 is not a known learner",
                    "L10002 saved",
                    "L10002 waitlisted at position 1",
                    "Capacity: 1, enrolled: [L10003], waitlist: [L10002]");
            assertThat(lines(err)).isEmpty();
        }

        @Test
        void readsInputAsUtf8() {
            run(List.of("zażółć"), "1", "CS-101");

            assertThat(lines(out)).containsExactly("ERROR: Unknown command: 'zażółć'");
        }
    }

    private int run(List<String> input, String... arguments) {
        InputStream in = new ByteArrayInputStream(String.join("\n", input).getBytes(StandardCharsets.UTF_8));
        return Main.run(arguments, in, printer(out), printer(err));
    }

    private static PrintStream printer(ByteArrayOutputStream target) {
        return new PrintStream(target, true, StandardCharsets.UTF_8);
    }

    private static List<String> lines(ByteArrayOutputStream text) {
        return text.toString(StandardCharsets.UTF_8).lines().toList();
    }
}
