package com.courseregistration.waitlist.application;

import com.courseregistration.waitlist.domain.LearnerId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The outcome of a drop request.
 *
 * <p>Implementations are immutable and thread-safe.
 */
public sealed interface DropResult {

    /**
     * The learner gave up their seat, which was offered to the waiters.
     *
     * @param promoted the waiter who took the seat; empty if no eligible learner was waiting
     * @param removed the waiters removed as ineligible, in queue order; unmodifiable
     */
    record Dropped(Optional<LearnerId> promoted, List<LearnerId> removed) implements DropResult {

        /**
         * Creates an outcome holding a copy of {@code removed}, so later changes to that list have no effect.
         *
         * @throws NullPointerException if an argument or an element of {@code removed} is null
         */
        public Dropped {
            Objects.requireNonNull(promoted, "promoted");
            Objects.requireNonNull(removed, "removed");
            removed = List.copyOf(removed);
        }
    }

    /** The learner was waiting and left the queue; no seat changed. */
    record LeftWaitlist() implements DropResult {
    }

    /** The learner is neither enrolled nor waiting, for example because they already dropped; nothing changed. */
    record NotEnrolled() implements DropResult {
    }

    /** The learner is not in the directory; nothing changed. */
    record UnknownLearner() implements DropResult {
    }
}
