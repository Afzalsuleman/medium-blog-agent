package dev.afzal.blogagent.pipeline;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Renders SVG to a 2x PNG with a locally installed Chromium browser (headless). Falls back to the SVG itself. */
@Component
public class DiagramRenderer {

    private static final Logger log = LoggerFactory.getLogger(DiagramRenderer.class);
    private static final List<String> BROWSERS = List.of(
            "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
            "/Applications/Brave Browser.app/Contents/MacOS/Brave Browser",
            "/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge",
            "/Applications/Chromium.app/Contents/MacOS/Chromium");
    private static final Pattern WIDTH = Pattern.compile("<svg[^>]*\\swidth=\"(\\d+)");
    private static final Pattern HEIGHT = Pattern.compile("<svg[^>]*\\sheight=\"(\\d+)");

    /** Writes name (e.g. diagram-1.svg) into dir and returns the PNG path, or the SVG path if rendering failed. */
    public Path render(Path dir, String name, String svg) throws IOException {
        Path svgFile = dir.resolve(name);
        Files.writeString(svgFile, svg);
        Path png = dir.resolve(name.replaceAll("\\.svg$", "") + ".png");
        Files.deleteIfExists(png);
        String browser = BROWSERS.stream().filter(b -> Files.isExecutable(Path.of(b))).findFirst().orElse(null);
        if (browser == null) {
            log.warn("No Chromium-based browser found; diagrams stay SVG");
            return svgFile;
        }
        try {
            Process p = new ProcessBuilder(browser, "--headless=new", "--disable-gpu", "--hide-scrollbars",
                    "--force-device-scale-factor=2", "--window-size=" + dimension(WIDTH, svg, 1200) + ","
                    + dimension(HEIGHT, svg, 630), "--screenshot=" + png, svgFile.toUri().toString())
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (!p.waitFor(90, TimeUnit.SECONDS)) {
                p.destroyForcibly();
            }
        } catch (IOException e) {
            log.warn("Diagram render failed: {}", e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return Files.exists(png) ? png : svgFile;
    }

    private static int dimension(Pattern pattern, String svg, int fallback) {
        Matcher m = pattern.matcher(svg);
        return m.find() ? Integer.parseInt(m.group(1)) : fallback;
    }
}
