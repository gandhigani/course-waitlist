package com.courseregistration.waitlist.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SeatReleaseTest {

    private static final LearnerId A = new LearnerId("L10001");
    private static final LearnerId B = new LearnerId("L10002");
    private static final OfferingState NEXT = new OfferingState(1, List.of(A), List.of());

    @Test
    void ignoresLaterChangesToSourceList() {
        List<LearnerId> removed = new ArrayList<>(List.of(B));
        SeatRelease release = new SeatRelease(NEXT, Optional.of(A), removed);

        removed.clear();

        assertThat(release).isEqualTo(new SeatRelease(NEXT, Optional.of(A), List.of(B)));
    }

    @Test
    void exposesUnmodifiableRemoved() {
        SeatRelease release = new SeatRelease(NEXT, Optional.of(A), new ArrayList<>(List.of(B)));

        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> release.removed().clear());
        assertThat(release.removed()).containsExactly(B);
    }

    @Test
    void rejectsNullArguments() {
        assertThatNullPointerException()
                .isThrownBy(() -> new SeatRelease(null, Optional.empty(), List.of()))
                .withMessage("next");
        assertThatNullPointerException()
                .isThrownBy(() -> new SeatRelease(NEXT, null, List.of()))
                .withMessage("promoted");
        assertThatNullPointerException()
                .isThrownBy(() -> new SeatRelease(NEXT, Optional.empty(), null))
                .withMessage("removed");
    }

    @Test
    void rejectsNullRemovedLearner() {
        assertThatNullPointerException()
                .isThrownBy(() -> new SeatRelease(NEXT, Optional.empty(), Arrays.asList(B, null)));
    }
}
