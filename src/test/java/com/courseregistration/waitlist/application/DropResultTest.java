package com.courseregistration.waitlist.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.courseregistration.waitlist.application.DropResult.Dropped;
import com.courseregistration.waitlist.domain.LearnerId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class DropResultTest {

    private static final LearnerId FIRST = new LearnerId("L10001");
    private static final LearnerId SECOND = new LearnerId("L10002");

    @Nested
    class DroppedOutcome {

        @Test
        void keepsPromotedAndRemovedInOrder() {
            Dropped dropped = new Dropped(Optional.of(FIRST), List.of(SECOND, FIRST));

            assertThat(dropped.promoted()).contains(FIRST);
            assertThat(dropped.removed()).containsExactly(SECOND, FIRST);
        }

        @Test
        void copiesRemoved() {
            List<LearnerId> removed = new ArrayList<>(List.of(FIRST));
            Dropped dropped = new Dropped(Optional.empty(), removed);

            removed.add(SECOND);

            assertThat(dropped.removed()).containsExactly(FIRST);
        }

        @Test
        void exposesUnmodifiableRemoved() {
            Dropped dropped = new Dropped(Optional.empty(), new ArrayList<>());

            assertThatThrownBy(() -> dropped.removed().add(FIRST)).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void rejectsNullPromoted() {
            assertThatNullPointerException()
                    .isThrownBy(() -> new Dropped(null, List.of()))
                    .withMessage("promoted");
        }

        @Test
        void rejectsNullRemoved() {
            assertThatNullPointerException()
                    .isThrownBy(() -> new Dropped(Optional.empty(), null))
                    .withMessage("removed");
        }

        @Test
        void rejectsNullElementOfRemoved() {
            List<LearnerId> removed = Collections.singletonList(null);

            assertThatNullPointerException().isThrownBy(() -> new Dropped(Optional.empty(), removed));
        }
    }
}
