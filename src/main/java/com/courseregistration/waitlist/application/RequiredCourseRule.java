package com.courseregistration.waitlist.application;

import com.courseregistration.waitlist.domain.CourseCode;
import com.courseregistration.waitlist.domain.Learner;
import java.util.Objects;

/**
 * Accepts learners who have completed one required course.
 *
 * <p>Immutable and thread-safe.
 */
public final class RequiredCourseRule implements PrerequisiteRule {

    private final CourseCode requiredCourse;

    /**
     * Creates a rule for a course.
     *
     * @param requiredCourse the course a learner must have completed
     * @throws NullPointerException if {@code requiredCourse} is null
     */
    public RequiredCourseRule(CourseCode requiredCourse) {
        this.requiredCourse = Objects.requireNonNull(requiredCourse, "requiredCourse");
    }

    @Override
    public boolean isSatisfiedBy(Learner learner) {
        Objects.requireNonNull(learner, "learner");
        return learner.completedCourses().contains(requiredCourse);
    }
}
