package com.courseregistration.waitlist.application;

import com.courseregistration.waitlist.domain.Learner;

/**
 * Decides whether a learner may take a seat in the offering or join its waitlist.
 *
 * <p>Implementations are thread-safe and have no side effects.
 */
public interface PrerequisiteRule {

    /**
     * Tells whether a learner meets the prerequisite, judged only on the record given.
     *
     * @param learner the learner's current record
     * @return true if the learner is eligible
     * @throws NullPointerException if {@code learner} is null
     */
    boolean isSatisfiedBy(Learner learner);
}
