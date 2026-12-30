package dev.afzal.blogagent.pipeline;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;

public final class Prompts {

    private Prompts() {
    }

    public static String render(String name, Map<String, String> vars) {
        String text;
        try (var in = new ClassPathResource("prompts/" + name + ".txt").getInputStream()) {
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (text.contains("{{house}}")) {
            text = text.replace("{{house}}", render("house-style", Map.of()));
        }
        for (var e : vars.entrySet()) {
            text = text.replace("{{" + e.getKey() + "}}", e.getValue().isBlank() ? "(none)" : e.getValue());
        }
        return text;
    }
}
