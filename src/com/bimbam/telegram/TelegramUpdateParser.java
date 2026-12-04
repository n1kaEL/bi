package com.bimbam.telegram;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TelegramUpdateParser {
    private static final Pattern UPDATE_ID_PATTERN = Pattern.compile(
            "\"update_id\"\\s*:\\s*(\\d+)", Pattern.DOTALL);
    private static final Pattern TEXT_PATTERN = Pattern.compile(
            "\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"", Pattern.DOTALL);
    private static final Pattern CHAT_ID_PATTERN = Pattern.compile(
            "\"chat\"\\s*:\\s*\\{[^{}]*\"id\"\\s*:\\s*(-?\\d+)", Pattern.DOTALL);
        private static final Pattern USER_ID_PATTERN = Pattern.compile(
            "\"from\"\\s*:\\s*\\{[^{}]*\"id\"\\s*:\\s*(\\d+)", Pattern.DOTALL);
    private static final Pattern USERNAME_PATTERN = Pattern.compile(
            "\"username\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"", Pattern.DOTALL);
    private static final Pattern FIRST_NAME_PATTERN = Pattern.compile(
            "\"first_name\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"", Pattern.DOTALL);

    public List<TelegramUpdate> parse(String responseBody) {
        List<TelegramUpdate> updates = new ArrayList<>();
        Matcher updateMatcher = UPDATE_ID_PATTERN.matcher(responseBody);
        List<Integer> updateStarts = new ArrayList<>();
        List<Long> updateIds = new ArrayList<>();

        while (updateMatcher.find()) {
            updateStarts.add(updateMatcher.start());
            updateIds.add(Long.parseLong(updateMatcher.group(1)));
        }

        for (int position = 0; position < updateStarts.size(); position++) {
            int updateStart = updateStarts.get(position);
            int updateEnd = position + 1 < updateStarts.size()
                    ? updateStarts.get(position + 1)
                    : responseBody.length();
            String updateSegment = responseBody.substring(updateStart, updateEnd);
            long updateId = updateIds.get(position);
            Matcher textMatcher = TEXT_PATTERN.matcher(updateSegment);
            if (!textMatcher.find()) {
                continue;
            }
            String text = unescapeJson(textMatcher.group(1));

            Matcher chatMatcher = CHAT_ID_PATTERN.matcher(updateSegment);
            Matcher userIdMatcher = USER_ID_PATTERN.matcher(updateSegment);
            Matcher usernameMatcher = USERNAME_PATTERN.matcher(updateSegment);
            Matcher firstNameMatcher = FIRST_NAME_PATTERN.matcher(updateSegment);

            long chatId = chatMatcher.find() ? Long.parseLong(chatMatcher.group(1)) : 0;
            long userId = userIdMatcher.find() ? Long.parseLong(userIdMatcher.group(1)) : 0;
            if (chatId == 0 || userId == 0) {
                continue;
            }
            String username = usernameMatcher.find()
                    ? unescapeJson(usernameMatcher.group(1))
                    : "";
            String firstName = firstNameMatcher.find()
                    ? unescapeJson(firstNameMatcher.group(1))
                    : "";

            updates.add(new TelegramUpdate(updateId, chatId, userId, username, firstName, text));
        }

        return updates;
    }

    private static String unescapeJson(String value) {
        StringBuilder result = new StringBuilder(value.length());

        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character != '\\' || index + 1 >= value.length()) {
                result.append(character);
                continue;
            }

            char escape = value.charAt(++index);
            switch (escape) {
                case '"', '\\', '/' -> result.append(escape);
                case 'b' -> result.append('\b');
                case 'f' -> result.append('\f');
                case 'n' -> result.append('\n');
                case 'r' -> result.append('\r');
                case 't' -> result.append('\t');
                case 'u' -> {
                    if (index + 4 >= value.length()) {
                        result.append("\\u");
                        break;
                    }
                    try {
                        result.append((char) Integer.parseInt(
                                value.substring(index + 1, index + 5), 16));
                        index += 4;
                    } catch (NumberFormatException exception) {
                        result.append("\\u");
                    }
                }
                default -> result.append('\\').append(escape);
            }
        }

        return result.toString();
    }
}
