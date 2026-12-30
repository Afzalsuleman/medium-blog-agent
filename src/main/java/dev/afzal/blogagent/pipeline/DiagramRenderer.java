package dev.afzal.blogagent.pipeline;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Renders SVG to PNG with macOS Quick Look (qlmanage). Falls back to the SVG alone if unavailable. */
@Component
public class DiagramRenderer {

    private static final Logger log = LoggerFactory.getLogger(DiagramRenderer.class);

    /** Writes name (e.g. diagram-1.svg) into dir and returns the PNG path, or the SVG path if rendering failed. */
    public Path render(Path dir, String name, String svg) throws IOException {
        Path svgFile = dir.resolve(name);
        Files.writeString(svgFile, svg);
        try {
            Process p = new ProcessBuilder("qlmanage", "-t", "-s", "1600", "-o", dir.toString(), svgFile.toString())
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (p.waitFor(60, TimeUnit.SECONDS)) {
                Path generated = dir.resolve(name + ".png");
                if (Files.exists(generated)) {
                    Path png = dir.resolve(name.replaceAll("\\.svg$", "") + ".png");
                    Files.move(generated, png, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    return png;
                }
            } else {
                p.destroyForcibly();
            }
        } catch (IOException e) {
            log.warn("qlmanage not available: {}", e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return svgFile;
    }
}
