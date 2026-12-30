package dev.afzal.blogagent.telegram;

import java.util.Locale;
import java.util.Optional;

public record Command(Type type, String argument) {

    public enum Type { TOPIC, REVISE, FINAL, STATUS, HELP, NOTE, PREVIEW }

    public static final String HELP_TEXT = """
            Commands:
            topic: <subject> - research and draft a new article
            note: <text or link> - add your own material (used by the next topic/revise).
              Long text or links without a command are saved as notes automatically.
            revise: <feedback> - revise the current draft
            preview - resend the HTML preview of the current draft
            final - get the paste-ready HTML, Markdown and fallback images
            status - show the current job
            help - this message""";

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
            case "note" -> arg.isEmpty() ? Optional.empty() : Optional.of(new Command(Type.NOTE, arg));
            case "preview" -> Optional.of(new Command(Type.PREVIEW, ""));
            case "final" -> Optional.of(new Command(Type.FINAL, ""));
            case "status" -> Optional.of(new Command(Type.STATUS, ""));
            case "help", "start" -> Optional.of(new Command(Type.HELP, ""));
            default -> t.length() > 80 || t.contains("http") ? Optional.of(new Command(Type.NOTE, text.strip())) : Optional.empty();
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
