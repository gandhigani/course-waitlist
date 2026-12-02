package com.courseregistration.waitlist.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CourseCodeTest {

    private static final int LONGEST = 32;

    @Nested
    class Construction {

        @ParameterizedTest
        @ValueSource(strings = {"A", "z", "0", "9", "-", "_", "CS101", "cs-101", "MATH_201", "AZaz09-_"})
        void keepsWellFormedValue(String value) {
            assertThat(new CourseCode(value).value()).isEqualTo(value);
        }

        @Test
        void acceptsLongestValue() {
            String value = "C".repeat(LONGEST);

            assertThat(new CourseCode(value).value()).isEqualTo(value);
        }

        @Test
        void rejectsTooLongValueAndNamesIt() {
            String value = "C".repeat(LONGEST + 1);

            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new CourseCode(value))
                    .withMessageContaining("'" + value + "'");
        }

        @Test
        void rejectsNull() {
            assertThatNullPointerException().isThrownBy(() -> new CourseCode(null)).withMessage("value");
        }

        @ParameterizedTest
        @ValueSource(strings = {
            "", " ", "\t",                      // blank
            "CS 101", "CS\t101",                // inner whitespace
            " CS101", "CS101 ", "CS101\n",      // surrounding whitespace
            "CS.101", "CS/101", "CS@101",       // illegal characters
            "[CS", "CS`", "{CS",                // neighbours of the letter ranges
            "ÉCO101", "CS١"           // non-ASCII letter and digit
        })
        void rejectsMalformedValueAndNamesIt(String value) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new CourseCode(value))
                    .withMessageContaining("'" + value + "'");
        }
    }

    @Nested
    class Equality {

        @Test
        void equalsCodeWithSameValue() {
            assertThat(new CourseCode("CS101"))
                    .isEqualTo(new CourseCode("CS101"))
                    .hasSameHashCodeAs(new CourseCode("CS101"));
        }

        @Test
        void isCaseSensitive() {
            assertThat(new CourseCode("CS101")).isNotEqualTo(new CourseCode("cs101"));
        }
    }
}
