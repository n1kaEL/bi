package com.bimbam;

import com.bimbam.config.BotConfig;

public final class Main {
    public static void main(String[] args) throws Exception {
        new BotApplication(BotConfig.loadToken()).run();
    }
}
