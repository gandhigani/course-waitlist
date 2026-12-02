package com.courseregistration.waitlist.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
}
