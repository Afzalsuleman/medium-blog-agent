package dev.afzal.blogagent.telegram;

/** Receives owner commands; the return value is sent back to Telegram. Later modules plug in here. */
public interface CommandHandler {

    String handle(Command command);
}
