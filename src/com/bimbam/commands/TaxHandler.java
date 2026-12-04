package com.bimbam.commands;

import com.bimbam.database.MembershipTier;
import com.bimbam.database.TaxPolicy;
import com.bimbam.database.UserProfile;
import com.bimbam.database.UserRepository;
import com.bimbam.telegram.TelegramClient;
import com.bimbam.telegram.TelegramText;
import com.bimbam.telegram.TelegramUpdate;

public final class TaxHandler implements CommandHandler {
    @Override
    public String command() {
        return "налоги";
    }

    @Override
    public String description() {
        return "налоговый вклад и звание";
    }

    @Override
    public void handle(TelegramUpdate update, TelegramClient client, UserRepository users) {
        try {
            long totalPaid = users.getTotalTaxPaid(update.userId());
            UserProfile profile = users.getProfile(update.userId());
            MembershipTier tier = profile == null ? MembershipTier.USER : profile.membershipTier();
            client.sendMessage(update.chatId(), "*Ваш налоговый профиль*\n"
                    + "Всего внесено: " + TelegramText.code(String.valueOf(totalPaid)) + "\n"
                    + "Звание: " + TelegramText.bold(titleFor(totalPaid)) + "\n"
                + "Статус: " + TelegramText.bold(tier.displayName()) + "\n"
                + "Ставка: " + TelegramText.code(tier.taxRatePercent() + "% в день") + "\n"
                + "Льгота: баланс меньше "
                    + TaxPolicy.EXEMPT_BELOW_BALANCE, true);
        } catch (Exception exception) {
            client.sendMessage(update.chatId(), "Не удалось получить налоговый профиль.");
        }
    }

    private static String titleFor(long totalPaid) {
        if (totalPaid >= 1000) {
            return "Легенда казны";
        }
        if (totalPaid >= 100) {
            return "Опора казны";
        }
        if (totalPaid > 0) {
            return "Помощник казны";
        }
        return "Кандидат в меценаты";
    }
}