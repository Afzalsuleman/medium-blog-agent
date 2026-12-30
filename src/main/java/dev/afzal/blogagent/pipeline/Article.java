package dev.afzal.blogagent.pipeline;

import java.util.Map;

/** Parsed model output: article Markdown, SVG diagrams by file name, and the fact-checker's change notes. */
public record Article(String markdown, Map<String, String> diagrams, String changes) {
}
