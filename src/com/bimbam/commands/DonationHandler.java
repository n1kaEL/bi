package com.bimbam.commands;

import com.bimbam.database.MembershipTier;
import com.bimbam.database.TaxPolicy;
import com.bimbam.database.UserRepository;
import com.bimbam.telegram.TelegramClient;
import com.bimbam.telegram.TelegramUpdate;

public final class DonationHandler implements CommandHandler {
    @Override
    public String command() {
        return "донат";
    }

    @Override
    public String description() {
        return "статусы поддержки проекта";
    }

    @Override
    public void handle(TelegramUpdate update, TelegramClient client, UserRepository users) {
        client.sendMessage(update.chatId(), "Статусы поддержки проекта:\n"
                + MembershipTier.USER.displayName() + " — налог "
                + MembershipTier.USER.taxRatePercent() + "%\n"
                + MembershipTier.VIP.displayName() + " — налог "
                + MembershipTier.VIP.taxRatePercent() + "%\n"
                + MembershipTier.PREMIUM.displayName() + " — налог "
                + MembershipTier.PREMIUM.taxRatePercent() + "%\n"
                + "При балансе меньше " + TaxPolicy.EXEMPT_BELOW_BALANCE + " налог не берётся.\n"
                + "После доната напишите администратору для ручной проверки и назначения статуса.\n"
                + "Новая ставка действует со следующего налогового сбора; автоматическая оплата пока не подключена.");
    }
}