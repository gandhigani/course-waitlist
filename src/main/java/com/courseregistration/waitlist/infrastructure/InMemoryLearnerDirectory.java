package com.courseregistration.waitlist.infrastructure;

import com.courseregistration.waitlist.application.LearnerDirectory;
import com.courseregistration.waitlist.domain.Learner;
import com.courseregistration.waitlist.domain.LearnerId;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps learner records in memory; they are lost when the program exits.
 *
 * <p>Initially empty. Thread-safe: a saved record is visible to every later lookup.
 */
public final class InMemoryLearnerDirectory implements LearnerDirectory {

    private final Map<LearnerId, Learner> learners = new ConcurrentHashMap<>();

    /** Creates an empty directory. */
    public InMemoryLearnerDirectory() {
    }

    /**
     * Adds a record, replacing any earlier record with the same ID as a whole.
     *
     * @param learner the record to keep
     * @throws NullPointerException if {@code learner} is null
     */
    public void save(Learner learner) {
        Objects.requireNonNull(learner, "learner");
        learners.put(learner.id(), learner);
    }

    @Override
    public Optional<Learner> find(LearnerId id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(learners.get(id));
    }
}
