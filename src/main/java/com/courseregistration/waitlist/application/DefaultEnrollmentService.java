package com.courseregistration.waitlist.application;

import com.courseregistration.waitlist.domain.Learner;
import com.courseregistration.waitlist.domain.LearnerId;
import com.courseregistration.waitlist.domain.OfferingState;
import com.courseregistration.waitlist.domain.SeatRelease;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Applies the enrollment rules to the state held in an {@link OfferingStore}.
 *
 * <p>Thread-safe: one lock covers the whole of each call, reads included. The lock is non-fair, so concurrent callers
 * are accepted in the order they obtain it. Must be the only user of its store, because the lock is not shared.
 */
public final class DefaultEnrollmentService implements EnrollmentService {

    private final LearnerDirectory directory;
    private final PrerequisiteRule prerequisite;
    private final OfferingStore store;
    private final Lock lock = new ReentrantLock();

    /**
     * Creates a service.
     *
     * @param directory finds learner records
     * @param prerequisite decides who is eligible
     * @param store holds the offering state
     * @throws NullPointerException if an argument is null
     */
    public DefaultEnrollmentService(
            LearnerDirectory directory, PrerequisiteRule prerequisite, OfferingStore store) {
        this.directory = Objects.requireNonNull(directory, "directory");
        this.prerequisite = Objects.requireNonNull(prerequisite, "prerequisite");
        this.store = Objects.requireNonNull(store, "store");
    }

    @Override
    public EnrollResult enroll(LearnerId id) {
        Objects.requireNonNull(id, "id");
        lock.lock();
        try {
            Optional<Learner> learner = directory.find(id);
            if (learner.isEmpty()) {
                return new EnrollResult.UnknownLearner();
            }
            return enrollKnown(learner.get(), store.load());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public DropResult drop(LearnerId id) {
        Objects.requireNonNull(id, "id");
        lock.lock();
        try {
            if (directory.find(id).isEmpty()) {
                return new DropResult.UnknownLearner();
            }
            return dropKnown(id, store.load());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public OfferingState status() {
        lock.lock();
        try {
            return store.load();
        } finally {
            lock.unlock();
        }
    }

    private EnrollResult enrollKnown(Learner learner, OfferingState state) {
        if (state.isEnrolled(learner.id())) {
            return new EnrollResult.AlreadyEnrolled();
        }
        OptionalInt position = state.waitlistPosition(learner.id());
        if (position.isPresent()) {
            return new EnrollResult.AlreadyWaitlisted(position.getAsInt());
        }
        if (!prerequisite.isSatisfiedBy(learner)) {
            return new EnrollResult.Ineligible();
        }
        return takeSeatOrWait(learner.id(), state);
    }

    private EnrollResult takeSeatOrWait(LearnerId id, OfferingState state) {
        if (state.hasOpenSeat()) {
            store.save(state.enroll(id));
            return new EnrollResult.Enrolled();
        }
        OfferingState next = state.joinWaitlist(id);
        EnrollResult result = new EnrollResult.Waitlisted(next.waitlist().size());
        store.save(next);
        return result;
    }

    private DropResult dropKnown(LearnerId id, OfferingState state) {
        if (state.waitlistPosition(id).isPresent()) {
            store.save(state.leaveWaitlist(id));
            return new DropResult.LeftWaitlist();
        }
        if (!state.isEnrolled(id)) {
            return new DropResult.NotEnrolled();
        }
        SeatRelease release = state.releaseSeat(id, this::isEligible);
        DropResult result = new DropResult.Dropped(release.promoted(), release.removed());
        store.save(release.next());
        return result;
    }

    private boolean isEligible(LearnerId id) {
        return directory.find(id).filter(prerequisite::isSatisfiedBy).isPresent();
    }
}
