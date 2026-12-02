package com.courseregistration.waitlist.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import com.courseregistration.waitlist.application.DropResult;
import com.courseregistration.waitlist.application.DropResult.Dropped;
import com.courseregistration.waitlist.application.EnrollResult;
import com.courseregistration.waitlist.domain.LearnerId;
import com.courseregistration.waitlist.domain.OfferingState;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ResultRendererTest {

    private static final LearnerId FIRST = new LearnerId("L10001");
    private static final LearnerId SECOND = new LearnerId("L10002");
    private static final LearnerId THIRD = new LearnerId("L10003");
    private static final LearnerId FOURTH = new LearnerId("L10004");

    private final ResultRenderer renderer = new ResultRenderer();

    @Nested
    class Enroll {

        @Test
        void rendersEnrolled() {
            assertThat(renderer.render(FIRST, new EnrollResult.Enrolled())).isEqualTo("L10001 enrolled");
        }

        @Test
        void rendersWaitlistedWithPosition() {
            assertThat(renderer.render(FIRST, new EnrollResult.Waitlisted(3)))
                    .isEqualTo("L10001 waitlisted at position 3");
        }

        @Test
        void rendersAlreadyEnrolled() {
            assertThat(renderer.render(FIRST, new EnrollResult.AlreadyEnrolled()))
                    .isEqualTo("L10001 is already enrolled");
        }

        @Test
        void rendersAlreadyWaitlistedWithPosition() {
            assertThat(renderer.render(FIRST, new EnrollResult.AlreadyWaitlisted(2)))
                    .isEqualTo("L10001 is already waitlisted at position 2");
        }

        @Test
        void rendersIneligible() {
            assertThat(renderer.render(FIRST, new EnrollResult.Ineligible()))
                    .isEqualTo("REJECTED: L10001 has not completed the required course");
        }

        @Test
        void rendersUnknownLearner() {
            assertThat(renderer.render(FIRST, new EnrollResult.UnknownLearner()))
                    .isEqualTo("REJECTED: L10001 is not a known learner");
        }

        @Test
        void rejectsNullId() {
            assertThatNullPointerException()
                    .isThrownBy(() -> renderer.render(null, new EnrollResult.Enrolled()))
                    .withMessage("id");
        }

        @Test
        void rejectsNullResult() {
            assertThatNullPointerException()
                    .isThrownBy(() -> renderer.render(FIRST, (EnrollResult) null))
                    .withMessage("result");
        }
    }

    @Nested
    class Drop {

        @Test
        void rendersDropWithoutPromotionOrRemovals() {
            assertThat(renderer.render(FIRST, new Dropped(Optional.empty(), List.of()))).isEqualTo("L10001 dropped");
        }

        @Test
        void rendersDropWithPromotion() {
            assertThat(renderer.render(FIRST, new Dropped(Optional.of(SECOND), List.of())))
                    .isEqualTo("L10001 dropped; L10002 promoted");
        }

        @Test
        void rendersDropWithRemovalsInQueueOrder() {
            assertThat(renderer.render(FIRST, new Dropped(Optional.empty(), List.of(THIRD, SECOND))))
                    .isEqualTo("L10001 dropped; removed as ineligible: [L10003, L10002]");
        }

        @Test
        void rendersDropWithPromotionAndRemovals() {
            assertThat(renderer.render(FIRST, new Dropped(Optional.of(FOURTH), List.of(SECOND, THIRD))))
                    .isEqualTo("L10001 dropped; removed as ineligible: [L10002, L10003]; L10004 promoted");
        }

        @Test
        void rendersLeftWaitlist() {
            assertThat(renderer.render(FIRST, new DropResult.LeftWaitlist())).isEqualTo("L10001 left the waitlist");
        }

        @Test
        void rendersNotEnrolled() {
            assertThat(renderer.render(FIRST, new DropResult.NotEnrolled()))
                    .isEqualTo("REJECTED: L10001 is neither enrolled nor waitlisted");
        }

        @Test
        void rendersUnknownLearner() {
            assertThat(renderer.render(FIRST, new DropResult.UnknownLearner()))
                    .isEqualTo("REJECTED: L10001 is not a known learner");
        }

        @Test
        void rejectsNullId() {
            assertThatNullPointerException()
                    .isThrownBy(() -> renderer.render(null, new DropResult.LeftWaitlist()))
                    .withMessage("id");
        }

        @Test
        void rejectsNullResult() {
            assertThatNullPointerException()
                    .isThrownBy(() -> renderer.render(FIRST, (DropResult) null))
                    .withMessage("result");
        }
    }

    @Nested
    class State {

        @Test
        void rendersEmptyOffering() {
            assertThat(renderer.render(new OfferingState(2, List.of(), List.of())))
                    .isEqualTo("Capacity: 2, enrolled: [], waitlist: []");
        }

        @Test
        void rendersLearnersInOrder() {
            OfferingState state = new OfferingState(2, List.of(SECOND, FIRST), List.of(FOURTH, THIRD));

            assertThat(renderer.render(state))
                    .isEqualTo("Capacity: 2, enrolled: [L10002, L10001], waitlist: [L10004, L10003]");
        }

        @Test
        void rejectsNull() {
            assertThatNullPointerException().isThrownBy(() -> renderer.render(null)).withMessage("state");
        }
    }
}
