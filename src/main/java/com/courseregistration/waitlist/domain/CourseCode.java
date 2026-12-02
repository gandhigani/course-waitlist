package com.courseregistration.waitlist.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Identifies a course: 1 to 32 characters, each an ASCII letter, an ASCII digit, {@code -} or {@code _}.
 *
 * <p>Codes are case-sensitive and never trimmed or normalised. Immutable and thread-safe.
 *
 * @param value the code text, such as {@code CS-101}
 */
public record CourseCode(String value) {

    private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9_-]{1,32}");

    /**
     * Creates a code from well-formed text.
     *
     * @throws NullPointerException if {@code value} is null
     * @throws IllegalArgumentException if {@code value} is malformed
     */
    public CourseCode {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "Course code must be 1 to 32 letters, digits, '-' or '_': '" + value + "'");
        }
    }
}
