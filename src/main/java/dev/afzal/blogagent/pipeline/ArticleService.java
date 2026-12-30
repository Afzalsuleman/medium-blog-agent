package dev.afzal.blogagent.pipeline;

import dev.afzal.blogagent.claude.LlmClient;
import dev.afzal.blogagent.telegram.Command;
import dev.afzal.blogagent.telegram.CommandHandler;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Orchestrates research -> style -> draft -> fact-check -> review loop -> paste-ready export. One job at a time. */
@Service
public class ArticleService implements CommandHandler {

    private static final Logger log = LoggerFactory.getLogger(ArticleService.class);

    enum State { IDLE, WORKING, REVIEW, FAILED }

    private final LlmClient llm;
    private final Notifier notifier;
    private final DiagramRenderer renderer;
    private final Path jobsDir;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "article-pipeline");
        t.setDaemon(true);
        return t;
    });

    private final List<String> pendingNotes = new ArrayList<>();
    private State state = State.IDLE;
    private String topic;
    private Path dir;
    private String step = "";

    public ArticleService(LlmClient llm, Notifier notifier, DiagramRenderer renderer,
                          @Value("${app.data-dir:data}") String dataDir) {
        this.llm = llm;
        this.notifier = notifier;
        this.renderer = renderer;
        this.jobsDir = Path.of(dataDir).toAbsolutePath().resolve("jobs");
    }

    /** After a restart, resume the most recent job that already has a draft. */
    @PostConstruct
    void restoreLastJob() {
        if (!Files.isDirectory(jobsDir)) {
            return;
        }
        try (Stream<Path> s = Files.list(jobsDir)) {
            s.filter(d -> Files.exists(d.resolve("article.md"))).max(Comparator.comparing(Path::getFileName))
                    .ifPresent(d -> {
                        dir = d;
                        topic = read(d.resolve("topic.txt"));
                        state = State.REVIEW;
                    });
        } catch (IOException e) {
            log.warn("Could not restore last job: {}", e.getMessage());
        }
    }

    @Override
    public synchronized String handle(Command c) {
        return switch (c.type()) {
            case HELP -> Command.HELP_TEXT;
            case NOTE -> {
                pendingNotes.add(c.argument());
                yield "Saved note #" + pendingNotes.size() + ". It will be used by the next topic/revise.";
            }
            case STATUS -> status();
            case TOPIC -> {
                if (state == State.WORKING) {
                    yield "Busy with \"" + topic + "\" (" + step + "). Please wait for it to finish.";
                }
                startJob(c.argument());
                yield "Starting \"" + topic + "\". Research, style analysis, drafting and fact-checking take a "
                        + "while (typically 10-20 min). I will message you when the draft is ready.";
            }
            case REVISE -> {
                if (state == State.WORKING) {
                    yield "Busy with \"" + topic + "\" (" + step + ").";
                }
                if (dir == null || !Files.exists(dir.resolve("article.md"))) {
                    yield "No draft to revise yet. Send: topic: <subject>";
                }
                state = State.WORKING;
                step = "revising";
                executor.submit(() -> guarded(() -> revise(c.argument())));
                yield "Revising the draft...";
            }
            case PREVIEW -> {
                if (dir == null || !Files.exists(dir.resolve("article.md"))) {
                    yield "No draft yet. Send: topic: <subject>";
                }
                executor.submit(() -> guarded(this::sendPreview));
                yield "Rendering the preview...";
            }
            case FINAL -> {
                if (dir == null || !Files.exists(dir.resolve("article.md"))) {
                    yield "No draft yet. Send: topic: <subject>";
                }
                if (state == State.WORKING) {
                    yield "Still working (" + step + ").";
                }
                executor.submit(() -> guarded(this::export));
                yield "Preparing the final files...";
            }
        };
    }

    private String status() {
        return switch (state) {
            case IDLE -> "Idle. Send: topic: <subject>";
            case WORKING -> "Working on \"" + topic + "\": " + step;
            case REVIEW -> "Draft for \"" + topic + "\" is ready. Send revise: <feedback> or final.";
            case FAILED -> "Last job \"" + topic + "\" failed. Send the topic again.";
        };
    }

    private void startJob(String newTopic) {
        topic = newTopic;
        dir = jobsDir.resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + "-" + slug(newTopic));
        state = State.WORKING;
        step = "starting";
        executor.submit(() -> guarded(this::generate));
    }

    private void guarded(ThrowingRunnable r) {
        try {
            r.run();
            synchronized (this) {
                state = State.REVIEW;
            }
        } catch (Exception e) {
            log.error("Pipeline failed at step '{}'", step, e);
            synchronized (this) {
                state = dir != null && Files.exists(dir.resolve("article.md")) ? State.REVIEW : State.FAILED;
            }
            notifier.text("Failed during \"" + step + "\": " + e.getMessage());
        }
    }

    private void generate() throws IOException {
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("topic.txt"), topic);
        String notes = takeNotes();

        setStep("researching sources");
        notifier.text("1/4 Researching authoritative sources...");
        String research = llm.ask(Prompts.render("research", Map.of("topic", topic, "notes", notes)), true);
        Files.writeString(dir.resolve("research.md"), research);

        setStep("studying Medium writing style");
        notifier.text("2/4 Studying how top Medium articles on this topic are written...");
        String style = llm.ask(Prompts.render("style", Map.of("topic", topic)), true);
        Files.writeString(dir.resolve("style.md"), style);

        setStep("drafting");
        notifier.text("3/4 Writing the draft...");
        String draft = llm.ask(Prompts.render("draft",
                Map.of("topic", topic, "research", research, "style", style, "notes", notes)), false);
        Files.writeString(dir.resolve("draft-raw.md"), draft);

        setStep("fact-checking");
        notifier.text("4/4 Fact-checking the draft and the code...");
        String checked = llm.ask(Prompts.render("factcheck",
                Map.of("topic", topic, "research", research, "draft", draft)), true);
        publish(ArticleParser.parse(checked));
    }

    private void revise(String feedback) throws IOException {
        String notes = takeNotes();
        setStep("revising");
        notifier.text("Revising based on your feedback...");
        String current = read(dir.resolve("article.md")) + diagramBlocks();
        String out = llm.ask(Prompts.render("revise", Map.of("topic", topic, "draft", current,
                "research", read(dir.resolve("research.md")), "feedback", feedback, "notes", notes)), true);
        publish(ArticleParser.parse(out));
    }

    private void publish(Article a) throws IOException {
        if (a.markdown().isBlank()) {
            throw new IllegalStateException("model returned an empty article");
        }
        Files.writeString(dir.resolve("article.md"), a.markdown());
        Files.writeString(dir.resolve("changes.md"), a.changes());
        List<Path> images = new ArrayList<>();
        for (var d : a.diagrams().entrySet()) {
            images.add(renderer.render(dir, d.getKey(), d.getValue()));
        }
        String title = a.markdown().lines().filter(l -> l.startsWith("# ")).findFirst().orElse("# (untitled)").substring(2);
        int words = a.markdown().split("\\s+").length;
        notifier.text("Draft ready: " + title + "\n~" + words + " words, " + images.size() + " diagram(s).\n"
                + "Open the HTML preview in a browser to see it as readers will (diagrams included). "
                + "Then send:\nrevise: <feedback>  or  final");
        sendPreview();
        notifier.file(dir.resolve("article.md"), "Markdown source");
        if (!a.changes().isBlank()) {
            notifier.text("Fact-check notes:\n" + a.changes());
        }
    }

    private Path writePreview() throws IOException {
        Path html = dir.resolve("article.html");
        Files.writeString(html, HtmlExporter.toHtml(read(dir.resolve("article.md")), dir));
        return html;
    }

    private void sendPreview() throws IOException {
        notifier.file(writePreview(), "HTML preview (open in a browser)");
    }

    private void export() throws IOException {
        notifier.text("""
                Final files below. To publish on Medium:
                1. Open article.html in your browser, select all (Cmd+A), copy (Cmd+C).
                2. Medium > Write a story > paste into the editor. Diagrams usually paste as images;
                   if one does not, upload the matching PNG below at that spot.
                3. Check code blocks, add tags, and publish.""");
        notifier.file(writePreview(), "Paste-ready HTML (diagrams embedded)");
        notifier.file(dir.resolve("article.md"), "Markdown");
        try (Stream<Path> s = Files.list(dir)) {
            for (Path img : s.filter(p -> p.getFileName().toString().matches("diagram-\\d+\\.png")).sorted().toList()) {
                notifier.file(img, "Image (fallback upload)");
            }
        }
    }

    private String diagramBlocks() throws IOException {
        StringBuilder sb = new StringBuilder();
        try (Stream<Path> s = Files.list(dir)) {
            for (Path p : s.filter(f -> f.getFileName().toString().matches("diagram-\\d+\\.svg")).sorted().toList()) {
                sb.append("\n\n=== DIAGRAM ").append(p.getFileName()).append(" ===\n")
                        .append(Files.readString(p)).append("\n=== END DIAGRAM ===");
            }
        }
        return sb.toString();
    }

    private synchronized String takeNotes() throws IOException {
        Path file = dir.resolve("notes.md");
        Files.createDirectories(dir);
        if (!pendingNotes.isEmpty()) {
            String add = String.join("\n\n", pendingNotes) + "\n\n";
            Files.writeString(file, (Files.exists(file) ? Files.readString(file) : "") + add);
            pendingNotes.clear();
        }
        return Files.exists(file) ? Files.readString(file) : "";
    }

    private synchronized void setStep(String s) {
        step = s;
    }

    private static String read(Path p) {
        try {
            return Files.exists(p) ? Files.readString(p) : "";
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static String slug(String s) {
        String slug = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        return slug.length() > 40 ? slug.substring(0, 40) : slug;
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
