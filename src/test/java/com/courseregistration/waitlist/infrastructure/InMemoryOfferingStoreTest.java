package com.courseregistration.waitlist.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import com.courseregistration.waitlist.application.OfferingStore;
import com.courseregistration.waitlist.domain.LearnerId;
import com.courseregistration.waitlist.domain.OfferingState;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class InMemoryOfferingStoreTest {

    private static final OfferingState INITIAL = new OfferingState(1, List.of(), List.of());
    private static final OfferingState ENROLLED = INITIAL.enroll(new LearnerId("L10001"));
    private static final OfferingState WAITLISTED = ENROLLED.joinWaitlist(new LearnerId("L10002"));

    private final OfferingStore store = new InMemoryOfferingStore(INITIAL);

    @Nested
    class Construction {

        @Test
        void rejectsNullInitialState() {
            assertThatNullPointerException()
                    .isThrownBy(() -> new InMemoryOfferingStore(null))
                    .withMessage("initial");
        }
    }

    @Nested
    class Load {

        @Test
        void returnsInitialStateBeforeAnySave() {
            assertThat(store.load()).isEqualTo(INITIAL);
        }

        @Test
        void returnsSameStateWhenRepeated() {
            store.save(WAITLISTED);

            assertThat(store.load()).isEqualTo(WAITLISTED);
            assertThat(store.load()).isEqualTo(WAITLISTED);
        }
    }

    @Nested
    class Save {

        @Test
        void replacesState() {
            store.save(ENROLLED);

            assertThat(store.load()).isEqualTo(ENROLLED);
        }

        @Test
        void keepsOnlyLatestState() {
            store.save(ENROLLED);
            store.save(WAITLISTED);

            assertThat(store.load()).isEqualTo(WAITLISTED);
        }

        @Test
        void rejectsNullAndKeepsState() {
            store.save(ENROLLED);

            assertThatNullPointerException().isThrownBy(() -> store.save(null)).withMessage("state");

            assertThat(store.load()).isEqualTo(ENROLLED);
        }
    }
}
