package com.courseregistration.waitlist.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.courseregistration.waitlist.application.DefaultEnrollmentService;
import com.courseregistration.waitlist.application.EnrollmentService;
import com.courseregistration.waitlist.application.RequiredCourseRule;
import com.courseregistration.waitlist.domain.CourseCode;
import com.courseregistration.waitlist.domain.Learner;
import com.courseregistration.waitlist.domain.LearnerId;
import com.courseregistration.waitlist.domain.OfferingState;
import com.courseregistration.waitlist.infrastructure.InMemoryLearnerDirectory;
import com.courseregistration.waitlist.infrastructure.InMemoryOfferingStore;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.Reader;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SessionTest {

    private static final CourseCode REQUIRED = new CourseCode("CS-101");
    private static final LearnerId FIRST = new LearnerId("L10001");
    private static final LearnerId SECOND = new LearnerId("L10002");
    private static final OfferingState EMPTY = new OfferingState(1, List.of(), List.of());

    private final InMemoryLearnerDirectory directory = new InMemoryLearnerDirectory();
    private final EnrollmentService service = new DefaultEnrollmentService(
            directory, new RequiredCourseRule(REQUIRED), new InMemoryOfferingStore(EMPTY));
    private final List<Learner> received = new ArrayList<>();
    private final ByteArrayOutputStream output = new ByteArrayOutputStream();
    private final Session session = new Session(service, received::add);

    @Nested
    class NullArguments {

        @Test
        void rejectsNullService() {
            assertThatNullPointerException().isThrownBy(() -> new Session(null, received::add)).withMessage("service");
        }

        @Test
        void rejectsNullLearnerRecords() {
            assertThatNullPointerException()
                    .isThrownBy(() -> new Session(service, null))
                    .withMessage("learnerRecords");
        }

        @Test
        void rejectsNullInput() {
            assertThatNullPointerException()
                    .isThrownBy(() -> session.run(null, new PrintStream(output)))
                    .withMessage("in");
        }

        @Test
        void rejectsNullOutput() {
            assertThatNullPointerException()
                    .isThrownBy(() -> session.run(new BufferedReader(new StringReader("")), null))
                    .withMessage("out");
        }
    }

    @Nested
    class Ending {

        @Test
        void endsWithTheInput() {
            assertThat(run("status")).containsExactly("Capacity: 1, enrolled: [], waitlist: []");
        }

        @Test
        void printsNothingForEmptyInput() {
            assertThat(run()).isEmpty();
        }

        @Test
        void ignoresLinesAfterExit() {
            assertThat(run("status", "exit", "learner L10001 CS-101", "status"))
                    .containsExactly("Capacity: 1, enrolled: [], waitlist: []");
            assertThat(received).isEmpty();
        }

        @Test
        void readsNothingAfterExit() {
            run(new FailingReader("status\nexit\n"));

            assertThat(lines()).containsExactly("Capacity: 1, enrolled: [], waitlist: []");
        }

        @Test
        void passesOnReadFailure() {
            assertThatThrownBy(() -> run(new FailingReader("status\n"))).isInstanceOf(UncheckedIOException.class);
            assertThat(lines()).containsExactly("Capacity: 1, enrolled: [], waitlist: []");
        }
    }

    @Nested
    class Commands {

        @Test
        void passesLearnerRecordToConsumer() {
            assertThat(run("learner L10001 CS-101")).containsExactly("L10001 saved");
            assertThat(received).containsExactly(new Learner(FIRST, Set.of(REQUIRED)));
            assertThat(service.status()).isEqualTo(EMPTY);
        }

        @Test
        void passesEachRecordOfTheSameLearnerInOrder() {
            assertThat(run("learner L10001 CS-101", "learner L10001")).containsExactly("L10001 saved", "L10001 saved");
            assertThat(received)
                    .containsExactly(new Learner(FIRST, Set.of(REQUIRED)), new Learner(FIRST, Set.of()));
        }

        @Test
        void enrolls() {
            saveEligible(FIRST);

            assertThat(run("enroll L10001")).containsExactly("L10001 enrolled");
            assertThat(service.status()).isEqualTo(new OfferingState(1, List.of(FIRST), List.of()));
        }

        @Test
        void drops() {
            saveEligible(FIRST);
            saveEligible(SECOND);
            service.enroll(FIRST);
            service.enroll(SECOND);

            assertThat(run("drop L10001")).containsExactly("L10001 dropped; L10002 promoted");
            assertThat(service.status()).isEqualTo(new OfferingState(1, List.of(SECOND), List.of()));
        }

        @Test
        void listsEveryCommandInHelp() {
            assertThat(run("help")).containsExactly(
                    "learner <id> [course...]  create or replace a learner's completed courses",
                    "enroll <id>               request a seat",
                    "drop <id>                 give up a seat or leave the waitlist",
                    "status                    show capacity, enrolled and waitlist in order",
                    "help                      show this help",
                    "exit                      quit");
        }
    }

    @Nested
    class MalformedInput {

        @Test
        void ignoresBlankLines() {
            assertThat(run("", "  ", "\t", "status")).containsExactly("Capacity: 1, enrolled: [], waitlist: []");
        }

        @Test
        void continuesAfterError() {
            assertThat(run("jump", "status"))
                    .containsExactly("ERROR: Unknown command: 'jump'", "Capacity: 1, enrolled: [], waitlist: []");
        }

        @ParameterizedTest
        @ValueSource(strings = {"learner", "learner l10001 CS-101", "learner L10001 CS.101"})
        void passesNothingForMalformedLearner(String line) {
            assertThat(run(line)).singleElement().asString().startsWith("ERROR: ");
            assertThat(received).isEmpty();
            assertThat(service.status()).isEqualTo(EMPTY);
        }

        @ParameterizedTest
        @ValueSource(strings = {"enroll", "enroll l10001", "drop", "drop L10001 L10002", "drop x"})
        void leavesStateUnchanged(String line) {
            saveEligible(FIRST);
            service.enroll(FIRST);
            OfferingState before = service.status();

            assertThat(run(line)).singleElement().asString().startsWith("ERROR: ");
            assertThat(service.status()).isEqualTo(before);
        }
    }

    private void saveEligible(LearnerId id) {
        directory.save(new Learner(id, Set.of(REQUIRED)));
    }

    private List<String> run(String... input) {
        run(new StringReader(String.join("\n", input)));
        return lines();
    }

    private void run(Reader input) {
        session.run(new BufferedReader(input), new PrintStream(output, true, StandardCharsets.UTF_8));
    }

    private List<String> lines() {
        return output.toString(StandardCharsets.UTF_8).lines().toList();
    }

    /** Supplies its text, then fails where other readers report the end of input. */
    private static final class FailingReader extends Reader {

        private final StringReader text;

        private FailingReader(String text) {
            this.text = new StringReader(text);
        }

        @Override
        public int read(char[] buffer, int offset, int length) throws IOException {
            int count = text.read(buffer, offset, length);
            if (count < 0) {
                throw new IOException("read failed");
            }
            return count;
        }

        @Override
        public void close() {
            text.close();
        }
    }
}
