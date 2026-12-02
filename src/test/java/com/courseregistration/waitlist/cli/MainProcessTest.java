package com.courseregistration.waitlist.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Checks the exit codes of {@code Main.main}, which would stop the test JVM if called in it. */
class MainProcessTest {

    @TempDir
    private Path directory;

    @Test
    void exitsWithZeroAfterExitCommand() throws Exception {
        ProgramRun run = start(List.of("1", "CS-101"), List.of("status", "exit", "status"));

        assertThat(run).isEqualTo(new ProgramRun(0, List.of("Capacity: 1, enrolled: [], waitlist: []"), List.of()));
    }

    @Test
    void exitsWithZeroAtEndOfInput() throws Exception {
        ProgramRun run = start(List.of("1", "CS-101"), List.of());

        assertThat(run).isEqualTo(new ProgramRun(0, List.of(), List.of()));
    }

    @Test
    void exitsWithTwoForBadArguments() throws Exception {
        ProgramRun run = start(List.of("0", "CS-101"), List.of("status"));

        assertThat(run).isEqualTo(new ProgramRun(2, List.of(), List.of(
                "ERROR: Capacity must be at least 1: 0",
                "Usage: java -jar <jar> <capacity> <required-course>")));
    }

    private ProgramRun start(List<String> arguments, List<String> input) throws Exception {
        List<String> javaArguments = List.of("-cp", classes(), Main.class.getName());
        return ProgramRun.of(directory, concat(javaArguments, arguments), input);
    }

    private static String classes() throws URISyntaxException {
        return Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
    }

    private static List<String> concat(List<String> first, List<String> second) {
        return Stream.concat(first.stream(), second.stream()).toList();
    }
}
