package com.courseregistration.waitlist.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import com.courseregistration.waitlist.cli.Command.Blank;
import com.courseregistration.waitlist.cli.Command.Drop;
import com.courseregistration.waitlist.cli.Command.Enroll;
import com.courseregistration.waitlist.cli.Command.Exit;
import com.courseregistration.waitlist.cli.Command.Help;
import com.courseregistration.waitlist.cli.Command.Invalid;
import com.courseregistration.waitlist.cli.Command.SaveLearner;
import com.courseregistration.waitlist.cli.Command.Status;
import com.courseregistration.waitlist.domain.CourseCode;
import com.courseregistration.waitlist.domain.Learner;
import com.courseregistration.waitlist.domain.LearnerId;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CommandParserTest {

    private static final LearnerId LEARNER = new LearnerId("L10001");
    private static final CourseCode COURSE = new CourseCode("CS-101");
    private static final CourseCode OTHER_COURSE = new CourseCode("CS-102");

    private final CommandParser parser = new CommandParser();

    @Nested
    class WellFormedLines {

        @Test
        void parsesLearnerWithoutCourses() {
            assertThat(parser.parse("learner L10001")).isEqualTo(new SaveLearner(new Learner(LEARNER, Set.of())));
        }

        @Test
        void parsesLearnerWithSeveralCourses() {
            assertThat(parser.parse("learner L10001 CS-101 CS-102"))
                    .isEqualTo(new SaveLearner(new Learner(LEARNER, Set.of(COURSE, OTHER_COURSE))));
        }

        @Test
        void acceptsRepeatedCourseOnce() {
            assertThat(parser.parse("learner L10001 CS-101 CS-101"))
                    .isEqualTo(new SaveLearner(new Learner(LEARNER, Set.of(COURSE))));
        }

        @Test
        void parsesEnroll() {
            assertThat(parser.parse("enroll L10001")).isEqualTo(new Enroll(LEARNER));
        }

        @Test
        void parsesDrop() {
            assertThat(parser.parse("drop L10001")).isEqualTo(new Drop(LEARNER));
        }

        @Test
        void parsesStatus() {
            assertThat(parser.parse("status")).isEqualTo(new Status());
        }

        @Test
        void parsesHelp() {
            assertThat(parser.parse("help")).isEqualTo(new Help());
        }

        @Test
        void parsesExit() {
            assertThat(parser.parse("exit")).isEqualTo(new Exit());
        }

        @ParameterizedTest
        @ValueSource(strings = {"  enroll L10001  ", "enroll    L10001", "\tenroll\tL10001\t", "enroll L10001\r"})
        void ignoresExtraWhitespace(String line) {
            assertThat(parser.parse(line)).isEqualTo(new Enroll(LEARNER));
        }

        @ParameterizedTest
        @ValueSource(strings = {"", " ", "\t", " \t "})
        void recognisesBlankLine(String line) {
            assertThat(parser.parse(line)).isEqualTo(new Blank());
        }
    }

    @Nested
    class MalformedLines {

        @Test
        void rejectsNull() {
            assertThatNullPointerException().isThrownBy(() -> parser.parse(null)).withMessage("line");
        }

        @ParameterizedTest
        @ValueSource(strings = {"enrol", "ENROLL", "Status", "?"})
        void rejectsUnknownCommandAndNamesIt(String name) {
            assertThat(parser.parse(name + " L10001")).isEqualTo(new Invalid("Unknown command: '" + name + "'"));
        }

        @ParameterizedTest
        @CsvSource({
            "learner, learner <id> [course...]",
            "enroll, enroll <id>",
            "enroll L10001 L10002, enroll <id>",
            "drop, drop <id>",
            "drop L10001 L10002, drop <id>",
            "status L10001, status",
            "help enroll, help",
            "exit now, exit"
        })
        void rejectsWrongArgumentCountAndShowsUsage(String line, String usage) {
            assertThat(parser.parse(line)).isEqualTo(new Invalid("Usage: " + usage));
        }

        @ParameterizedTest
        @ValueSource(strings = {"learner", "enroll", "drop"})
        void rejectsMalformedIdAndNamesIt(String name) {
            assertThat(parser.parse(name + " l10001"))
                    .isEqualTo(new Invalid("Learner ID must be 'L' followed by exactly five digits: 'l10001'"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"learner L10001 CS.101", "learner L10001 CS-101 CS.101"})
        void rejectsMalformedCourseAndNamesIt(String line) {
            assertThat(parser.parse(line))
                    .isEqualTo(new Invalid("Course code must be 1 to 32 letters, digits, '-' or '_': 'CS.101'"));
        }
    }
}
