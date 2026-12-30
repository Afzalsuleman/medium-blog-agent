package dev.afzal.blogagent.telegram;

import dev.afzal.blogagent.pipeline.Notifier;
import java.nio.file.Path;
import org.springframework.stereotype.Component;

@Component
public class TelegramNotifier implements Notifier {

    private final TelegramApi api;
    private final TelegramProperties props;

    public TelegramNotifier(TelegramApi api, TelegramProperties props) {
        this.api = api;
        this.props = props;
    }

    @Override
    public void text(String message) {
        api.sendMessage(props.ownerChatId(), message);
    }

    @Override
    public void file(Path file, String caption) {
        api.sendDocument(props.ownerChatId(), file, caption);
    }
}
