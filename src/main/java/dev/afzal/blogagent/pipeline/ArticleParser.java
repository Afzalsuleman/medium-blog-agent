package dev.afzal.blogagent.pipeline;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ArticleParser {

    private static final Pattern DIAGRAM = Pattern.compile(
            "=== DIAGRAM (\\S+?) ===\\s*(.*?)\\s*=== END DIAGRAM ===", Pattern.DOTALL);
    private static final Pattern CHANGES = Pattern.compile(
            "=== CHANGES ===\\s*(.*?)\\s*=== END CHANGES ===", Pattern.DOTALL);
    private static final Pattern SVG = Pattern.compile("<svg.*</svg>", Pattern.DOTALL);

    private ArticleParser() {
    }

    public static Article parse(String output) {
        Map<String, String> diagrams = new LinkedHashMap<>();
        Matcher d = DIAGRAM.matcher(output);
        while (d.find()) {
            Matcher svg = SVG.matcher(d.group(2));
            if (svg.find()) {
                diagrams.put(d.group(1), svg.group());
            }
        }
        String changes = "";
        Matcher c = CHANGES.matcher(output);
        if (c.find()) {
            changes = c.group(1);
        }
        String markdown = CHANGES.matcher(DIAGRAM.matcher(output).replaceAll("")).replaceAll("").strip();
        markdown = markdown.replaceAll("^```(?:markdown|md)?\\s*\\n", "").replaceAll("\\n```$", "").strip();
        return new Article(markdown, diagrams, changes);
    }
}
