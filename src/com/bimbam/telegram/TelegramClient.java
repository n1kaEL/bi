package com.bimbam.telegram;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class TelegramClient {
    private final HttpClient http;
    private final URI updatesUri;
    private final URI sendUri;

    public TelegramClient(String token) {
        http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        String baseUri = "https://api.telegram.org/bot" + token;
        updatesUri = URI.create(baseUri + "/getUpdates");
        sendUri = URI.create(baseUri + "/sendMessage");
    }

    public String getUpdates(long offset) throws IOException, InterruptedException {
        String body = "{\"offset\":" + offset
                + ",\"timeout\":30,\"allowed_updates\":[\"message\"]}";
        HttpRequest request = HttpRequest.newBuilder(updatesUri)
                .timeout(Duration.ofSeconds(40))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = http.send(request,
            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200 || !telegramAccepted(response.body())) {
            throw new IOException("Telegram getUpdates вернул " + response.statusCode()
                + ": " + response.body());
        }
        return response.body();
    }

    public void sendMessage(long chatId, String text) {
        sendMessage(chatId, text, false);
    }

    public void sendMessage(long chatId, String text, boolean markdown) {
        String body = "chat_id=" + chatId
                + (markdown ? "&parse_mode=MarkdownV2" : "")
                + "&text=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(sendUri)
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        try {
            HttpResponse<String> response = http.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            boolean accepted = response.statusCode() == 200 && telegramAccepted(response.body());
            if (markdown && !accepted) {
                System.err.println("Telegram отклонил Markdown для chat " + chatId
                        + "; отправляю обычный текст: " + response.body());
                sendPlainMessage(chatId, plainText(text));
            } else if (!accepted) {
                System.err.println("Telegram API ошибка " + response.statusCode()
                        + " для chat " + chatId + ": " + response.body());
            }
        } catch (IOException | InterruptedException exception) {
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            System.err.println("Не удалось отправить сообщение: " + exception.getMessage());
        }
    }

    private void sendPlainMessage(long chatId, String text) {
        String body = "chat_id=" + chatId
                + "&text=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(sendUri)
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try {
            HttpResponse<String> response = http.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                System.err.println("Telegram API plain-text ошибка " + response.statusCode()
                        + " для chat " + chatId + ": " + response.body());
            }
        } catch (IOException | InterruptedException exception) {
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            System.err.println("Не удалось отправить plain-текст: " + exception.getMessage());
        }
    }

    private static boolean telegramAccepted(String body) {
        return body != null && body.replaceAll("\\s+", "").contains("\"ok\":true");
    }

    private static String plainText(String text) {
        StringBuilder plain = new StringBuilder(text.length());
        boolean escaped = false;
        for (char character : text.toCharArray()) {
            if (escaped) {
                plain.append(character);
                escaped = false;
            } else if (character == '\\') {
                escaped = true;
            } else if (character != '*' && character != '_' && character != '`') {
                plain.append(character);
            }
        }
        if (escaped) {
            plain.append('\\');
        }
        return plain.toString();
    }
}
