package com.courseregistration.waitlist.cli;

import com.courseregistration.waitlist.application.DropResult;
import com.courseregistration.waitlist.application.EnrollResult;
import com.courseregistration.waitlist.domain.LearnerId;
import com.courseregistration.waitlist.domain.OfferingState;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** Translates results to one line of text each. Stateless and thread-safe. */
final class ResultRenderer {

    /**
     * Describes the outcome of an enroll request.
     *
     * @param id the learner who asked
     * @param result the outcome
     * @return one line, without a terminator
     * @throws NullPointerException if an argument is null
     */
    String render(LearnerId id, EnrollResult result) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(result, "result");
        String learner = id.value();
        return switch (result) {
            case EnrollResult.Enrolled ignored -> learner + " enrolled";
            case EnrollResult.Waitlisted waiting -> learner + " waitlisted at position " + waiting.position();
            case EnrollResult.AlreadyEnrolled ignored -> learner + " is already enrolled";
            case EnrollResult.AlreadyWaitlisted waiting ->
                    learner + " is already waitlisted at position " + waiting.position();
            case EnrollResult.Ineligible ignored -> "REJECTED: " + learner + " has not completed the required course";
            case EnrollResult.UnknownLearner ignored -> unknownLearner(learner);
        };
    }

    /**
     * Describes the outcome of a drop request.
     *
     * @param id the learner who asked
     * @param result the outcome
     * @return one line, without a terminator
     * @throws NullPointerException if an argument is null
     */
    String render(LearnerId id, DropResult result) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(result, "result");
        String learner = id.value();
        return switch (result) {
            case DropResult.Dropped dropped -> learner + " dropped" + consequences(dropped);
            case DropResult.LeftWaitlist ignored -> learner + " left the waitlist";
            case DropResult.NotEnrolled ignored -> "REJECTED: " + learner + " is neither enrolled nor waitlisted";
            case DropResult.UnknownLearner ignored -> unknownLearner(learner);
        };
    }

    /**
     * Describes the offering, learners in seat and queue order.
     *
     * @param state the state
     * @return one line, without a terminator
     * @throws NullPointerException if {@code state} is null
     */
    String render(OfferingState state) {
        Objects.requireNonNull(state, "state");
        return "Capacity: " + state.capacity()
                + ", enrolled: " + list(state.enrolled())
                + ", waitlist: " + list(state.waitlist());
    }

    private static String unknownLearner(String learner) {
        return "REJECTED: " + learner + " is not a known learner";
    }

    private static String consequences(DropResult.Dropped dropped) {
        // Removals come first because they happened first: the promoted learner was behind them.
        String removed = dropped.removed().isEmpty() ? "" : "; removed as ineligible: " + list(dropped.removed());
        return removed + dropped.promoted().map(learner -> "; " + learner.value() + " promoted").orElse("");
    }

    private static String list(List<LearnerId> learners) {
        return learners.stream().map(LearnerId::value).collect(Collectors.joining(", ", "[", "]"));
    }
}
