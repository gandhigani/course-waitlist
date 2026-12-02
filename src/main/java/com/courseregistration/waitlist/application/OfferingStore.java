package com.courseregistration.waitlist.application;

import com.courseregistration.waitlist.domain.OfferingState;

/**
 * Holds the current state of the one offering.
 *
 * <p>A store always has a state. Implementations need not be thread-safe: the enrollment service is the only writer
 * and makes every call, reads included, under its lock.
 */
public interface OfferingStore {

    /**
     * Reads the current state.
     *
     * @return the state last saved, or the initial state if none has been
     */
    OfferingState load();

    /**
     * Replaces the current state. If this method throws, the previous state is kept.
     *
     * @param state the new state
     * @throws NullPointerException if {@code state} is null
     */
    void save(OfferingState state);
}
