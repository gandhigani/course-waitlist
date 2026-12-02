package com.courseregistration.waitlist.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.courseregistration.waitlist.application.DropResult.Dropped;
import com.courseregistration.waitlist.application.DropResult.LeftWaitlist;
import com.courseregistration.waitlist.application.EnrollResult.AlreadyEnrolled;
import com.courseregistration.waitlist.application.EnrollResult.AlreadyWaitlisted;
import com.courseregistration.waitlist.application.EnrollResult.Enrolled;
import com.courseregistration.waitlist.application.EnrollResult.Ineligible;
import com.courseregistration.waitlist.application.EnrollResult.Waitlisted;
import com.courseregistration.waitlist.domain.CourseCode;
import com.courseregistration.waitlist.domain.Learner;
import com.courseregistration.waitlist.domain.LearnerId;
import com.courseregistration.waitlist.domain.OfferingState;
import com.courseregistration.waitlist.infrastructure.InMemoryLearnerDirectory;
import com.courseregistration.waitlist.infrastructure.InMemoryOfferingStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

class DefaultEnrollmentServiceConcurrencyTest {

    private static final int REPETITIONS = 20;
    private static final int THREADS = 16;
    private static final int LEARNERS = 200;
    private static final long DEADLINE_SECONDS = 10;
    private static final long BLOCKED_MILLIS = 200;
    private static final CourseCode REQUIRED = new CourseCode("CS-101");
    private static final LearnerId FIRST = learnerId(0);
    private static final LearnerId SECOND = learnerId(1);
    private static final LearnerId THIRD = learnerId(2);

    private final InMemoryLearnerDirectory directory = new InMemoryLearnerDirectory();
    // Daemon threads, so a service that never releases its lock fails a test instead of hanging the build.
    private final ExecutorService executor = Executors.newFixedThreadPool(
            THREADS, Thread.ofPlatform().daemon().factory());

    @BeforeEach
    void saveEligibleLearners() {
        learnerIds(0, LEARNERS).forEach(id -> directory.save(new Learner(id, Set.of(REQUIRED))));
    }

    @AfterEach
    void stopThreads() {
        executor.shutdownNow();
    }

    @Nested
    class ManyLearnersForFewSeats {

        private static final int SEATS = 5;

        @RepeatedTest(REPETITIONS)
        void fillsEverySeatAndQueuesEveryoneElseOnce() throws Exception {
            EnrollmentService service = serviceWith(state(SEATS, List.of(), List.of()));
            List<LearnerId> requesters = learnerIds(0, LEARNERS);

            List<EnrollResult> results = runTogether(requesters.stream()
                    .map(id -> (Callable<EnrollResult>) () -> service.enroll(id))
                    .toList());

            OfferingState after = service.status();
            assertThat(after.enrolled()).hasSize(SEATS);
            assertThat(allLearners(after)).containsExactlyInAnyOrderElementsOf(requesters);
            for (int index = 0; index < requesters.size(); index++) {
                assertThat(results.get(index)).isEqualTo(outcomeSeenIn(after, requesters.get(index)));
            }
        }

        private static EnrollResult outcomeSeenIn(OfferingState state, LearnerId id) {
            return state.isEnrolled(id)
                    ? new Enrolled()
                    : new Waitlisted(state.waitlistPosition(id).getAsInt());
        }
    }

    @Nested
    class SameLearnerManyTimes {

        @RepeatedTest(REPETITIONS)
        void takesOneSeat() throws Exception {
            EnrollmentService service = serviceWith(state(2, List.of(), List.of()));

            List<EnrollResult> results = runTogether(Collections.nCopies(THREADS, () -> service.enroll(FIRST)));

            assertThat(results).containsExactlyInAnyOrderElementsOf(
                    onceThenRepeats(new Enrolled(), new AlreadyEnrolled()));
            assertThat(service.status()).isEqualTo(state(2, List.of(FIRST), List.of()));
        }

        @RepeatedTest(REPETITIONS)
        void takesOnePlaceInTheQueue() throws Exception {
            EnrollmentService service = serviceWith(state(1, List.of(FIRST), List.of(SECOND)));

            List<EnrollResult> results = runTogether(Collections.nCopies(THREADS, () -> service.enroll(THIRD)));

            assertThat(results).containsExactlyInAnyOrderElementsOf(
                    onceThenRepeats(new Waitlisted(2), new AlreadyWaitlisted(2)));
            assertThat(service.status()).isEqualTo(state(1, List.of(FIRST), List.of(SECOND, THIRD)));
        }

        @RepeatedTest(REPETITIONS)
        void releasesOneSeat() throws Exception {
            EnrollmentService service = serviceWith(state(1, List.of(FIRST), List.of(SECOND, THIRD)));

            List<DropResult> results = runTogether(Collections.nCopies(THREADS, () -> service.drop(FIRST)));

            assertThat(results).containsExactlyInAnyOrderElementsOf(onceThenRepeats(
                    new Dropped(Optional.of(SECOND), List.of()), new DropResult.NotEnrolled()));
            assertThat(service.status()).isEqualTo(state(1, List.of(SECOND), List.of(THIRD)));
        }

        private static <T> List<T> onceThenRepeats(T first, T repeat) {
            List<T> expected = new ArrayList<>(Collections.nCopies(THREADS - 1, repeat));
            expected.add(first);
            return expected;
        }
    }

    @Nested
    class DropsAndQueueDepartures {

        private static final int SEATS = 20;
        private static final int LEAVERS = 40;

        /**
         * Every second waiter up to twice the number of leavers leaves while all seat holders drop. Whichever way the
         * calls interleave, a leaver promoted before leaving passes the seat on, so the end state is always the same.
         */
        @RepeatedTest(REPETITIONS)
        void refillsEverySeatInQueueOrder() throws Exception {
            List<LearnerId> holders = learnerIds(0, SEATS);
            List<LearnerId> waiters = learnerIds(SEATS, LEARNERS);
            List<LearnerId> leavers = IntStream.range(0, LEAVERS).mapToObj(index -> waiters.get(2 * index)).toList();
            List<LearnerId> stayers = waiters.stream().filter(id -> !leavers.contains(id)).toList();
            EnrollmentService service = serviceWith(state(SEATS, holders, waiters));

            List<DropResult> results = runTogether(Stream.concat(holders.stream(), leavers.stream())
                    .map(id -> (Callable<DropResult>) () -> service.drop(id))
                    .toList());

            assertThat(service.status()).isEqualTo(
                    state(SEATS, stayers.subList(0, SEATS), stayers.subList(SEATS, stayers.size())));
            assertThat(results.subList(0, SEATS)).hasOnlyElementsOfType(Dropped.class);
            assertThat(results).hasOnlyElementsOfTypes(Dropped.class, LeftWaitlist.class);
            assertThat(promotedIn(results)).doesNotHaveDuplicates().containsAll(stayers.subList(0, SEATS));
        }

        private static List<LearnerId> promotedIn(List<DropResult> results) {
            return results.stream()
                    .filter(Dropped.class::isInstance)
                    .map(result -> ((Dropped) result).promoted().orElseThrow())
                    .toList();
        }
    }

    @Nested
    class OneCallAtATime {

        private final PausingStore store =
                new PausingStore(new InMemoryOfferingStore(state(1, List.of(FIRST), List.of(SECOND))));
        private final EnrollmentService service = serviceUsing(store);

        @Test
        void enrollWaitsForACallInProgress() throws Exception {
            Future<DropResult> inProgress = startPaused(() -> service.drop(FIRST));
            Future<EnrollResult> next = executor.submit(() -> service.enroll(THIRD));

            assertBlocked(next);
            store.resume.countDown();

            assertThat(resultOf(inProgress)).isEqualTo(new Dropped(Optional.of(SECOND), List.of()));
            assertThat(resultOf(next)).isEqualTo(new Waitlisted(1));
            assertThat(service.status()).isEqualTo(state(1, List.of(SECOND), List.of(THIRD)));
        }

        @Test
        void dropWaitsForACallInProgress() throws Exception {
            Future<EnrollResult> inProgress = startPaused(() -> service.enroll(THIRD));
            Future<DropResult> next = executor.submit(() -> service.drop(FIRST));

            assertBlocked(next);
            store.resume.countDown();

            assertThat(resultOf(inProgress)).isEqualTo(new Waitlisted(2));
            assertThat(resultOf(next)).isEqualTo(new Dropped(Optional.of(SECOND), List.of()));
            assertThat(service.status()).isEqualTo(state(1, List.of(SECOND), List.of(THIRD)));
        }

        @Test
        void statusWaitsForACallInProgress() throws Exception {
            Future<EnrollResult> inProgress = startPaused(() -> service.enroll(THIRD));
            Future<OfferingState> next = executor.submit(service::status);

            assertBlocked(next);
            store.resume.countDown();

            assertThat(resultOf(inProgress)).isEqualTo(new Waitlisted(2));
            assertThat(resultOf(next)).isEqualTo(state(1, List.of(FIRST), List.of(SECOND, THIRD)));
        }

        @Test
        void judgesEligibilityWhenTheCallIsAccepted() throws Exception {
            Future<DropResult> inProgress = startPaused(() -> service.drop(FIRST));
            Future<EnrollResult> next = executor.submit(() -> service.enroll(THIRD));
            assertBlocked(next);

            directory.save(new Learner(THIRD, Set.of()));
            store.resume.countDown();

            assertThat(resultOf(inProgress)).isEqualTo(new Dropped(Optional.of(SECOND), List.of()));
            assertThat(resultOf(next)).isEqualTo(new Ineligible());
            assertThat(service.status()).isEqualTo(state(1, List.of(SECOND), List.of()));
        }

        private <T> Future<T> startPaused(Callable<T> call) throws InterruptedException {
            Future<T> inProgress = executor.submit(call);
            assertThat(store.saving.await(DEADLINE_SECONDS, TimeUnit.SECONDS)).isTrue();
            return inProgress;
        }

        private static void assertBlocked(Future<?> call) {
            assertThatExceptionOfType(TimeoutException.class)
                    .isThrownBy(() -> call.get(BLOCKED_MILLIS, TimeUnit.MILLISECONDS));
        }
    }

    @Nested
    class AfterAFailure {

        private final OfferingState before = state(1, List.of(FIRST), List.of(SECOND));
        private final FailingStore store = new FailingStore(before);
        private final EnrollmentService service = serviceUsing(store);

        @Test
        void failedEnrollLetsOtherThreadsIn() throws Exception {
            assertFailsWith(store.failure, executor.submit(() -> service.enroll(THIRD)));

            assertThat(resultOf(executor.submit(service::status))).isEqualTo(before);
        }

        @Test
        void failedDropLetsOtherThreadsIn() throws Exception {
            assertFailsWith(store.failure, executor.submit(() -> service.drop(FIRST)));

            assertThat(resultOf(executor.submit(service::status))).isEqualTo(before);
        }

        @Test
        void failedStatusLetsOtherThreadsIn() throws Exception {
            store.failNextLoad = true;
            assertFailsWith(store.failure, executor.submit(service::status));

            assertThat(resultOf(executor.submit(service::status))).isEqualTo(before);
        }

        private static void assertFailsWith(RuntimeException failure, Future<?> call) {
            assertThatExceptionOfType(ExecutionException.class)
                    .isThrownBy(() -> resultOf(call))
                    .withCause(failure);
        }
    }

    /** Starts the calls together, as far as the threads allow, and returns their results in the order given. */
    private <T> List<T> runTogether(List<Callable<T>> calls) throws Exception {
        CountDownLatch ready = new CountDownLatch(Math.min(THREADS, calls.size()));
        CountDownLatch start = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>();
        for (Callable<T> call : calls) {
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                return call.call();
            }));
        }
        assertThat(ready.await(DEADLINE_SECONDS, TimeUnit.SECONDS)).isTrue();
        start.countDown();
        List<T> results = new ArrayList<>();
        for (Future<T> future : futures) {
            results.add(resultOf(future));
        }
        return results;
    }

    private static <T> T resultOf(Future<T> call) throws Exception {
        return call.get(DEADLINE_SECONDS, TimeUnit.SECONDS);
    }

    private EnrollmentService serviceWith(OfferingState initial) {
        return serviceUsing(new YieldingStore(initial));
    }

    private EnrollmentService serviceUsing(OfferingStore store) {
        return new DefaultEnrollmentService(directory, new RequiredCourseRule(REQUIRED), store);
    }

    private static OfferingState state(int capacity, List<LearnerId> enrolled, List<LearnerId> waitlist) {
        return new OfferingState(capacity, enrolled, waitlist);
    }

    private static List<LearnerId> allLearners(OfferingState state) {
        return Stream.concat(state.enrolled().stream(), state.waitlist().stream()).toList();
    }

    private static List<LearnerId> learnerIds(int from, int to) {
        return IntStream.range(from, to).mapToObj(DefaultEnrollmentServiceConcurrencyTest::learnerId).toList();
    }

    private static LearnerId learnerId(int number) {
        return new LearnerId("L1%04d".formatted(number));
    }

    /** Gives other threads a chance to run between a read and the write that follows it. */
    private static final class YieldingStore implements OfferingStore {

        private final OfferingStore delegate;

        private YieldingStore(OfferingState initial) {
            delegate = new InMemoryOfferingStore(initial);
        }

        @Override
        public OfferingState load() {
            OfferingState state = delegate.load();
            Thread.yield();
            return state;
        }

        @Override
        public void save(OfferingState state) {
            delegate.save(state);
        }
    }

    /** Holds every save, with nothing written yet, until told to resume. */
    private static final class PausingStore implements OfferingStore {

        private final CountDownLatch saving = new CountDownLatch(1);
        private final CountDownLatch resume = new CountDownLatch(1);
        private final OfferingStore delegate;

        private PausingStore(OfferingStore delegate) {
            this.delegate = delegate;
        }

        @Override
        public OfferingState load() {
            return delegate.load();
        }

        @Override
        public void save(OfferingState state) {
            saving.countDown();
            awaitResume();
            delegate.save(state);
        }

        private void awaitResume() {
            try {
                if (!resume.await(DEADLINE_SECONDS, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("never resumed");
                }
            } catch (InterruptedException e) {
                throw new IllegalStateException("interrupted while paused", e);
            }
        }
    }

    /** Fails every save and, when asked, the next load. */
    private static final class FailingStore implements OfferingStore {

        private final IllegalStateException failure = new IllegalStateException("store unavailable");
        private final OfferingState state;
        private volatile boolean failNextLoad;

        private FailingStore(OfferingState state) {
            this.state = state;
        }

        @Override
        public OfferingState load() {
            if (failNextLoad) {
                failNextLoad = false;
                throw failure;
            }
            return state;
        }

        @Override
        public void save(OfferingState ignored) {
            throw failure;
        }
    }
}
