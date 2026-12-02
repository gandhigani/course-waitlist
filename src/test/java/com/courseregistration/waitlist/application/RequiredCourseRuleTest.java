package com.courseregistration.waitlist.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import com.courseregistration.waitlist.domain.CourseCode;
import com.courseregistration.waitlist.domain.Learner;
import com.courseregistration.waitlist.domain.LearnerId;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class RequiredCourseRuleTest {

    private static final CourseCode REQUIRED = new CourseCode("CS101");
    private static final CourseCode OTHER = new CourseCode("CS102");
    private static final CourseCode ANOTHER = new CourseCode("MATH201");

    private final PrerequisiteRule rule = new RequiredCourseRule(REQUIRED);

    private static Learner learnerWith(CourseCode... completed) {
        return new Learner(new LearnerId("L10001"), Set.of(completed));
    }

    @Nested
    class Construction {

        @Test
        void rejectsNullCourse() {
            assertThatNullPointerException()
                    .isThrownBy(() -> new RequiredCourseRule(null))
                    .withMessage("requiredCourse");
        }
    }

    @Nested
    class IsSatisfiedBy {

        @Test
        void acceptsLearnerWithOnlyTheRequiredCourse() {
            assertThat(rule.isSatisfiedBy(learnerWith(REQUIRED))).isTrue();
        }

        @Test
        void acceptsLearnerWithTheRequiredCourseAmongSeveral() {
            assertThat(rule.isSatisfiedBy(learnerWith(OTHER, REQUIRED, ANOTHER))).isTrue();
        }

        @Test
        void rejectsLearnerWithNoCourses() {
            assertThat(rule.isSatisfiedBy(learnerWith())).isFalse();
        }

        @Test
        void rejectsLearnerLackingTheRequiredCourseAmongSeveral() {
            assertThat(rule.isSatisfiedBy(learnerWith(OTHER, ANOTHER))).isFalse();
        }

        @Test
        void rejectsCourseDifferingOnlyInCase() {
            assertThat(rule.isSatisfiedBy(learnerWith(new CourseCode("cs101")))).isFalse();
        }

        @Test
        void rejectsNullLearner() {
            assertThatNullPointerException().isThrownBy(() -> rule.isSatisfiedBy(null)).withMessage("learner");
        }
    }
}
