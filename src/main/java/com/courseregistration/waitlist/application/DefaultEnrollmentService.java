package com.courseregistration.waitlist.application;

import com.courseregistration.waitlist.domain.LearnerId;
import com.courseregistration.waitlist.domain.OfferingState;
import java.util.Objects;

/**
 * Applies the enrollment rules to the state held in an {@link OfferingStore}.
 *
 * <p>Must be the only writer to its store. Not thread-safe: callers must serialise access.
 */
public final class DefaultEnrollmentService implements EnrollmentService {

    private final LearnerDirectory directory;
    private final OfferingStore store;

    /**
     * Creates a service.
     *
     * @param directory finds learner records
     * @param store holds the offering state
     * @throws NullPointerException if an argument is null
     */
    public DefaultEnrollmentService(LearnerDirectory directory, OfferingStore store) {
        this.directory = Objects.requireNonNull(directory, "directory");
        this.store = Objects.requireNonNull(store, "store");
    }

    @Override
    public EnrollResult enroll(LearnerId id) {
        Objects.requireNonNull(id, "id");
        if (directory.find(id).isEmpty()) {
            return new EnrollResult.UnknownLearner();
        }
        store.save(store.load().enroll(id));
        return new EnrollResult.Enrolled();
    }

    @Override
    public OfferingState status() {
        return store.load();
    }
}
