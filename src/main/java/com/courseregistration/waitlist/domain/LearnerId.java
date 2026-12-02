package com.courseregistration.waitlist.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Identifies a learner by an assigned ID number: an uppercase {@code L} followed by exactly five ASCII digits.
 *
 * <p>IDs are case-sensitive and never trimmed or normalised, so {@code l10001} is malformed. Immutable and thread-safe.
 *
 * @param value the ID text, such as {@code L10001}
 */
public record LearnerId(String value) {

    private static final Pattern FORMAT = Pattern.compile("L[0-9]{5}");

    /**
     * Creates an ID from well-formed text.
     *
     * @throws NullPointerException if {@code value} is null
     * @throws IllegalArgumentException if {@code value} is malformed
     */
    public LearnerId {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "Learner ID must be 'L' followed by exactly five digits: '" + value + "'");
        }
    }
}
