package com.courseregistration.waitlist.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class OfferingStateTest {

    private static final LearnerId A = new LearnerId("L10001");
    private static final LearnerId B = new LearnerId("L10002");
    private static final LearnerId C = new LearnerId("L10003");
    private static final LearnerId D = new LearnerId("L10004");
    private static final LearnerId E = new LearnerId("L10005");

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

    @Nested
    class ReleaseSeat {

        private static final Predicate<LearnerId> EVERYONE = learner -> true;
        private static final Predicate<LearnerId> NOBODY = learner -> false;

        private static Predicate<LearnerId> everyoneExcept(LearnerId... ineligible) {
            return learner -> !Set.of(ineligible).contains(learner);
        }

        private static SeatRelease released(OfferingState next, LearnerId promoted, LearnerId... removed) {
            return new SeatRelease(next, Optional.ofNullable(promoted), List.of(removed));
        }

        @Test
        void reopensOnlySeatWhenNobodyWaits() {
            OfferingState before = state(1, List.of(A), List.of());

            assertThat(before.releaseSeat(A, EVERYONE)).isEqualTo(released(state(1, List.of(), List.of()), null));
            assertThat(before).isEqualTo(state(1, List.of(A), List.of()));
        }

        @Test
        void keepsOrderOfRemainingEnrolled() {
            OfferingState before = state(4, List.of(C, A, B), List.of());

            assertThat(before.releaseSeat(A, EVERYONE))
                    .isEqualTo(released(state(4, List.of(C, B), List.of()), null));
            assertThat(before).isEqualTo(state(4, List.of(C, A, B), List.of()));
        }

        @Test
        void promotesEligibleHeadToEndOfEnrolled() {
            OfferingState before = state(3, List.of(A, B, C), List.of(E, D));

            assertThat(before.releaseSeat(B, EVERYONE))
                    .isEqualTo(released(state(3, List.of(A, C, E), List.of(D)), E));
            assertThat(before).isEqualTo(state(3, List.of(A, B, C), List.of(E, D)));
        }

        @Test
        void promotesOnlyWaiter() {
            OfferingState before = state(1, List.of(A), List.of(B));

            assertThat(before.releaseSeat(A, EVERYONE)).isEqualTo(released(state(1, List.of(B), List.of()), B));
        }

        @Test
        void removesIneligibleHeadAndPromotesNext() {
            OfferingState before = state(1, List.of(A), List.of(B, C, D));

            assertThat(before.releaseSeat(A, everyoneExcept(B)))
                    .isEqualTo(released(state(1, List.of(C), List.of(D)), C, B));
            assertThat(before).isEqualTo(state(1, List.of(A), List.of(B, C, D)));
        }

        @Test
        void keepsIneligibleWaiterBehindPromotedOne() {
            OfferingState before = state(1, List.of(A), List.of(B, C, D));

            assertThat(before.releaseSeat(A, everyoneExcept(C)))
                    .isEqualTo(released(state(1, List.of(B), List.of(C, D)), B));
        }

        @Test
        void removesSeveralIneligibleInQueueOrderBeforePromoting() {
            OfferingState before = state(1, List.of(A), List.of(D, B, C, E));

            assertThat(before.releaseSeat(A, everyoneExcept(B, D)))
                    .isEqualTo(released(state(1, List.of(C), List.of(E)), C, D, B));
        }

        @Test
        void removesAllAndReopensSeatWhenNobodyIsEligible() {
            OfferingState before = state(2, List.of(A, B), List.of(D, C));

            assertThat(before.releaseSeat(A, NOBODY))
                    .isEqualTo(released(state(2, List.of(B), List.of()), null, D, C));
            assertThat(before).isEqualTo(state(2, List.of(A, B), List.of(D, C)));
        }

        @Test
        void testsWaitersInOrderAndStopsAtFirstEligible() {
            List<LearnerId> tested = new ArrayList<>();
            OfferingState before = state(1, List.of(A), List.of(B, C, D));

            before.releaseSeat(A, learner -> {
                tested.add(learner);
                return learner.equals(C);
            });

            assertThat(tested).containsExactly(B, C);
        }

        @Test
        void passesOnPredicateFailure() {
            OfferingState before = state(1, List.of(A), List.of(B, C));

            assertThatIllegalStateException()
                    .isThrownBy(() -> before.releaseSeat(A, learner -> {
                        if (learner.equals(C)) {
                            throw new IllegalStateException("lookup failed");
                        }
                        return false;
                    }))
                    .withMessage("lookup failed");
            assertThat(before).isEqualTo(state(1, List.of(A), List.of(B, C)));
        }

        @ParameterizedTest
        @ValueSource(strings = {"L10002", "L10004"})
        void rejectsWaitingOrAbsentLearner(String notEnrolled) {
            OfferingState before = state(1, List.of(A), List.of(B));

            assertThatIllegalArgumentException()
                    .isThrownBy(() -> before.releaseSeat(new LearnerId(notEnrolled), EVERYONE))
                    .withMessage("Learner is not enrolled: " + notEnrolled);
            assertThat(before).isEqualTo(state(1, List.of(A), List.of(B)));
        }

        @Test
        void rejectsNullArguments() {
            OfferingState before = state(1, List.of(A), List.of());

            assertThatNullPointerException()
                    .isThrownBy(() -> before.releaseSeat(null, EVERYONE))
                    .withMessage("learner");
            assertThatNullPointerException()
                    .isThrownBy(() -> before.releaseSeat(A, null))
                    .withMessage("isEligible");
            assertThat(before).isEqualTo(state(1, List.of(A), List.of()));
        }
    }

    @Nested
    class LeaveWaitlist {

        private final OfferingState before = state(1, List.of(A), List.of(D, B, C));

        private void assertOriginalUnchanged() {
            assertThat(before).isEqualTo(state(1, List.of(A), List.of(D, B, C)));
        }

        @Test
        void removesHead() {
            assertThat(before.leaveWaitlist(D)).isEqualTo(state(1, List.of(A), List.of(B, C)));
            assertOriginalUnchanged();
        }

        @Test
        void removesMiddle() {
            assertThat(before.leaveWaitlist(B)).isEqualTo(state(1, List.of(A), List.of(D, C)));
            assertOriginalUnchanged();
        }

        @Test
        void removesTail() {
            assertThat(before.leaveWaitlist(C)).isEqualTo(state(1, List.of(A), List.of(D, B)));
            assertOriginalUnchanged();
        }

        @Test
        void emptiesWaitlistWhenOnlyWaiterLeaves() {
            assertThat(state(1, List.of(A), List.of(B)).leaveWaitlist(B)).isEqualTo(state(1, List.of(A), List.of()));
        }

        @ParameterizedTest
        @ValueSource(strings = {"L10001", "L10005"})
        void rejectsEnrolledOrAbsentLearner(String notWaiting) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> before.leaveWaitlist(new LearnerId(notWaiting)))
                    .withMessage("Learner is not waiting: " + notWaiting);
            assertOriginalUnchanged();
        }

        @Test
        void rejectsNullLearner() {
            assertThatNullPointerException().isThrownBy(() -> before.leaveWaitlist(null)).withMessage("learner");
            assertOriginalUnchanged();
        }
    }
}
