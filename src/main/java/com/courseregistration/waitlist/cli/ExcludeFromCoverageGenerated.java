package com.courseregistration.waitlist.cli;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method that JaCoCo leaves out of coverage, which it does for any annotation whose name contains "Generated".
 *
 * <p>Use only as {@code CLAUDE.md} section 7 allows, with a comment above the method giving the reason.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
@interface ExcludeFromCoverageGenerated {
}
