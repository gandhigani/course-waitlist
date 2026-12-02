package com.courseregistration.waitlist.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import com.courseregistration.waitlist.domain.CourseCode;
import com.courseregistration.waitlist.domain.Learner;
import com.courseregistration.waitlist.domain.LearnerId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class InMemoryLearnerDirectoryTest {

    private static final LearnerId ID = new LearnerId("L10001");
    private static final LearnerId OTHER_ID = new LearnerId("L10002");
    private static final Learner LEARNER = new Learner(ID, Set.of(new CourseCode("CS101")));
    private static final Learner OTHER_LEARNER = new Learner(OTHER_ID, Set.of());

    private final InMemoryLearnerDirectory directory = new InMemoryLearnerDirectory();

    @Nested
    class Find {

        @Test
        void findsNobodyInNewDirectory() {
            assertThat(directory.find(ID)).isEmpty();
        }

        @Test
        void findsEachSavedLearnerById() {
            directory.save(LEARNER);
            directory.save(OTHER_LEARNER);

            assertThat(directory.find(ID)).contains(LEARNER);
            assertThat(directory.find(OTHER_ID)).contains(OTHER_LEARNER);
        }

        @Test
        void doesNotFindUnknownLearnerAmongOthers() {
            directory.save(LEARNER);

            assertThat(directory.find(OTHER_ID)).isEmpty();
        }

        @Test
        void rejectsNull() {
            assertThatNullPointerException().isThrownBy(() -> directory.find(null)).withMessage("id");
        }
    }

    @Nested
    class Save {

        @Test
        void replacesWholeRecordAndNoOther() {
            Learner replacement = new Learner(ID, Set.of(new CourseCode("CS102")));
            directory.save(LEARNER);
            directory.save(OTHER_LEARNER);

            directory.save(replacement);

            assertThat(directory.find(ID)).contains(replacement);
            assertThat(directory.find(OTHER_ID)).contains(OTHER_LEARNER);
        }

        @Test
        void rejectsNullAndKeepsRecords() {
            directory.save(LEARNER);

            assertThatNullPointerException().isThrownBy(() -> directory.save(null)).withMessage("learner");

            assertThat(directory.find(ID)).contains(LEARNER);
        }

        @Test
        void keepsEveryRecordSavedConcurrently() throws Exception {
            int threads = 8;
            List<Learner> learners = IntStream.range(0, 20_000)
                    .mapToObj(number -> new Learner(new LearnerId("L%05d".formatted(number)), Set.of()))
                    .toList();
            CountDownLatch start = new CountDownLatch(1);
            List<Future<?>> saves = new ArrayList<>();

            try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
                for (int thread = 0; thread < threads; thread++) {
                    int first = thread;
                    saves.add(executor.submit(() -> {
                        start.await();
                        for (int index = first; index < learners.size(); index += threads) {
                            directory.save(learners.get(index));
                        }
                        return null;
                    }));
                }
                start.countDown();
                for (Future<?> save : saves) {
                    save.get(5, TimeUnit.SECONDS);
                }
            }

            assertThat(learners).allSatisfy(learner -> assertThat(directory.find(learner.id())).contains(learner));
        }
    }
}
