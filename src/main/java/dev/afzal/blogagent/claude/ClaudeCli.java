package dev.afzal.blogagent.claude;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Runs the locally installed, logged-in `claude` CLI in headless mode (uses the owner's subscription). */
@Component
public class ClaudeCli implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(ClaudeCli.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final String command;
    private final Path workDir;
    private final long timeoutMinutes;

    public ClaudeCli(@Value("${claude.command:claude}") String command,
                     @Value("${claude.work-dir:data/scratch}") String workDir,
                     @Value("${claude.timeout-minutes:25}") long timeoutMinutes) {
        this.command = command;
        this.workDir = Path.of(workDir).toAbsolutePath();
        this.timeoutMinutes = timeoutMinutes;
    }

    @Override
    public String ask(String prompt, boolean web) {
        List<String> cmd = new ArrayList<>(List.of(command, "-p", "--output-format", "json",
                "--no-session-persistence", "--strict-mcp-config", "--setting-sources", ""));
        cmd.add("--tools");
        cmd.add(web ? "WebSearch,WebFetch" : "");
        if (web) {
            cmd.add("--allowedTools");
            cmd.add("WebSearch,WebFetch");
        }
        try {
            Files.createDirectories(workDir);
            Process p = new ProcessBuilder(cmd).directory(workDir.toFile())
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            // Prompt goes through stdin (no argument-length limit). Write on a thread to avoid pipe deadlocks.
            Thread writer = new Thread(() -> {
                try (var out = p.getOutputStream()) {
                    out.write(prompt.getBytes(StandardCharsets.UTF_8));
                } catch (IOException ignored) {
                    // process died early; handled below
                }
            });
            writer.start();
            byte[] stdout = p.getInputStream().readAllBytes();
            if (!p.waitFor(timeoutMinutes, TimeUnit.MINUTES)) {
                p.destroyForcibly();
                throw new IllegalStateException("claude timed out after " + timeoutMinutes + " min");
            }
            JsonNode node = JSON.readTree(stdout);
            if (node.path("is_error").asBoolean(false)) {
                throw new IllegalStateException("claude error: " + node.path("result").asString(""));
            }
            log.info("claude call done (web={}, turns={})", web, node.path("num_turns").asInt());
            return node.path("result").asString("");
        } catch (IOException e) {
            throw new IllegalStateException("could not run '" + command + "' (installed and logged in?): " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted", e);
        }
    }
}
