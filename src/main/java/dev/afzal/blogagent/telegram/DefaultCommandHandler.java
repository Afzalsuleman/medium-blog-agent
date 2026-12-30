package dev.afzal.blogagent.telegram;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnMissingBean(value = CommandHandler.class, ignored = DefaultCommandHandler.class)
public class DefaultCommandHandler implements CommandHandler {

    static final String HELP = """
            Commands:
            topic: <subject> - start a new article
            revise: <feedback> - revise the current draft
            final - get the copy-paste-ready final version
            status - show the current job
            help - this message""";

    @Override
    public String handle(Command command) {
        return switch (command.type()) {
            case HELP -> HELP;
            case TOPIC -> "Got topic: " + command.argument() + "\n(Writing pipeline is not implemented yet.)";
            case REVISE -> "Got feedback: " + command.argument() + "\n(Writing pipeline is not implemented yet.)";
            case FINAL, STATUS -> "No active job yet.";
        };
    }
}
