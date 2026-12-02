package com.courseregistration.waitlist.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class OfferingStateTest {

    private static final LearnerId A = new LearnerId("L10001");
    private static final LearnerId B = new LearnerId("L10002");
    private static final LearnerId C = new LearnerId("L10003");
    private static final LearnerId D = new LearnerId("L10004");

    private static OfferingState state(int capacity, List<LearnerId> enrolled, List<LearnerId> waitlist) {
        return new OfferingState(capacity, enrolled, waitlist);
    }

    @Nested
    class Construction {

        @Test
        void keepsCapacityAndBothListsInOrder() {
            OfferingState state = state(2, List.of(B, A), List.of(D, C));

            assertThat(state.capacity()).isEqualTo(2);
            assertThat(state.enrolled()).containsExactly(B, A);
            assertThat(state.waitlist()).containsExactly(D, C);
        }

        @Test
        void acceptsSmallestCapacityWithNobody() {
            OfferingState state = state(1, List.of(), List.of());

            assertThat(state.capacity()).isEqualTo(1);
            assertThat(state.enrolled()).isEmpty();
            assertThat(state.waitlist()).isEmpty();
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
        void rejectsCapacityBelowOne(int capacity) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> state(capacity, List.of(), List.of()))
                    .withMessage("Capacity must be at least 1: " + capacity);
        }

        @Test
        void rejectsMoreEnrolledThanCapacity() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> state(1, List.of(A, B), List.of()))
                    .withMessage("Enrolled count 2 exceeds capacity 1");
        }

        @Test
        void rejectsDuplicateEnrolled() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> state(3, List.of(A, B, A), List.of()))
                    .withMessage("Learner listed more than once: L10001");
        }

        @Test
        void rejectsDuplicateWaiting() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> state(1, List.of(A), List.of(B, C, B)))
                    .withMessage("Learner listed more than once: L10002");
        }

        @Test
        void rejectsLearnerBothEnrolledAndWaiting() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> state(2, List.of(A, B), List.of(C, B)))
                    .withMessage("Learner listed more than once: L10002");
        }

        @Test
        void rejectsWaitlistWhileSeatIsOpen() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> state(2, List.of(A), List.of(B)))
                    .withMessage("Waitlist must be empty while a seat is open: [LearnerId[value=L10002]]");
        }

        @Test
        void rejectsNullLists() {
            assertThatNullPointerException()
                    .isThrownBy(() -> state(1, null, List.of()))
                    .withMessage("enrolled");
            assertThatNullPointerException()
                    .isThrownBy(() -> state(1, List.of(), null))
                    .withMessage("waitlist");
        }

        @Test
        void rejectsNullElements() {
            List<LearnerId> withNull = Arrays.asList(A, null);

            assertThatNullPointerException().isThrownBy(() -> state(2, withNull, List.of()));
            assertThatNullPointerException().isThrownBy(() -> state(1, List.of(B), withNull));
        }
    }

    @Nested
    class Immutability {

        @Test
        void ignoresLaterChangesToSourceLists() {
            List<LearnerId> enrolled = new ArrayList<>(List.of(A));
            List<LearnerId> waitlist = new ArrayList<>(List.of(B));
            OfferingState state = state(1, enrolled, waitlist);

            enrolled.clear();
            waitlist.add(C);

            assertThat(state).isEqualTo(state(1, List.of(A), List.of(B)));
        }

        @Test
        void exposesUnmodifiableLists() {
            OfferingState state = state(1, new ArrayList<>(List.of(A)), new ArrayList<>(List.of(B)));

            assertThatExceptionOfType(UnsupportedOperationException.class)
                    .isThrownBy(() -> state.enrolled().clear());
            assertThatExceptionOfType(UnsupportedOperationException.class)
                    .isThrownBy(() -> state.waitlist().clear());
            assertThat(state).isEqualTo(state(1, List.of(A), List.of(B)));
        }
    }

    @Nested
    class Queries {

        private final OfferingState full = state(1, List.of(A), List.of(B, C));

        @Test
        void hasOpenSeatUntilLastSeatIsTaken() {
            assertThat(state(2, List.of(), List.of()).hasOpenSeat()).isTrue();
            assertThat(state(2, List.of(A), List.of()).hasOpenSeat()).isTrue();
            assertThat(state(2, List.of(A, B), List.of()).hasOpenSeat()).isFalse();
        }

        @Test
        void isEnrolledOnlyForSeatHolders() {
            assertThat(full.isEnrolled(A)).isTrue();
            assertThat(full.isEnrolled(B)).isFalse();
            assertThat(full.isEnrolled(D)).isFalse();
        }

        @Test
        void waitlistPositionStartsAtOne() {
            assertThat(full.waitlistPosition(B)).hasValue(1);
            assertThat(full.waitlistPosition(C)).hasValue(2);
        }

        @Test
        void waitlistPositionIsEmptyForEnrolledOrAbsentLearner() {
            assertThat(full.waitlistPosition(A)).isEmpty();
            assertThat(full.waitlistPosition(D)).isEmpty();
        }

        @Test
        void rejectNullLearner() {
            assertThatNullPointerException().isThrownBy(() -> full.isEnrolled(null)).withMessage("learner");
            assertThatNullPointerException().isThrownBy(() -> full.waitlistPosition(null)).withMessage("learner");
        }
    }

    @Nested
    class Enroll {

        @Test
        void takesOnlySeat() {
            OfferingState before = state(1, List.of(), List.of());

            assertThat(before.enroll(A)).isEqualTo(state(1, List.of(A), List.of()));
            assertThat(before).isEqualTo(state(1, List.of(), List.of()));
        }

        @Test
        void takesLastSeatAfterEarlierLearners() {
            OfferingState before = state(3, List.of(B, A), List.of());

            assertThat(before.enroll(C)).isEqualTo(state(3, List.of(B, A, C), List.of()));
            assertThat(before).isEqualTo(state(3, List.of(B, A), List.of()));
        }

        @Test
        void rejectsWhenFull() {
            OfferingState before = state(1, List.of(A), List.of(B));

            assertThatIllegalArgumentException()
                    .isThrownBy(() -> before.enroll(C))
                    .withMessage("Enrolled count 2 exceeds capacity 1");
            assertThat(before).isEqualTo(state(1, List.of(A), List.of(B)));
        }

        @Test
        void rejectsEnrolledLearner() {
            OfferingState before = state(2, List.of(A), List.of());

            assertThatIllegalArgumentException()
                    .isThrownBy(() -> before.enroll(A))
                    .withMessage("Learner listed more than once: L10001");
            assertThat(before).isEqualTo(state(2, List.of(A), List.of()));
        }

        @Test
        void rejectsWaitingLearner() {
            OfferingState before = state(1, List.of(A), List.of(B));

            assertThatIllegalArgumentException().isThrownBy(() -> before.enroll(B));
            assertThat(before).isEqualTo(state(1, List.of(A), List.of(B)));
        }

        @Test
        void rejectsNullLearner() {
            OfferingState before = state(1, List.of(), List.of());

            assertThatNullPointerException().isThrownBy(() -> before.enroll(null)).withMessage("learner");
            assertThat(before).isEqualTo(state(1, List.of(), List.of()));
        }
    }

    @Nested
    class JoinWaitlist {

        @Test
        void startsEmptyWaitlist() {
            OfferingState before = state(1, List.of(A), List.of());

            assertThat(before.joinWaitlist(B)).isEqualTo(state(1, List.of(A), List.of(B)));
            assertThat(before).isEqualTo(state(1, List.of(A), List.of()));
        }

        @Test
        void appendsAfterEarlierWaiters() {
            OfferingState before = state(1, List.of(A), List.of(D, B));

            assertThat(before.joinWaitlist(C)).isEqualTo(state(1, List.of(A), List.of(D, B, C)));
            assertThat(before).isEqualTo(state(1, List.of(A), List.of(D, B)));
        }

        @Test
        void rejectsWhileSeatIsOpen() {
            OfferingState before = state(2, List.of(A), List.of());

            assertThatIllegalArgumentException()
                    .isThrownBy(() -> before.joinWaitlist(B))
                    .withMessageStartingWith("Waitlist must be empty while a seat is open");
            assertThat(before).isEqualTo(state(2, List.of(A), List.of()));
        }

        @ParameterizedTest
        @ValueSource(strings = {"L10001", "L10002"})
        void rejectsEnrolledOrWaitingLearner(String present) {
            OfferingState before = state(1, List.of(A), List.of(B));

            assertThatIllegalArgumentException()
                    .isThrownBy(() -> before.joinWaitlist(new LearnerId(present)))
                    .withMessage("Learner listed more than once: " + present);
            assertThat(before).isEqualTo(state(1, List.of(A), List.of(B)));
        }

        @Test
        void rejectsNullLearner() {
            OfferingState before = state(1, List.of(A), List.of());

            assertThatNullPointerException().isThrownBy(() -> before.joinWaitlist(null)).withMessage("learner");
            assertThat(before).isEqualTo(state(1, List.of(A), List.of()));
        }
    }
}
