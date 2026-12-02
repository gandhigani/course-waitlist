package com.courseregistration.waitlist.cli;

import com.courseregistration.waitlist.domain.Learner;
import com.courseregistration.waitlist.domain.LearnerId;

/**
 * What one line of input asks for.
 *
 * <p>Implementations are immutable and thread-safe.
 */
sealed interface Command {

    /**
     * Create or replace a learner's record.
     *
     * @param learner the record
     */
    record SaveLearner(Learner learner) implements Command {
    }

    /**
     * Request a seat.
     *
     * @param id the learner asking
     */
    record Enroll(LearnerId id) implements Command {
    }

    /**
     * Give up a seat or a place in the queue.
     *
     * @param id the learner dropping
     */
    record Drop(LearnerId id) implements Command {
    }

    /** Show the offering state. */
    record Status() implements Command {
    }

    /** Show the available commands. */
    record Help() implements Command {
    }

    /** End the session. */
    record Exit() implements Command {
    }

    /** A blank line: nothing to do. */
    record Blank() implements Command {
    }

    /**
     * A line that is not a well-formed command.
     *
     * @param reason what is wrong with it
     */
    record Invalid(String reason) implements Command {
    }
}
