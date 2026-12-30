package dev.afzal.blogagent.pipeline;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

/** Markdown to paste-ready HTML. Open it in a browser, select all, copy, paste into the Medium editor. */
public final class HtmlExporter {

    private static final Pattern IMAGE = Pattern.compile("!\\[([^\\]]*)\\]\\((diagram-\\d+)\\.svg\\)");

    private HtmlExporter() {
    }

    public static String toHtml(String markdown) {
        Matcher m = IMAGE.matcher(markdown);
        String withPlaceholders = m.replaceAll(r ->
                "\n\n**[UPLOAD IMAGE: " + r.group(2) + ".png - " + Matcher.quoteReplacement(r.group(1)) + "]**\n\n");
        Parser parser = Parser.builder().build();
        Node doc = parser.parse(withPlaceholders);
        String body = HtmlRenderer.builder().build().render(doc);
        return "<!doctype html><html><head><meta charset=\"utf-8\"><title>Article</title></head><body>" + body
                + "</body></html>";
    }
}
