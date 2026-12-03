package com.bimbam.commands;

import com.bimbam.database.UserRepository;
import com.bimbam.telegram.TelegramClient;
import com.bimbam.telegram.TelegramUpdate;

public interface CommandHandler {
    String command();

    String description();

    void handle(TelegramUpdate update, TelegramClient client, UserRepository users);
}
