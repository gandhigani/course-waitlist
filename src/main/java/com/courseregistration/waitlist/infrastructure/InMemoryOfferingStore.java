package com.courseregistration.waitlist.infrastructure;

import com.courseregistration.waitlist.application.OfferingStore;
import com.courseregistration.waitlist.domain.OfferingState;
import java.util.Objects;

/**
 * Keeps the offering state in memory; it is lost when the program exits.
 *
 * <p>Not thread-safe: callers must serialise access, as {@link OfferingStore} allows.
 */
public final class InMemoryOfferingStore implements OfferingStore {

    private OfferingState current;

    /**
     * Creates a store.
     *
     * @param initial the state to hold until another is saved
     * @throws NullPointerException if {@code initial} is null
     */
    public InMemoryOfferingStore(OfferingState initial) {
        current = Objects.requireNonNull(initial, "initial");
    }

    @Override
    public OfferingState load() {
        return current;
    }

    @Override
    public void save(OfferingState state) {
        current = Objects.requireNonNull(state, "state");
    }
}
