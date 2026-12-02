package com.courseregistration.waitlist.application;

/**
 * The outcome of an enroll request.
 *
 * <p>Implementations are immutable and thread-safe.
 */
public sealed interface EnrollResult {

    /** The learner obtained an open seat. */
    record Enrolled() implements EnrollResult {
    }

    /**
     * The offering is full and the learner joined the end of the waitlist.
     *
     * @param position the learner's place in the queue, 1 being next for a seat
     */
    record Waitlisted(int position) implements EnrollResult {

        /**
         * Creates an outcome.
         *
         * @throws IllegalArgumentException if {@code position} is below 1
         */
        public Waitlisted {
            if (position < 1) {
                throw new IllegalArgumentException("Waitlist position must be at least 1: " + position);
            }
        }
    }

    /** The learner does not meet the prerequisite; nothing changed. */
    record Ineligible() implements EnrollResult {
    }

    /** The learner is not in the directory; nothing changed. */
    record UnknownLearner() implements EnrollResult {
    }
}
