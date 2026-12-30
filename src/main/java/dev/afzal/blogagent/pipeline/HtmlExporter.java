package dev.afzal.blogagent.pipeline;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.List;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

/**
 * Markdown to one self-contained HTML page styled like a Medium story, with diagrams embedded as data URIs.
 * Open it in any browser to see roughly what readers will see; copy-paste into the Medium editor to publish.
 */
public final class HtmlExporter {

    private static final Pattern IMG = Pattern.compile("<img src=\"(diagram-\\d+)\\.svg\" alt=\"([^\"]*)\" />");

    private static final String CSS = """
            body{margin:0;background:#fff;color:#242424;font-family:charter,Georgia,Cambria,'Times New Roman',serif;}
            article{max-width:680px;margin:0 auto;padding:56px 24px 96px;font-size:20px;line-height:32px;}
            h1,h2,h3{font-family:'Helvetica Neue',Helvetica,Arial,sans-serif;color:#242424;}
            h1{font-size:40px;line-height:48px;letter-spacing:-0.011em;margin:0 0 8px;}
            h2{font-size:28px;line-height:36px;margin:48px 0 8px;}
            article>p>em:only-child{display:block;font-size:22px;line-height:30px;color:#6b6b6b;margin-bottom:32px;}
            a{color:inherit;text-decoration:underline;}
            code{background:#f2f2f2;border-radius:3px;padding:2px 5px;font-size:0.82em;
                 font-family:Menlo,Monaco,'Courier New',monospace;}
            pre{background:#f7f7f7;border-radius:4px;padding:20px;overflow-x:auto;line-height:22px;}
            pre code{background:none;padding:0;font-size:15px;}
            blockquote{border-left:3px solid #242424;margin:32px 0;padding-left:20px;font-style:italic;}
            figure{margin:40px -80px;text-align:center;}
            figure img{max-width:100%;}
            figcaption{font-family:'Helvetica Neue',Arial,sans-serif;font-size:14px;line-height:20px;color:#6b6b6b;margin-top:10px;}
            table{border-collapse:collapse;font-size:16px;line-height:24px;margin:32px 0;width:100%;}
            th,td{border:1px solid #e0e0e0;padding:8px 12px;text-align:left;vertical-align:top;}
            th{background:#fafafa;font-family:'Helvetica Neue',Arial,sans-serif;}
            @media(max-width:900px){figure{margin:32px 0;}}
            """;

    private HtmlExporter() {
    }

    public static String toHtml(String markdown, Path dir) {
        var extensions = List.of(TablesExtension.create());
        Node doc = Parser.builder().extensions(extensions).build().parse(markdown);
        String body = HtmlRenderer.builder().extensions(extensions).build().render(doc);
        body = IMG.matcher(body).replaceAll(m -> {
            String alt = m.group(2);
            return Matcher.quoteReplacement("<figure><img src=\"" + dataUri(dir, m.group(1)) + "\" alt=\"" + alt
                    + "\"><figcaption>" + alt + "</figcaption></figure>");
        });
        return "<!doctype html><html><head><meta charset=\"utf-8\"><meta name=\"viewport\" "
                + "content=\"width=device-width,initial-scale=1\"><title>Article preview</title><style>" + CSS
                + "</style></head><body><article>" + body + "</article></body></html>";
    }

    private static String dataUri(Path dir, String baseName) {
        try {
            Path png = dir.resolve(baseName + ".png");
            if (Files.exists(png)) {
                return "data:image/png;base64," + Base64.getEncoder().encodeToString(Files.readAllBytes(png));
            }
            Path svg = dir.resolve(baseName + ".svg");
            return "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(Files.readAllBytes(svg));
        } catch (IOException e) {
            return "";
        }
    }
}
