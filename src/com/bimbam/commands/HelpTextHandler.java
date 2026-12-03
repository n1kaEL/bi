package com.bimbam.commands;

import com.bimbam.database.UserRepository;
import com.bimbam.telegram.TelegramClient;
import com.bimbam.telegram.TelegramUpdate;

public final class HelpTextHandler implements CommandHandler {
    private final CommandRegistry registry;

    public HelpTextHandler(CommandRegistry registry) {
        this.registry = registry;
    }

    @Override
    public String command() {
        return "помощь";
    }

    @Override
    public String description() {
        return "список команд";
    }

    @Override
    public void handle(TelegramUpdate update, TelegramClient client, UserRepository users) {
        client.sendMessage(update.chatId(), registry.helpText(), true);
    }
}
