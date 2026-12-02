package com.courseregistration.waitlist.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.courseregistration.waitlist.application.EnrollResult.AlreadyWaitlisted;
import com.courseregistration.waitlist.application.EnrollResult.Waitlisted;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EnrollResultTest {

    @Nested
    class WaitlistedPosition {

        @Test
        void acceptsFirstPosition() {
            assertThat(new Waitlisted(1).position()).isEqualTo(1);
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -1})
        void rejectsPositionBelowOne(int position) {
            assertThatIllegalArgumentException().isThrownBy(() -> new Waitlisted(position))
                    .withMessageContaining(Integer.toString(position));
        }
    }

    @Nested
    class AlreadyWaitlistedPosition {

        @Test
        void acceptsFirstPosition() {
            assertThat(new AlreadyWaitlisted(1).position()).isEqualTo(1);
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -1})
        void rejectsPositionBelowOne(int position) {
            assertThatIllegalArgumentException().isThrownBy(() -> new AlreadyWaitlisted(position))
                    .withMessageContaining(Integer.toString(position));
        }
    }
}
