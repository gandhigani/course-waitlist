package com.courseregistration.waitlist.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LearnerIdTest {

    @Nested
    class Construction {

        @ParameterizedTest
        @ValueSource(strings = {"L00000", "L10001", "L99999"})
        void keepsWellFormedValue(String value) {
            assertThat(new LearnerId(value).value()).isEqualTo(value);
        }

        @Test
        void rejectsNull() {
            assertThatNullPointerException().isThrownBy(() -> new LearnerId(null)).withMessage("value");
        }

        @ParameterizedTest
        @ValueSource(strings = {
            "", " ", "\t",                          // blank
            "Alice", "10001",                       // name, digits only
            "l10001", "X10001",                     // lowercase and wrong prefix
            "L", "L1000", "L100011",                // no, four and six digits
            "L1000A", "L-1000",                     // not digits
            "L١٠٠٠١",      // Arabic-Indic digits
            "L１０００１",      // fullwidth digits
            " L10001", "L10001 ", "L10001\n",       // surrounding whitespace
            "L 10001", "L10 01"                     // inner whitespace
        })
        void rejectsMalformedValueAndNamesIt(String value) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new LearnerId(value))
                    .withMessageContaining("'" + value + "'");
        }
    }

    @Nested
    class Equality {

        @Test
        void equalsIdWithSameValue() {
            assertThat(new LearnerId("L10001"))
                    .isEqualTo(new LearnerId("L10001"))
                    .hasSameHashCodeAs(new LearnerId("L10001"));
        }

        @Test
        void differsFromIdWithOtherValue() {
            assertThat(new LearnerId("L10001")).isNotEqualTo(new LearnerId("L10002"));
        }
    }
}
