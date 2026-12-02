package com.courseregistration.waitlist.application;

import com.courseregistration.waitlist.domain.Learner;
import com.courseregistration.waitlist.domain.LearnerId;
import java.util.Optional;

/**
 * Looks up learner records.
 *
 * <p>Records may change between calls, so a caller needing one consistent answer uses a single lookup.
 * Implementations are thread-safe, because records are updated outside the enrollment service's lock.
 */
public interface LearnerDirectory {

    /**
     * Finds a learner's current record.
     *
     * @param id the learner's ID
     * @return the current record; empty if the learner is unknown
     * @throws NullPointerException if {@code id} is null
     */
    Optional<Learner> find(LearnerId id);
}
