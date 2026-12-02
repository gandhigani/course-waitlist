package com.courseregistration.waitlist.domain;

import java.util.Objects;
import java.util.Set;

/**
 * A learner and the courses they have completed.
 *
 * <p>Holds no name: a learner is known only by ID. Immutable and thread-safe.
 *
 * @param id the learner's ID
 * @param completedCourses the completed courses, possibly empty; unmodifiable and in no particular order
 */
public record Learner(LearnerId id, Set<CourseCode> completedCourses) {

    /**
     * Creates a learner holding a copy of {@code completedCourses}, so later changes to that set have no effect.
     *
     * @throws NullPointerException if an argument or an element of {@code completedCourses} is null
     */
    public Learner {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(completedCourses, "completedCourses");
        completedCourses = Set.copyOf(completedCourses);
    }
}
