package dev.afzal.blogagent.telegram;

import dev.afzal.blogagent.telegram.TelegramModels.Update;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/** Long-polls Telegram on a background thread and forwards owner-only commands to the handler. */
@Component
public class TelegramPoller implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(TelegramPoller.class);

    private final TelegramProperties props;
    private final TelegramApi api;
    private final CommandHandler handler;
    private volatile boolean running;
    private Thread thread;
    private long offset;

    public TelegramPoller(TelegramProperties props, TelegramApi api, CommandHandler handler) {
        this.props = props;
        this.api = api;
        this.handler = handler;
    }

    @Override
    public void start() {
        if (!props.configured()) {
            log.warn("Telegram not configured (TELEGRAM_BOT_TOKEN / TELEGRAM_OWNER_CHAT_ID); poller disabled");
            return;
        }
        running = true;
        thread = new Thread(this::loop, "telegram-poller");
        thread.setDaemon(true);
        thread.start();
        log.info("Telegram poller started");
    }

    @Override
    public void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private void loop() {
        while (running) {
            try {
                List<Update> updates = api.getUpdates(offset);
                for (Update u : updates) {
                    offset = Math.max(offset, u.updateId() + 1);
                    process(u);
                }
            } catch (Exception e) {
                if (!running) {
                    return;
                }
                log.warn("Telegram poll failed: {}", e.getClass().getSimpleName());
                sleep(5000);
            }
        }
    }

    void process(Update u) {
        var msg = u.message();
        if (msg == null || msg.chat() == null) {
            return;
        }
        if (msg.chat().id() != props.ownerChatId()) {
            log.warn("Ignored message from unauthorized chat {}", msg.chat().id());
            return;
        }
        Optional<Command> cmd = Command.parse(msg.text());
        String reply = cmd.map(handler::handle).orElse("Unknown command.\n" + DefaultCommandHandler.HELP);
        api.sendMessage(msg.chat().id(), reply);
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
