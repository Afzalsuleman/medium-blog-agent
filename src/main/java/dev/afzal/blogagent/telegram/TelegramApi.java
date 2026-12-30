package dev.afzal.blogagent.telegram;

import dev.afzal.blogagent.telegram.TelegramModels.Update;
import dev.afzal.blogagent.telegram.TelegramModels.UpdatesResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class TelegramApi {

    static final int MAX_MESSAGE_LENGTH = 4096;

    private final RestClient client;
    private final int pollTimeoutSeconds;

    public TelegramApi(TelegramProperties props) {
        var factory = new JdkClientHttpRequestFactory();
        // Must exceed the long-poll timeout, otherwise every idle poll fails.
        factory.setReadTimeout(Duration.ofSeconds(props.pollTimeoutSeconds() + 15L));
        this.pollTimeoutSeconds = props.pollTimeoutSeconds();
        this.client = RestClient.builder()
                .baseUrl("https://api.telegram.org/bot" + props.botToken())
                .requestFactory(factory)
                .build();
    }

    public List<Update> getUpdates(long offset) {
        UpdatesResponse res = client.get()
                .uri("/getUpdates?offset={o}&timeout={t}&allowed_updates=[\"message\"]", offset, pollTimeoutSeconds)
                .retrieve()
                .body(UpdatesResponse.class);
        return res == null || res.result() == null ? List.of() : res.result();
    }

    public void sendMessage(long chatId, String text) {
        for (String part : split(text)) {
            client.post().uri("/sendMessage")
                    .body(Map.of("chat_id", chatId, "text", part))
                    .retrieve().toBodilessEntity();
        }
    }

    public void sendDocument(long chatId, java.nio.file.Path file, String caption) {
        var body = new org.springframework.util.LinkedMultiValueMap<String, Object>();
        body.add("chat_id", String.valueOf(chatId));
        if (caption != null && !caption.isBlank()) {
            body.add("caption", caption.length() > 1000 ? caption.substring(0, 1000) : caption);
        }
        body.add("document", new org.springframework.core.io.FileSystemResource(file));
        client.post().uri("/sendDocument")
                .contentType(org.springframework.http.MediaType.MULTIPART_FORM_DATA)
                .body(body).retrieve().toBodilessEntity();
    }

    /** Splits on line boundaries so each part fits Telegram's message size limit. */
    static List<String> split(String text) {
        List<String> parts = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String line : text.split("\n", -1)) {
            while (line.length() > MAX_MESSAGE_LENGTH) {
                if (cur.length() > 0) {
                    parts.add(cur.toString());
                    cur.setLength(0);
                }
                parts.add(line.substring(0, MAX_MESSAGE_LENGTH));
                line = line.substring(MAX_MESSAGE_LENGTH);
            }
            if (cur.length() + line.length() + 1 > MAX_MESSAGE_LENGTH) {
                parts.add(cur.toString());
                cur.setLength(0);
            }
            if (cur.length() > 0) {
                cur.append('\n');
            }
            cur.append(line);
        }
        if (cur.length() > 0 || parts.isEmpty()) {
            parts.add(cur.toString());
        }
        return parts;
    }
}
