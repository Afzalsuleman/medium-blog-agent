package dev.afzal.blogagent.telegram;

import java.util.Locale;
import java.util.Optional;

public record Command(Type type, String argument) {

    public enum Type { TOPIC, REVISE, FINAL, STATUS, HELP }

    /** Accepts "topic: x", "/topic x", "revise: x", "final", "status", "help". Anything else is empty. */
    public static Optional<Command> parse(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String t = text.strip();
        if (t.startsWith("/")) {
            t = t.substring(1);
        }
        int split = indexOfSeparator(t);
        String word = (split < 0 ? t : t.substring(0, split)).toLowerCase(Locale.ROOT);
        String arg = split < 0 ? "" : t.substring(split + 1).strip();
        return switch (word) {
            case "topic" -> arg.isEmpty() ? Optional.empty() : Optional.of(new Command(Type.TOPIC, arg));
            case "revise" -> arg.isEmpty() ? Optional.empty() : Optional.of(new Command(Type.REVISE, arg));
            case "final" -> Optional.of(new Command(Type.FINAL, ""));
            case "status" -> Optional.of(new Command(Type.STATUS, ""));
            case "help", "start" -> Optional.of(new Command(Type.HELP, ""));
            default -> Optional.empty();
        };
    }

    private static int indexOfSeparator(String t) {
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c == ':' || Character.isWhitespace(c)) {
                return i;
            }
        }
        return -1;
    }
}
