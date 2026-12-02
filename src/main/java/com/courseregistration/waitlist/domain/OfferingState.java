package com.courseregistration.waitlist.domain;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Who holds a seat in the offering and who is waiting for one.
 *
 * <p>Every instance satisfies these invariants, because the constructor rejects anything else and every change is
 * built through it:
 * <ul>
 *   <li>the enrolled count never exceeds the capacity (I1);</li>
 *   <li>no learner appears twice in either list (I2) or in both (I3);</li>
 *   <li>while a seat is open, the waitlist is empty (I6).</li>
 * </ul>
 *
 * <p>Changes return a new state and never reorder the learners they keep. Eligibility on joining is the caller's
 * responsibility. Immutable and thread-safe.
 *
 * @param capacity the number of seats, at least 1
 * @param enrolled the learners holding a seat, in the order they obtained it; unmodifiable
 * @param waitlist the waiting learners, earliest first; unmodifiable
 */
public record OfferingState(int capacity, List<LearnerId> enrolled, List<LearnerId> waitlist) {

    private static final int MINIMUM_CAPACITY = 1;

    /**
     * Creates a state holding copies of both lists, so later changes to them have no effect.
     *
     * @throws NullPointerException if a list or an element of one is null
     * @throws IllegalArgumentException if {@code capacity} is below 1 or an invariant is broken
     */
    public OfferingState {
        Objects.requireNonNull(enrolled, "enrolled");
        Objects.requireNonNull(waitlist, "waitlist");
        enrolled = List.copyOf(enrolled);
        waitlist = List.copyOf(waitlist);
        requireValidCapacity(capacity, enrolled);
        requireDistinctLearners(enrolled, waitlist);
        if (enrolled.size() < capacity && !waitlist.isEmpty()) {
            throw new IllegalArgumentException("Waitlist must be empty while a seat is open: " + waitlist);
        }
    }

    /**
     * Tells whether a seat is free.
     *
     * @return true if fewer learners are enrolled than the capacity
     */
    public boolean hasOpenSeat() {
        return enrolled.size() < capacity;
    }

    /**
     * Tells whether a learner holds a seat.
     *
     * @param learner the learner to look for
     * @return true if the learner is enrolled; false if waiting or absent
     * @throws NullPointerException if {@code learner} is null
     */
    public boolean isEnrolled(LearnerId learner) {
        Objects.requireNonNull(learner, "learner");
        return enrolled.contains(learner);
    }

    /**
     * Finds a learner's place in the queue.
     *
     * @param learner the learner to look for
     * @return the position, 1 being next for a seat; empty if the learner is enrolled or absent
     * @throws NullPointerException if {@code learner} is null
     */
    public OptionalInt waitlistPosition(LearnerId learner) {
        Objects.requireNonNull(learner, "learner");
        int index = waitlist.indexOf(learner);
        return index < 0 ? OptionalInt.empty() : OptionalInt.of(index + 1);
    }

    /**
     * Gives a learner an open seat.
     *
     * @param learner the learner to enroll, not already enrolled or waiting
     * @return the state with the learner last among the enrolled
     * @throws NullPointerException if {@code learner} is null
     * @throws IllegalArgumentException if no seat is open or the learner is already enrolled or waiting
     */
    public OfferingState enroll(LearnerId learner) {
        Objects.requireNonNull(learner, "learner");
        return new OfferingState(capacity, append(enrolled, learner), waitlist);
    }

    /**
     * Adds a learner to the end of the queue of a full offering.
     *
     * @param learner the learner to add, not already enrolled or waiting
     * @return the state with the learner last in the waitlist
     * @throws NullPointerException if {@code learner} is null
     * @throws IllegalArgumentException if a seat is open or the learner is already enrolled or waiting
     */
    public OfferingState joinWaitlist(LearnerId learner) {
        Objects.requireNonNull(learner, "learner");
        return new OfferingState(capacity, enrolled, append(waitlist, learner));
    }

    private static void requireValidCapacity(int capacity, List<LearnerId> enrolled) {
        if (capacity < MINIMUM_CAPACITY) {
            throw new IllegalArgumentException("Capacity must be at least " + MINIMUM_CAPACITY + ": " + capacity);
        }
        if (enrolled.size() > capacity) {
            throw new IllegalArgumentException("Enrolled count " + enrolled.size() + " exceeds capacity " + capacity);
        }
    }

    private static void requireDistinctLearners(List<LearnerId> enrolled, List<LearnerId> waitlist) {
        // One set for both lists: a learner may appear only once in the whole state.
        Set<LearnerId> seen = new HashSet<>();
        for (List<LearnerId> learners : List.of(enrolled, waitlist)) {
            for (LearnerId learner : learners) {
                if (!seen.add(learner)) {
                    throw new IllegalArgumentException("Learner listed more than once: " + learner.value());
                }
            }
        }
    }

    private static List<LearnerId> append(List<LearnerId> learners, LearnerId learner) {
        List<LearnerId> extended = new ArrayList<>(learners);
        extended.add(learner);
        return extended;
    }
}
