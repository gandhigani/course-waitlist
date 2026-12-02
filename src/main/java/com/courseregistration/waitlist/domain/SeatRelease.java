package com.courseregistration.waitlist.domain;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The outcome of releasing one seat: the resulting state and what happened to the learners who were waiting.
 *
 * <p>Immutable and thread-safe.
 *
 * @param next the state after the release and any promotion
 * @param promoted the learner who took the seat; empty if no eligible learner was waiting
 * @param removed the waiters removed as ineligible, in queue order; unmodifiable
 */
public record SeatRelease(OfferingState next, Optional<LearnerId> promoted, List<LearnerId> removed) {

    /**
     * Creates an outcome holding a copy of {@code removed}, so later changes to that list have no effect.
     *
     * @throws NullPointerException if an argument or an element of {@code removed} is null
     */
    public SeatRelease {
        Objects.requireNonNull(next, "next");
        Objects.requireNonNull(promoted, "promoted");
        Objects.requireNonNull(removed, "removed");
        removed = List.copyOf(removed);
    }
}
