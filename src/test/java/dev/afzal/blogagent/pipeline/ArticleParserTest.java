package dev.afzal.blogagent.pipeline;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ArticleParserTest {

    private static final String OUT = """
            # Title

            ![Ring](diagram-1.svg)

            Body.

            === DIAGRAM diagram-1.svg ===
            ```xml
            <svg xmlns="http://www.w3.org/2000/svg"><rect/></svg>
            ```
            === END DIAGRAM ===

            === CHANGES ===
            - fixed X
            === END CHANGES ===
            """;

    @Test
    void separatesArticleDiagramsAndChanges() {
        Article a = ArticleParser.parse(OUT);
        assertThat(a.markdown()).startsWith("# Title").endsWith("Body.").doesNotContain("===");
        assertThat(a.diagrams()).containsOnlyKeys("diagram-1.svg");
        assertThat(a.diagrams().get("diagram-1.svg")).startsWith("<svg").endsWith("</svg>");
        assertThat(a.changes()).isEqualTo("- fixed X");
    }

    @Test
    void htmlEmbedsDiagramsAsDataUris(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        java.nio.file.Files.writeString(dir.resolve("diagram-1.svg"), "<svg xmlns=\"http://www.w3.org/2000/svg\"/>");
        String html = HtmlExporter.toHtml("# T\n\n![Ring](diagram-1.svg)\n\n```java\nint x;\n```", dir);
        assertThat(html).contains("<figure><img src=\"data:image/svg+xml;base64,").contains("<figcaption>Ring</figcaption>")
                .contains("<pre><code class=\"language-java\">").doesNotContain("diagram-1.svg");
    }

    @Test
    void htmlRendersTables(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) {
        String html = HtmlExporter.toHtml("| A | B |\n|---|---|\n| 1 | 2 |", dir);
        assertThat(html).contains("<table>").contains("<th>A</th>");
    }

    @Test
    void promptsHaveHouseRulesAndNoUnfilledPlaceholders() {
        var vars = java.util.Map.of("topic", "t", "research", "r", "style", "s", "notes", "n", "draft", "d", "feedback", "f");
        for (String name : new String[] {"draft", "revise", "factcheck"}) {
            assertThat(Prompts.render(name, vars)).contains("BOTH Java and Python").doesNotContain("{{");
        }
    }
}
