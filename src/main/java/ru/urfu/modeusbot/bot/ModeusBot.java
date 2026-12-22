package ru.urfu.modeusbot.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.telegram.telegrambots.longpolling.util.DefaultLongPollingUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import ru.urfu.modeusbot.service.InvalidScheduleException;
import ru.urfu.modeusbot.service.ScheduleService;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

@Component
public class ModeusBot extends DefaultLongPollingUpdateConsumer {
    private static final Logger log = LoggerFactory.getLogger(ModeusBot.class);
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final int MAX_MESSAGE_LENGTH = 4096;
    private static final String HELP = """
            Я покажу твоё персональное расписание Modeus.

            /today — расписание на сегодня
            /tomorrow — расписание на завтра
            /week — расписание на текущую неделю
            /date ДД.ММ.ГГГГ — расписание на указанную дату
            /help — список команд
            """.stripTrailing();

    private final TelegramClient telegramClient;
    private final Long ownerId;
    private final ScheduleService scheduleService;
    private final ScheduleFormatter formatter;

    public ModeusBot(
            TelegramClient telegramClient,
            @Value("${telegram.owner-id}") long ownerId,
            ScheduleService scheduleService,
            ScheduleFormatter formatter
    ) {
        this.telegramClient = telegramClient;
        this.ownerId = ownerId;
        this.scheduleService = scheduleService;
        this.formatter = formatter;
    }

    @Override
    public void consume(Update update) {
        if (!update.hasMessage()) {
            return;
        }

        Message message = update.getMessage();
        if (message.getFrom() == null || !ownerId.equals(message.getFrom().getId())
                || message.getChat() == null || !message.isUserMessage()
                || !ownerId.equals(message.getChatId())) {
            return;
        }

        if (!message.hasText()) {
            sendText(ownerId, "Отправь текстовую команду или нажми кнопку. Список команд — /help.");
            return;
        }

        String response;
        try {
            response = handleCommand(message.getText());
        } catch (InvalidScheduleException e) {
            log.warn("Некорректное расписание: {}", e.getMessage());
            response = "Modeus вернул неполные данные. Не удалось проверить расписание. Попробуй позже.";
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            log.warn("Modeus вернул HTTP {}", status);
            response = status == 401 || status == 403
                    ? "Не удалось авторизоваться в Modeus. Проверь токен доступа."
                    : "Не удалось получить расписание. Попробуй позже.";
        } catch (RestClientException e) {
            log.warn("Не удалось получить расписание Modeus ({})", e.getClass().getSimpleName());
            response = "Не удалось получить расписание. Попробуй позже.";
        }

        sendText(message.getChatId(), response);
    }

    private String handleCommand(String text) {
        String[] parts = text.strip().split("\\s+", 2);
        if (parts.length > 1 && !parts[0].equals("/date")) {
            return "Проверь команду. Аргумент принимает только /date ДД.ММ.ГГГГ. Подробнее — /help.";
        }

        return switch (parts[0]) {
            case "/start", "/help", "Помощь" -> HELP;
            case "/today", "Сегодня" ->
                    formatter.format("Расписание на сегодня", scheduleService.getToday());
            case "/tomorrow", "Завтра" ->
                    formatter.format("Расписание на завтра", scheduleService.getTomorrow());
            case "/week", "Неделя" ->
                    formatter.format("Расписание на текущую неделю", scheduleService.getCurrentWeek());
            case "/date" -> scheduleForDate(parts);
            default -> "Неизвестная команда. Список команд — /help.";
        };
    }

    private String scheduleForDate(String[] parts) {
        if (parts.length != 2 || parts[1].length() != 10) {
            return "Укажи дату в формате ДД.ММ.ГГГГ, например /date 25.12.2026.";
        }

        LocalDate date;
        try {
            date = LocalDate.parse(parts[1], DATE_FORMAT);
        } catch (DateTimeParseException e) {
            return "Некорректная дата. Используй формат ДД.ММ.ГГГГ.";
        }

        if (date.getYear() < 1) {
            return "Некорректная дата. Используй формат ДД.ММ.ГГГГ.";
        }
        return formatter.format("Расписание на " + date.format(DATE_FORMAT),
                scheduleService.getScheduleByDate(date));
    }

    private ReplyKeyboardMarkup keyboard() {
        return ReplyKeyboardMarkup.builder()
                .keyboardRow(new KeyboardRow("Сегодня", "Завтра"))
                .keyboardRow(new KeyboardRow("Неделя", "Помощь"))
                .resizeKeyboard(true)
                .build();
    }

    private void sendText(long chatId, String text) {
        try {
            int start = 0;
            while (start < text.length()) {
                int end = Math.min(start + MAX_MESSAGE_LENGTH, text.length());
                if (end < text.length()) {
                    int lineBreak = text.lastIndexOf('\n', end - 1);
                    if (lineBreak > start) {
                        end = lineBreak + 1;
                    } else if (Character.isHighSurrogate(text.charAt(end - 1))) {
                        end--;
                    }
                }

                telegramClient.execute(SendMessage.builder()
                        .chatId(chatId)
                        .text(text.substring(start, end))
                        .replyMarkup(keyboard())
                        .build());
                start = end;
            }
        } catch (TelegramApiException e) {
            log.warn("Не удалось отправить сообщение в Telegram ({})", e.getClass().getSimpleName());
        }
    }
}
