package com.courseregistration.waitlist.cli;

import com.courseregistration.waitlist.domain.CourseCode;
import com.courseregistration.waitlist.domain.Learner;
import com.courseregistration.waitlist.domain.LearnerId;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Translates lines of input to commands. Stateless and thread-safe. */
final class CommandParser {

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    /**
     * Parses one line. Words are separated by whitespace; command names are case-sensitive.
     *
     * @param line the line, without its terminator
     * @return the command; {@link Command.Invalid} if the line is not well-formed
     * @throws NullPointerException if {@code line} is null
     */
    Command parse(String line) {
        Objects.requireNonNull(line, "line");
        if (line.isBlank()) {
            return new Command.Blank();
        }
        List<String> words = List.of(WHITESPACE.split(line.strip()));
        try {
            return parseWords(words.getFirst(), words.subList(1, words.size()));
        } catch (IllegalArgumentException malformedValue) {
            // The domain types own the format rules, so their message is the reason to report.
            return new Command.Invalid(malformedValue.getMessage());
        }
    }

    private static Command parseWords(String name, List<String> arguments) {
        return switch (name) {
            case "learner" -> saveLearner(arguments);
            case "enroll" -> withId(arguments, "enroll <id>", Command.Enroll::new);
            case "drop" -> withId(arguments, "drop <id>", Command.Drop::new);
            case "status" -> withoutArguments(arguments, "status", new Command.Status());
            case "help" -> withoutArguments(arguments, "help", new Command.Help());
            case "exit" -> withoutArguments(arguments, "exit", new Command.Exit());
            default -> new Command.Invalid("Unknown command: '" + name + "'");
        };
    }

    private static Command saveLearner(List<String> arguments) {
        if (arguments.isEmpty()) {
            return wrongArgumentCount("learner <id> [course...]");
        }
        LearnerId id = new LearnerId(arguments.getFirst());
        Set<CourseCode> courses = arguments.stream().skip(1).map(CourseCode::new).collect(Collectors.toSet());
        return new Command.SaveLearner(new Learner(id, courses));
    }

    private static Command withId(List<String> arguments, String usage, Function<LearnerId, Command> command) {
        if (arguments.size() != 1) {
            return wrongArgumentCount(usage);
        }
        return command.apply(new LearnerId(arguments.getFirst()));
    }

    private static Command withoutArguments(List<String> arguments, String usage, Command command) {
        return arguments.isEmpty() ? command : wrongArgumentCount(usage);
    }

    private static Command wrongArgumentCount(String usage) {
        return new Command.Invalid("Usage: " + usage);
    }
}
