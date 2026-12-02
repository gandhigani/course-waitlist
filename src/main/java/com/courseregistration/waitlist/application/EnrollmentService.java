package com.courseregistration.waitlist.application;

import com.courseregistration.waitlist.domain.LearnerId;
import com.courseregistration.waitlist.domain.OfferingState;

/**
 * Enrolls learners in the one offering, queues them while it is full and promotes them as seats open.
 *
 * <p>A call applies all of its changes or none: if it throws, the state is unchanged and the service stays usable.
 *
 * <p>Implementations are thread-safe: calls, reads included, take effect one at a time. Among concurrent callers,
 * "earliest" means first accepted by the service, not first to arrive.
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
     * Gives up a learner's seat or their place in the queue. A seat given up is offered to the waiters, earliest first.
     *
     * <p>When a seat is given up, each waiter's eligibility is judged on their record at that moment; a waiter without
     * a record is ineligible. Ineligible waiters are removed from the waitlist until one is eligible and takes the
     * seat, last among the enrolled. Waiters behind that one are not checked and keep their order. The seat stays open
     * only if nobody is left waiting.
     *
     * <p>The dropping learner may be ineligible, and may enroll again as a new request.
     *
     * <p>Outcomes, the first that applies:
     * <ul>
     *   <li>{@link DropResult.UnknownLearner}: the learner is not in the directory; state unchanged;</li>
     *   <li>{@link DropResult.LeftWaitlist}: the learner was waiting, eligible or not, and left the queue; no seat
     *       changes and the remaining waiters keep their order;</li>
     *   <li>{@link DropResult.NotEnrolled}: the learner is neither enrolled nor waiting; state unchanged;</li>
     *   <li>{@link DropResult.Dropped}: the seat was released and offered to the waiters.</li>
     * </ul>
     *
     * @param id the learner's ID
     * @return the outcome
     * @throws NullPointerException if {@code id} is null
     */
    DropResult drop(LearnerId id);

    /**
     * Reads the offering without changing it.
     *
     * @return the current state
     */
    OfferingState status();
}
