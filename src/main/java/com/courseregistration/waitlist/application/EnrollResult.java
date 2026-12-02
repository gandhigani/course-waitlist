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

    /** The learner does not meet the prerequisite; nothing changed. */
    record Ineligible() implements EnrollResult {
    }

    /** The learner is not in the directory; nothing changed. */
    record UnknownLearner() implements EnrollResult {
    }
}
