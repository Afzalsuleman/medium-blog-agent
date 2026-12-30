package dev.afzal.blogagent.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import dev.afzal.blogagent.telegram.Command.Type;
import org.junit.jupiter.api.Test;

class CommandTest {

    @Test
    void parsesTopicInAllForms() {
        assertThat(Command.parse("topic: consistent hashing")).contains(new Command(Type.TOPIC, "consistent hashing"));
        assertThat(Command.parse("/topic consistent hashing")).contains(new Command(Type.TOPIC, "consistent hashing"));
        assertThat(Command.parse("Topic:Raft")).contains(new Command(Type.TOPIC, "Raft"));
    }

    @Test
    void parsesSimpleCommandsAndRejectsOthers() {
        assertThat(Command.parse("final")).contains(new Command(Type.FINAL, ""));
        assertThat(Command.parse("/start")).contains(new Command(Type.HELP, ""));
        assertThat(Command.parse("topic:")).isEmpty();
        assertThat(Command.parse("hello there")).isEmpty();
    }

    @Test
    void splitsLongMessagesWithinTelegramLimit() {
        String text = ("x".repeat(100) + "\n").repeat(100);
        var parts = TelegramApi.split(text);
        assertThat(parts).hasSizeGreaterThan(1).allMatch(p -> p.length() <= TelegramApi.MAX_MESSAGE_LENGTH);
        assertThat(String.join("\n", parts)).isEqualTo(text);
    }
}
