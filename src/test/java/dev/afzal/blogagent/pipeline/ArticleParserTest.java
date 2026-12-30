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
    void htmlReplacesDiagramImagesWithUploadPlaceholders() {
        String html = HtmlExporter.toHtml("# T\n\n![Ring](diagram-1.svg)\n\n```java\nint x;\n```");
        assertThat(html).contains("UPLOAD IMAGE: diagram-1.png - Ring").contains("<pre><code class=\"language-java\">");
    }
}
