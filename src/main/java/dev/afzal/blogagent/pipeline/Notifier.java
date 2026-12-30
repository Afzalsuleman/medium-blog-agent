package dev.afzal.blogagent.pipeline;

import java.nio.file.Path;

/** Where progress and results go (Telegram in production). */
public interface Notifier {

    void text(String message);

    void file(Path file, String caption);
}
