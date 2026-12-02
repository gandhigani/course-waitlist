package com.courseregistration.waitlist.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * What a separate Java process did with its input.
 *
 * @param exitCode the exit code
 * @param out the lines of standard output
 * @param err the lines of standard error
 */
record ProgramRun(int exitCode, List<String> out, List<String> err) {

    private static final int TIMEOUT_SECONDS = 8;
    private static final Path JAVA = Path.of(System.getProperty("java.home"), "bin", "java");

    /**
     * Starts Java, feeds it the input and waits for it to end.
     *
     * @param directory an existing directory for the input and output files
     * @param javaArguments the arguments of the {@code java} command
     * @param input the lines of standard input
     */
    static ProgramRun of(Path directory, List<String> javaArguments, List<String> input)
            throws IOException, InterruptedException {
        // Files rather than pipes: a process can never block on a full buffer.
        Path in = Files.write(directory.resolve("in.txt"), input);
        Path out = directory.resolve("out.txt");
        Path err = directory.resolve("err.txt");
        List<String> command = new ArrayList<>(List.of(JAVA.toString()));
        command.addAll(javaArguments);
        ProcessBuilder builder = new ProcessBuilder(command)
                .redirectInput(in.toFile())
                .redirectOutput(out.toFile())
                .redirectError(err.toFile());
        // The JVM reports these on standard error, which the tests assert in full.
        builder.environment().keySet().removeAll(List.of("JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS"));
        int exitCode = await(builder.start());
        return new ProgramRun(exitCode, Files.readAllLines(out), Files.readAllLines(err));
    }

    private static int await(Process process) throws InterruptedException {
        try {
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new AssertionError("Program did not end within " + TIMEOUT_SECONDS + " seconds");
            }
            return process.exitValue();
        } finally {
            process.destroyForcibly();
        }
    }
}
