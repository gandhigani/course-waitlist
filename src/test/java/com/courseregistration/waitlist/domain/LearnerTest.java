package com.courseregistration.waitlist.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class LearnerTest {

    private static final LearnerId ID = new LearnerId("L10001");
    private static final CourseCode CS101 = new CourseCode("CS101");
    private static final CourseCode CS102 = new CourseCode("CS102");

    @Nested
    class Construction {

        @Test
        void keepsIdAndCompletedCourses() {
            Learner learner = new Learner(ID, Set.of(CS101, CS102));

            assertThat(learner.id()).isEqualTo(ID);
            assertThat(learner.completedCourses()).containsExactlyInAnyOrder(CS101, CS102);
        }

        @Test
        void acceptsNoCompletedCourses() {
            assertThat(new Learner(ID, Set.of()).completedCourses()).isEmpty();
        }

        @Test
        void rejectsNullId() {
            assertThatNullPointerException().isThrownBy(() -> new Learner(null, Set.of())).withMessage("id");
        }

        @Test
        void rejectsNullCompletedCourses() {
            assertThatNullPointerException()
                    .isThrownBy(() -> new Learner(ID, null))
                    .withMessage("completedCourses");
        }

        @Test
        void rejectsNullCompletedCourse() {
            Set<CourseCode> courses = new HashSet<>();
            courses.add(CS101);
            courses.add(null);

            assertThatNullPointerException().isThrownBy(() -> new Learner(ID, courses));
        }
    }

    @Nested
    class Immutability {

        @Test
        void ignoresLaterChangesToSourceSet() {
            Set<CourseCode> courses = new HashSet<>(Set.of(CS101));
            Learner learner = new Learner(ID, courses);

            courses.add(CS102);

            assertThat(learner.completedCourses()).containsExactly(CS101);
        }

        @Test
        void exposesUnmodifiableCourses() {
            Set<CourseCode> courses = new Learner(ID, new HashSet<>(Set.of(CS101))).completedCourses();

            assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> courses.add(CS102));
            assertThat(courses).containsExactly(CS101);
        }
    }
}
