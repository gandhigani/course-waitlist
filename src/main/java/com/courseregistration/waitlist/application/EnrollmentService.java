package com.courseregistration.waitlist.application;

import com.courseregistration.waitlist.domain.LearnerId;
import com.courseregistration.waitlist.domain.OfferingState;

/**
 * Enrolls learners in the one offering, queueing them while it is full.
 *
 * <p>A call applies all of its changes or none: if it throws, the state is unchanged. Implementations document their
 * thread-safety.
 */
public interface EnrollmentService {

    /**
     * Requests a seat for a learner. Repeating a request changes nothing.
     *
     * <p>Outcomes, the first that applies:
     * <ul>
     *   <li>{@link EnrollResult.UnknownLearner}: the learner is not in the directory; state unchanged;</li>
     *   <li>{@link EnrollResult.AlreadyEnrolled}: the learner holds a seat, eligible or not; state unchanged;</li>
     *   <li>{@link EnrollResult.AlreadyWaitlisted}: the learner is waiting, eligible or not; state unchanged;</li>
     *   <li>{@link EnrollResult.Ineligible}: the learner does not meet the prerequisite; state unchanged;</li>
     *   <li>{@link EnrollResult.Enrolled}: the learner takes an open seat, last among the enrolled;</li>
     *   <li>{@link EnrollResult.Waitlisted}: no seat is open; the learner joins the end of the waitlist.</li>
     * </ul>
     *
     * @param id the learner's ID
     * @return the outcome
     * @throws NullPointerException if {@code id} is null
     */
    EnrollResult enroll(LearnerId id);

    /**
     * Reads the offering without changing it.
     *
     * @return the current state
     */
    OfferingState status();
}
