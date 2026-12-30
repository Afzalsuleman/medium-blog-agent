package dev.afzal.blogagent.telegram;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "telegram")
public record TelegramProperties(String botToken, long ownerChatId, int pollTimeoutSeconds) {

    public boolean configured() {
        return botToken != null && !botToken.isBlank() && ownerChatId != 0;
    }
}
