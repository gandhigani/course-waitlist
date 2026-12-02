package com.courseregistration.waitlist.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.courseregistration.waitlist.application.DropResult.Dropped;
import com.courseregistration.waitlist.application.DropResult.LeftWaitlist;
import com.courseregistration.waitlist.application.DropResult.NotEnrolled;
import com.courseregistration.waitlist.application.EnrollResult.AlreadyEnrolled;
import com.courseregistration.waitlist.application.EnrollResult.AlreadyWaitlisted;
import com.courseregistration.waitlist.application.EnrollResult.Enrolled;
import com.courseregistration.waitlist.application.EnrollResult.Ineligible;
import com.courseregistration.waitlist.application.EnrollResult.UnknownLearner;
import com.courseregistration.waitlist.application.EnrollResult.Waitlisted;
import com.courseregistration.waitlist.domain.CourseCode;
import com.courseregistration.waitlist.domain.Learner;
import com.courseregistration.waitlist.domain.LearnerId;
import com.courseregistration.waitlist.domain.OfferingState;
import com.courseregistration.waitlist.infrastructure.InMemoryLearnerDirectory;
import com.courseregistration.waitlist.infrastructure.InMemoryOfferingStore;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class DefaultEnrollmentServiceTest {

    private static final CourseCode REQUIRED = new CourseCode("CS-101");
    private static final CourseCode OTHER_COURSE = new CourseCode("CS-102");
    private static final LearnerId FIRST = new LearnerId("L10001");
    private static final LearnerId SECOND = new LearnerId("L10002");
    private static final LearnerId THIRD = new LearnerId("L10003");
    private static final LearnerId FOURTH = new LearnerId("L10004");
    private static final LearnerId UNKNOWN = new LearnerId("L99999");

    private final PrerequisiteRule prerequisite = new RequiredCourseRule(REQUIRED);
    private final InMemoryLearnerDirectory directory = new InMemoryLearnerDirectory();

    @BeforeEach
    void saveEligibleLearners() {
        List.of(FIRST, SECOND, THIRD, FOURTH).forEach(this::makeEligible);
    }

    @Nested
    class Construction {

        private final OfferingStore store = new InMemoryOfferingStore(state(1, List.of(), List.of()));

        @Test
        void rejectsNullDirectory() {
            assertThatNullPointerException()
                    .isThrownBy(() -> new DefaultEnrollmentService(null, prerequisite, store))
                    .withMessage("directory");
        }

        @Test
        void rejectsNullPrerequisite() {
            assertThatNullPointerException()
                    .isThrownBy(() -> new DefaultEnrollmentService(directory, null, store))
                    .withMessage("prerequisite");
        }

        @Test
        void rejectsNullStore() {
            assertThatNullPointerException()
                    .isThrownBy(() -> new DefaultEnrollmentService(directory, prerequisite, null))
                    .withMessage("store");
        }
    }

    @Nested
    class Status {

        @Test
        void returnsTheStoredState() {
            OfferingState stored = state(1, List.of(FIRST), List.of(SECOND));

            assertThat(serviceWith(stored).status()).isEqualTo(stored);
        }
    }

    @Nested
    class EnrollWithOpenSeats {

        @Test
        void givesTheFirstSeat() {
            EnrollmentService service = serviceWith(state(2, List.of(), List.of()));

            assertThat(service.enroll(FIRST)).isEqualTo(new Enrolled());
            assertThat(service.status()).isEqualTo(state(2, List.of(FIRST), List.of()));
        }

        @Test
        void givesTheLastSeat() {
            EnrollmentService service = serviceWith(state(2, List.of(FIRST), List.of()));

            assertThat(service.enroll(SECOND)).isEqualTo(new Enrolled());
            assertThat(service.status()).isEqualTo(state(2, List.of(FIRST, SECOND), List.of()));
        }

        @Test
        void givesTheOnlySeat() {
            EnrollmentService service = serviceWith(state(1, List.of(), List.of()));

            assertThat(service.enroll(FIRST)).isEqualTo(new Enrolled());
            assertThat(service.status()).isEqualTo(state(1, List.of(FIRST), List.of()));
        }
    }

    @Nested
    class EnrollWhenFull {

        @Test
        void joinsEmptyWaitlistAtFirstPosition() {
            EnrollmentService service = serviceWith(state(1, List.of(FIRST), List.of()));

            assertThat(service.enroll(SECOND)).isEqualTo(new Waitlisted(1));
            assertThat(service.status()).isEqualTo(state(1, List.of(FIRST), List.of(SECOND)));
        }

        @Test
        void joinsEndOfWaitlistInRequestOrder() {
            EnrollmentService service = serviceWith(state(1, List.of(FIRST), List.of(SECOND)));

            assertThat(service.enroll(FOURTH)).isEqualTo(new Waitlisted(2));
            assertThat(service.enroll(THIRD)).isEqualTo(new Waitlisted(3));
            assertThat(service.status()).isEqualTo(state(1, List.of(FIRST), List.of(SECOND, FOURTH, THIRD)));
        }

        @Test
        void waitlistsTheRequestAfterTheLastSeat() {
            EnrollmentService service = serviceWith(state(2, List.of(FIRST), List.of()));

            assertThat(service.enroll(SECOND)).isEqualTo(new Enrolled());
            assertThat(service.enroll(THIRD)).isEqualTo(new Waitlisted(1));
            assertThat(service.status()).isEqualTo(state(2, List.of(FIRST, SECOND), List.of(THIRD)));
        }

        @Test
        void doesNotWaitlistIneligibleLearnerBehindOthers() {
            OfferingState before = state(1, List.of(FIRST), List.of(SECOND));
            EnrollmentService service = serviceWith(before);
            makeIneligible(THIRD);

            assertThat(service.enroll(THIRD)).isEqualTo(new Ineligible());
            assertThat(service.status()).isEqualTo(before);
        }
    }

    @Nested
    class EnrollUnknownLearner {

        @Test
        void isRejectedWithSeatsOpen() {
            OfferingState before = state(2, List.of(FIRST), List.of());
            EnrollmentService service = serviceWith(before);

            assertThat(service.enroll(UNKNOWN)).isEqualTo(new UnknownLearner());
            assertThat(service.status()).isEqualTo(before);
        }

        @Test
        void isRejectedWhenFull() {
            OfferingState before = state(1, List.of(FIRST), List.of(SECOND));
            EnrollmentService service = serviceWith(before);

            assertThat(service.enroll(UNKNOWN)).isEqualTo(new UnknownLearner());
            assertThat(service.status()).isEqualTo(before);
        }
    }

    @Nested
    class EnrollIneligibleLearner {

        @Test
        void isRejectedWithSeatsOpen() {
            OfferingState before = state(2, List.of(FIRST), List.of());
            EnrollmentService service = serviceWith(before);
            makeIneligible(SECOND);

            assertThat(service.enroll(SECOND)).isEqualTo(new Ineligible());
            assertThat(service.status()).isEqualTo(before);
        }

        @Test
        void isRejectedWhenFull() {
            OfferingState before = state(1, List.of(FIRST), List.of());
            EnrollmentService service = serviceWith(before);
            makeIneligible(SECOND);

            assertThat(service.enroll(SECOND)).isEqualTo(new Ineligible());
            assertThat(service.status()).isEqualTo(before);
        }

        @Test
        void mayEnrollOnceEligible() {
            EnrollmentService service = serviceWith(state(1, List.of(), List.of()));
            makeIneligible(FIRST);
            service.enroll(FIRST);
            makeEligible(FIRST);

            assertThat(service.enroll(FIRST)).isEqualTo(new Enrolled());
            assertThat(service.status()).isEqualTo(state(1, List.of(FIRST), List.of()));
        }
    }

    @Nested
    class EnrollAgainWhileEnrolled {

        @Test
        void changesNothingWithSeatsOpen() {
            EnrollmentService service = serviceWith(state(2, List.of(), List.of()));
            service.enroll(FIRST);

            assertThat(service.enroll(FIRST)).isEqualTo(new AlreadyEnrolled());
            assertThat(service.status()).isEqualTo(state(2, List.of(FIRST), List.of()));
        }

        @Test
        void changesNothingWhenFull() {
            OfferingState before = state(1, List.of(FIRST), List.of(SECOND));
            EnrollmentService service = serviceWith(before);

            assertThat(service.enroll(FIRST)).isEqualTo(new AlreadyEnrolled());
            assertThat(service.status()).isEqualTo(before);
        }

        @Test
        void keepsSeatWhenNoLongerEligible() {
            OfferingState before = state(2, List.of(FIRST), List.of());
            EnrollmentService service = serviceWith(before);
            makeIneligible(FIRST);

            assertThat(service.enroll(FIRST)).isEqualTo(new AlreadyEnrolled());
            assertThat(service.status()).isEqualTo(before);
        }
    }

    @Nested
    class EnrollAgainWhileWaiting {

        private final OfferingState before = state(1, List.of(FIRST), List.of(SECOND, THIRD));
        private final EnrollmentService service = serviceWith(before);

        @Test
        void keepsFirstPosition() {
            assertThat(service.enroll(SECOND)).isEqualTo(new AlreadyWaitlisted(1));
            assertThat(service.status()).isEqualTo(before);
        }

        @Test
        void keepsLaterPosition() {
            assertThat(service.enroll(THIRD)).isEqualTo(new AlreadyWaitlisted(2));
            assertThat(service.status()).isEqualTo(before);
        }

        @Test
        void keepsPositionOnEveryRepeat() {
            service.enroll(FOURTH);
            service.enroll(FOURTH);

            assertThat(service.enroll(FOURTH)).isEqualTo(new AlreadyWaitlisted(3));
            assertThat(service.status()).isEqualTo(state(1, List.of(FIRST), List.of(SECOND, THIRD, FOURTH)));
        }

        @Test
        void keepsPositionWhenNoLongerEligible() {
            makeIneligible(SECOND);

            assertThat(service.enroll(SECOND)).isEqualTo(new AlreadyWaitlisted(1));
            assertThat(service.status()).isEqualTo(before);
        }
    }

    @Nested
    class EnrollFailure {

        private final OfferingState before = state(2, List.of(FIRST), List.of());
        private final OfferingStore store = new InMemoryOfferingStore(before);

        @Test
        void rejectsNullLeavingStateUnchanged() {
            EnrollmentService service = serviceUsing(directory, store);

            assertThatNullPointerException().isThrownBy(() -> service.enroll(null)).withMessage("id");
            assertThat(service.status()).isEqualTo(before);
        }

        @Test
        void passesOnDirectoryFailureLeavingStateUnchanged() {
            IllegalStateException failure = new IllegalStateException("directory unavailable");
            EnrollmentService service = serviceUsing(id -> {
                throw failure;
            }, store);

            assertThatThrownBy(() -> service.enroll(SECOND)).isSameAs(failure);
            assertThat(service.status()).isEqualTo(before);
        }
    }

    @Nested
    class DropWithEmptyWaitlist {

        @Test
        void reopensTheOnlySeat() {
            EnrollmentService service = serviceWith(state(1, List.of(FIRST), List.of()));

            assertThat(service.drop(FIRST)).isEqualTo(new Dropped(Optional.empty(), List.of()));
            assertThat(service.status()).isEqualTo(state(1, List.of(), List.of()));
        }

        @Test
        void keepsOrderOfTheOtherEnrolled() {
            EnrollmentService service = serviceWith(state(3, List.of(FIRST, SECOND, THIRD), List.of()));

            assertThat(service.drop(SECOND)).isEqualTo(new Dropped(Optional.empty(), List.of()));
            assertThat(service.status()).isEqualTo(state(3, List.of(FIRST, THIRD), List.of()));
        }

        @Test
        void letsTheLearnerEnrollAgain() {
            EnrollmentService service = serviceWith(state(1, List.of(FIRST), List.of()));
            service.drop(FIRST);

            assertThat(service.enroll(FIRST)).isEqualTo(new Enrolled());
            assertThat(service.status()).isEqualTo(state(1, List.of(FIRST), List.of()));
        }

        @Test
        void isAllowedWhenNoLongerEligible() {
            EnrollmentService service = serviceWith(state(1, List.of(FIRST), List.of()));
            makeIneligible(FIRST);

            assertThat(service.drop(FIRST)).isEqualTo(new Dropped(Optional.empty(), List.of()));
            assertThat(service.status()).isEqualTo(state(1, List.of(), List.of()));
        }
    }

    @Nested
    class DropPromotesInOrder {

        @Test
        void promotesTheOnlyWaiter() {
            EnrollmentService service = serviceWith(state(1, List.of(FIRST), List.of(SECOND)));

            assertThat(service.drop(FIRST)).isEqualTo(new Dropped(Optional.of(SECOND), List.of()));
            assertThat(service.status()).isEqualTo(state(1, List.of(SECOND), List.of()));
        }

        @Test
        void promotesTheEarliestWaiterNotTheLowestId() {
            EnrollmentService service = serviceWith(state(1, List.of(FIRST), List.of(FOURTH, SECOND, THIRD)));

            assertThat(service.drop(FIRST)).isEqualTo(new Dropped(Optional.of(FOURTH), List.of()));
            assertThat(service.status()).isEqualTo(state(1, List.of(FOURTH), List.of(SECOND, THIRD)));
        }

        @Test
        void promotesInJoinOrderOverSeveralDrops() {
            EnrollmentService service = serviceWith(state(2, List.of(FIRST, SECOND), List.of()));
            service.enroll(FOURTH);
            service.enroll(THIRD);

            assertThat(service.drop(SECOND)).isEqualTo(new Dropped(Optional.of(FOURTH), List.of()));
            assertThat(service.drop(FIRST)).isEqualTo(new Dropped(Optional.of(THIRD), List.of()));
            assertThat(service.status()).isEqualTo(state(2, List.of(FOURTH, THIRD), List.of()));
        }

        @Test
        void letsTheDroppedLearnerRejoinOnlyAtTheEnd() {
            EnrollmentService service = serviceWith(state(1, List.of(FIRST), List.of(SECOND, THIRD)));
            service.drop(FIRST);

            assertThat(service.enroll(FIRST)).isEqualTo(new Waitlisted(2));
            assertThat(service.status()).isEqualTo(state(1, List.of(SECOND), List.of(THIRD, FIRST)));
        }
    }

    @Nested
    class DropRemovesIneligibleWaiters {

        private final EnrollmentService service =
                serviceWith(state(1, List.of(FIRST), List.of(SECOND, THIRD, FOURTH)));

        @Test
        void removesIneligibleHead() {
            makeIneligible(SECOND);

            assertThat(service.drop(FIRST)).isEqualTo(new Dropped(Optional.of(THIRD), List.of(SECOND)));
            assertThat(service.status()).isEqualTo(state(1, List.of(THIRD), List.of(FOURTH)));
        }

        @Test
        void leavesIneligibleWaiterBehindThePromotedOne() {
            makeIneligible(THIRD);

            assertThat(service.drop(FIRST)).isEqualTo(new Dropped(Optional.of(SECOND), List.of()));
            assertThat(service.status()).isEqualTo(state(1, List.of(SECOND), List.of(THIRD, FOURTH)));
        }

        @Test
        void removesIneligibleMiddleOnceItIsReached() {
            makeIneligible(THIRD);
            service.drop(FIRST);

            assertThat(service.drop(SECOND)).isEqualTo(new Dropped(Optional.of(FOURTH), List.of(THIRD)));
            assertThat(service.status()).isEqualTo(state(1, List.of(FOURTH), List.of()));
        }

        @Test
        void reportsSeveralRemovedInQueueOrder() {
            makeIneligible(SECOND);
            makeIneligible(THIRD);

            assertThat(service.drop(FIRST)).isEqualTo(new Dropped(Optional.of(FOURTH), List.of(SECOND, THIRD)));
            assertThat(service.status()).isEqualTo(state(1, List.of(FOURTH), List.of()));
        }

        @Test
        void opensTheSeatWhenAllAreIneligible() {
            List.of(SECOND, THIRD, FOURTH).forEach(DefaultEnrollmentServiceTest.this::makeIneligible);

            assertThat(service.drop(FIRST))
                    .isEqualTo(new Dropped(Optional.empty(), List.of(SECOND, THIRD, FOURTH)));
            assertThat(service.status()).isEqualTo(state(1, List.of(), List.of()));
        }

        @Test
        void removesWaiterWithoutRecord() {
            EnrollmentService withUnknownWaiter = serviceWith(state(1, List.of(FIRST), List.of(UNKNOWN, SECOND)));

            assertThat(withUnknownWaiter.drop(FIRST))
                    .isEqualTo(new Dropped(Optional.of(SECOND), List.of(UNKNOWN)));
            assertThat(withUnknownWaiter.status()).isEqualTo(state(1, List.of(SECOND), List.of()));
        }

        @Test
        void promotesWaiterWhoRegainedEligibility() {
            makeIneligible(SECOND);
            makeEligible(SECOND);

            assertThat(service.drop(FIRST)).isEqualTo(new Dropped(Optional.of(SECOND), List.of()));
            assertThat(service.status()).isEqualTo(state(1, List.of(SECOND), List.of(THIRD, FOURTH)));
        }

        @Test
        void rejectsNewRequestOfRemovedWaiterStillIneligible() {
            makeIneligible(SECOND);
            service.drop(FIRST);

            assertThat(service.enroll(SECOND)).isEqualTo(new Ineligible());
            assertThat(service.status()).isEqualTo(state(1, List.of(THIRD), List.of(FOURTH)));
        }

        @Test
        void queuesRemovedWaiterAtTheEndOnNewRequest() {
            makeIneligible(SECOND);

            assertThat(service.drop(FIRST)).isEqualTo(new Dropped(Optional.of(THIRD), List.of(SECOND)));
            assertThat(service.status()).isEqualTo(state(1, List.of(THIRD), List.of(FOURTH)));

            makeEligible(SECOND);
            assertThat(service.enroll(SECOND)).isEqualTo(new Waitlisted(2));
            assertThat(service.status()).isEqualTo(state(1, List.of(THIRD), List.of(FOURTH, SECOND)));

            assertThat(service.drop(THIRD)).isEqualTo(new Dropped(Optional.of(FOURTH), List.of()));
            assertThat(service.status()).isEqualTo(state(1, List.of(FOURTH), List.of(SECOND)));
        }
    }

    @Nested
    class DropUnknownLearner {

        @Test
        void isRejectedWithSeatsOpen() {
            OfferingState before = state(2, List.of(FIRST), List.of());
            EnrollmentService service = serviceWith(before);

            assertThat(service.drop(UNKNOWN)).isEqualTo(new DropResult.UnknownLearner());
            assertThat(service.status()).isEqualTo(before);
        }

        @Test
        void isRejectedWhenFull() {
            OfferingState before = state(1, List.of(FIRST), List.of(SECOND));
            EnrollmentService service = serviceWith(before);

            assertThat(service.drop(UNKNOWN)).isEqualTo(new DropResult.UnknownLearner());
            assertThat(service.status()).isEqualTo(before);
        }

        @Test
        void isRejectedEvenIfHoldingASeat() {
            OfferingState before = state(1, List.of(UNKNOWN), List.of(FIRST));
            EnrollmentService service = serviceWith(before);

            assertThat(service.drop(UNKNOWN)).isEqualTo(new DropResult.UnknownLearner());
            assertThat(service.status()).isEqualTo(before);
        }
    }

    @Nested
    class DropNeverEnrolledLearner {

        @Test
        void isRejectedWhenNobodyIsEnrolled() {
            OfferingState before = state(1, List.of(), List.of());
            EnrollmentService service = serviceWith(before);

            assertThat(service.drop(FIRST)).isEqualTo(new NotEnrolled());
            assertThat(service.status()).isEqualTo(before);
        }

        @Test
        void isRejectedWithoutPromotingOrRemovingWaiters() {
            OfferingState before = state(1, List.of(FIRST), List.of(SECOND, THIRD));
            EnrollmentService service = serviceWith(before);
            makeIneligible(SECOND);

            assertThat(service.drop(FOURTH)).isEqualTo(new NotEnrolled());
            assertThat(service.status()).isEqualTo(before);
        }
    }

    @Nested
    class DropAgain {

        @Test
        void isRejectedWithTheSeatOpen() {
            EnrollmentService service = serviceWith(state(2, List.of(FIRST, SECOND), List.of()));
            service.drop(FIRST);

            assertThat(service.drop(FIRST)).isEqualTo(new NotEnrolled());
            assertThat(service.status()).isEqualTo(state(2, List.of(SECOND), List.of()));
        }

        @Test
        void isRejectedWithoutASecondPromotion() {
            EnrollmentService service = serviceWith(state(1, List.of(FIRST), List.of(SECOND, THIRD)));
            service.drop(FIRST);

            assertThat(service.drop(FIRST)).isEqualTo(new NotEnrolled());
            assertThat(service.status()).isEqualTo(state(1, List.of(SECOND), List.of(THIRD)));
        }
    }

    @Nested
    class DropWhileWaiting {

        private final EnrollmentService service =
                serviceWith(state(1, List.of(FIRST), List.of(SECOND, THIRD, FOURTH)));

        @Test
        void removesHead() {
            assertThat(service.drop(SECOND)).isEqualTo(new LeftWaitlist());
            assertThat(service.status()).isEqualTo(state(1, List.of(FIRST), List.of(THIRD, FOURTH)));
        }

        @Test
        void removesMiddle() {
            assertThat(service.drop(THIRD)).isEqualTo(new LeftWaitlist());
            assertThat(service.status()).isEqualTo(state(1, List.of(FIRST), List.of(SECOND, FOURTH)));
        }

        @Test
        void removesTail() {
            assertThat(service.drop(FOURTH)).isEqualTo(new LeftWaitlist());
            assertThat(service.status()).isEqualTo(state(1, List.of(FIRST), List.of(SECOND, THIRD)));
        }

        @Test
        void removesTheOnlyWaiter() {
            EnrollmentService withOneWaiter = serviceWith(state(1, List.of(FIRST), List.of(SECOND)));

            assertThat(withOneWaiter.drop(SECOND)).isEqualTo(new LeftWaitlist());
            assertThat(withOneWaiter.status()).isEqualTo(state(1, List.of(FIRST), List.of()));
        }

        @Test
        void isRejectedOnRepeat() {
            service.drop(THIRD);

            assertThat(service.drop(THIRD)).isEqualTo(new NotEnrolled());
            assertThat(service.status()).isEqualTo(state(1, List.of(FIRST), List.of(SECOND, FOURTH)));
        }

        @Test
        void isAllowedWhenNoLongerEligible() {
            makeIneligible(SECOND);

            assertThat(service.drop(SECOND)).isEqualTo(new LeftWaitlist());
            assertThat(service.status()).isEqualTo(state(1, List.of(FIRST), List.of(THIRD, FOURTH)));
        }

        @Test
        void keepsOtherIneligibleWaiters() {
            makeIneligible(SECOND);

            assertThat(service.drop(THIRD)).isEqualTo(new LeftWaitlist());
            assertThat(service.status()).isEqualTo(state(1, List.of(FIRST), List.of(SECOND, FOURTH)));
        }

        @Test
        void letsTheLearnerRejoinOnlyAtTheEnd() {
            service.drop(SECOND);

            assertThat(service.enroll(SECOND)).isEqualTo(new Waitlisted(3));
            assertThat(service.status()).isEqualTo(state(1, List.of(FIRST), List.of(THIRD, FOURTH, SECOND)));
        }

        @Test
        void isRejectedAsUnknownWithoutRecord() {
            OfferingState before = state(1, List.of(FIRST), List.of(UNKNOWN, SECOND));
            EnrollmentService withUnknownWaiter = serviceWith(before);

            assertThat(withUnknownWaiter.drop(UNKNOWN)).isEqualTo(new DropResult.UnknownLearner());
            assertThat(withUnknownWaiter.status()).isEqualTo(before);
        }
    }

    @Nested
    class DropFailure {

        private final OfferingState before = state(1, List.of(FIRST), List.of(SECOND, THIRD));
        private final OfferingStore store = new InMemoryOfferingStore(before);

        @Test
        void rejectsNullLeavingStateUnchanged() {
            EnrollmentService service = serviceUsing(directory, store);

            assertThatNullPointerException().isThrownBy(() -> service.drop(null)).withMessage("id");
            assertThat(service.status()).isEqualTo(before);
        }

        @Test
        void isUndoneWhenDirectoryFailsDuringPromotion() {
            makeIneligible(SECOND);
            FailingDirectory failing = new FailingDirectory(directory, THIRD);
            EnrollmentService service = serviceUsing(failing, store);

            assertThatThrownBy(() -> service.drop(FIRST)).isSameAs(failing.failure);
            assertThat(service.status()).isEqualTo(before);
        }

        @Test
        void canBeRetriedOnceDirectoryRecovers() {
            makeIneligible(SECOND);
            FailingDirectory failing = new FailingDirectory(directory, THIRD);
            EnrollmentService service = serviceUsing(failing, store);
            assertThatThrownBy(() -> service.drop(FIRST)).isSameAs(failing.failure);

            failing.recover();

            assertThat(service.drop(FIRST)).isEqualTo(new Dropped(Optional.of(THIRD), List.of(SECOND)));
            assertThat(service.status()).isEqualTo(state(1, List.of(THIRD), List.of()));
        }
    }

    private void makeEligible(LearnerId id) {
        directory.save(new Learner(id, Set.of(REQUIRED)));
    }

    private void makeIneligible(LearnerId id) {
        directory.save(new Learner(id, Set.of(OTHER_COURSE)));
    }

    private EnrollmentService serviceWith(OfferingState initial) {
        return serviceUsing(directory, new InMemoryOfferingStore(initial));
    }

    private EnrollmentService serviceUsing(LearnerDirectory learners, OfferingStore store) {
        return new DefaultEnrollmentService(learners, prerequisite, store);
    }

    private static OfferingState state(int capacity, List<LearnerId> enrolled, List<LearnerId> waitlist) {
        return new OfferingState(capacity, enrolled, waitlist);
    }

    /** Fails when one learner is looked up, until told to recover. */
    private static final class FailingDirectory implements LearnerDirectory {

        private final IllegalStateException failure = new IllegalStateException("directory unavailable");
        private final LearnerDirectory delegate;
        private final LearnerId failsOn;
        private boolean recovered;

        private FailingDirectory(LearnerDirectory delegate, LearnerId failsOn) {
            this.delegate = delegate;
            this.failsOn = failsOn;
        }

        private void recover() {
            recovered = true;
        }

        @Override
        public Optional<Learner> find(LearnerId id) {
            if (!recovered && id.equals(failsOn)) {
                throw failure;
            }
            return delegate.find(id);
        }
    }
}
