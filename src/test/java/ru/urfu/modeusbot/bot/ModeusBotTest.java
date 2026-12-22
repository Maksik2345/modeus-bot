package ru.urfu.modeusbot.bot;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.chat.Chat;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import ru.urfu.modeusbot.dto.Lesson;
import ru.urfu.modeusbot.service.InvalidScheduleException;
import ru.urfu.modeusbot.service.ScheduleService;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ModeusBotTest {
    private static final long OWNER_ID = 123L;
    private final TelegramClient telegramClient = mock(TelegramClient.class);
    private final ScheduleService scheduleService = mock(ScheduleService.class);
    private final ScheduleFormatter formatter = new ScheduleFormatter(Clock.system(ZoneId.of("Asia/Yekaterinburg")));
    private final ModeusBot bot = new ModeusBot(telegramClient, OWNER_ID, scheduleService, formatter);

    @AfterEach
    void closeBot() {
        bot.close();
    }

    @Test
    void ignoresOtherUsersAndGroupChats() {
        bot.consume(update(456L, 456L, "private", "/today"));
        bot.consume(update(OWNER_ID, -789L, "group", "/today"));

        verifyNoInteractions(scheduleService, telegramClient);
    }

    @Test
    void showsHelp() throws TelegramApiException {
        bot.consume(ownerUpdate("/start"));

        verify(telegramClient).execute(argThat((SendMessage message) ->
                message.getText().contains("/today")
                        && message.getText().contains("/tomorrow")
                        && message.getText().contains("/week")
                        && message.getText().contains("/date")));
        verifyNoInteractions(scheduleService);
    }

    @Test
    void formatsTodayInYekaterinburgTime() throws TelegramApiException {
        Lesson lesson = lesson("Математика", "2026-12-21T23:00:00Z", "2026-12-22T00:30:00Z");
        when(scheduleService.getToday()).thenReturn(List.of(lesson));

        bot.consume(ownerUpdate("/today"));

        verify(scheduleService).getToday();
        verify(telegramClient).execute(argThat((SendMessage message) ->
                message.getChatId().equals(Long.toString(OWNER_ID))
                        && message.getText().contains("22.12.2026")
                        && message.getText().contains("04:00–05:30 — Математика")));
    }

    @Test
    void showsEmptyScheduleForTomorrow() throws TelegramApiException {
        when(scheduleService.getTomorrow()).thenReturn(List.of());

        bot.consume(ownerUpdate("/tomorrow"));

        verify(scheduleService).getTomorrow();
        verify(telegramClient).execute(argThat((SendMessage message) -> message.getText().contains("Занятий нет")));
    }

    @Test
    void groupsWeekByLocalDate() throws TelegramApiException {
        when(scheduleService.getCurrentWeek()).thenReturn(List.of(
                lesson("Физика", "2026-12-21T05:00:00Z", "2026-12-21T06:30:00Z"),
                lesson("История", "2026-12-22T05:00:00Z", "2026-12-22T06:30:00Z")));

        bot.consume(ownerUpdate("/week"));

        verify(scheduleService).getCurrentWeek();
        verify(telegramClient).execute(argThat((SendMessage message) ->
                message.getText().contains("21.12.2026\n10:00–11:30 — Физика")
                        && message.getText().contains("22.12.2026\n10:00–11:30 — История")));
    }

    @Test
    void splitsLongScheduleIntoTelegramMessages() throws TelegramApiException {
        String name = "А".repeat(2000);
        when(scheduleService.getCurrentWeek()).thenReturn(List.of(
                lesson(name, "2026-12-21T05:00:00Z", "2026-12-21T06:30:00Z"),
                lesson(name, "2026-12-21T07:00:00Z", "2026-12-21T08:30:00Z"),
                lesson(name, "2026-12-21T09:00:00Z", "2026-12-21T10:30:00Z")));

        bot.consume(ownerUpdate("/week"));

        ArgumentCaptor<SendMessage> captor = ArgumentCaptor.forClass(SendMessage.class);
        verify(telegramClient, times(2)).execute(captor.capture());
        assertTrue(captor.getAllValues().stream().allMatch(message -> message.getText().length() <= 4096));
        assertTrue(captor.getAllValues().getLast().getText().contains("14:00–15:30 — " + name));
    }

    @Test
    void fetchesScheduleForExplicitDate() throws TelegramApiException {
        LocalDate date = LocalDate.of(2026, 12, 25);
        when(scheduleService.getScheduleByDate(date)).thenReturn(List.of());

        bot.consume(ownerUpdate("/date 25.12.2026"));

        verify(scheduleService).getScheduleByDate(date);
        verify(telegramClient).execute(argThat((SendMessage message) -> message.getText().contains("25.12.2026")));
    }

    @Test
    void rejectsInvalidDate() throws TelegramApiException {
        bot.consume(ownerUpdate("/date 31.02.2026"));

        verifyNoInteractions(scheduleService);
        verify(telegramClient).execute(argThat((SendMessage message) -> message.getText().contains("Некорректная дата")));
    }

    @Test
    void reportsModeusFailure() throws TelegramApiException {
        when(scheduleService.getToday()).thenThrow(new RestClientException("API unavailable"));

        bot.consume(ownerUpdate("/today"));

        verify(telegramClient).execute(argThat((SendMessage message) -> message.getText().contains("Попробуй позже")));
    }

    @Test
    void respondsToTodayButton() throws TelegramApiException {
        when(scheduleService.getToday()).thenReturn(List.of());

        bot.consume(ownerUpdate("Сегодня"));

        verify(scheduleService).getToday();
        verify(telegramClient).execute(argThat((SendMessage message) ->
                message.getText().contains("Занятий нет")
                        && message.getReplyMarkup() instanceof ReplyKeyboardMarkup));
    }

    @Test
    void reportsExpiredToken() throws TelegramApiException {
        when(scheduleService.getToday()).thenThrow(HttpClientErrorException.create(
                HttpStatus.UNAUTHORIZED, "Unauthorized", HttpHeaders.EMPTY, null, null));

        bot.consume(ownerUpdate("/today"));

        verify(telegramClient).execute(argThat((SendMessage message) ->
                message.getText().contains("Проверь токен доступа")));
    }

    @Test
    void explainsWhatToSendForNonTextMessages() throws TelegramApiException {
        bot.consume(ownerUpdate(null));

        verifyNoInteractions(scheduleService);
        verify(telegramClient).execute(argThat((SendMessage message) -> message.getText().contains("/help")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/unknown", "/today ИРИТ", "/date", "/date 01.01.0000", "/date 22.12.2026 extra"})
    void rejectsUnsupportedInputWithoutCallingModeus(String command) throws TelegramApiException {
        bot.consume(ownerUpdate(command));

        verifyNoInteractions(scheduleService);
        verify(telegramClient).execute(argThat((SendMessage message) ->
                message.getText().contains("/help") || message.getText().contains("ДД.ММ.ГГГГ")));
    }

    @Test
    void reportsIncompleteSchedule() throws TelegramApiException {
        when(scheduleService.getToday()).thenThrow(new InvalidScheduleException("Missing events"));

        bot.consume(ownerUpdate("/today"));

        verify(telegramClient).execute(argThat((SendMessage message) ->
                message.getText().contains("неполные данные") && !message.getText().contains("Занятий нет")));
    }

    private Update ownerUpdate(String text) {
        return update(OWNER_ID, OWNER_ID, "private", text);
    }

    private Update update(long senderId, long chatId, String chatType, String text) {
        Message message = Message.builder()
                .from(new User(senderId, "Student", false))
                .chat(new Chat(chatId, chatType))
                .text(text)
                .build();
        Update update = new Update();
        update.setMessage(message);
        return update;
    }

    private Lesson lesson(String name, String start, String end) {
        return new Lesson(name, "type", "format", OffsetDateTime.parse(start), OffsetDateTime.parse(end));
    }
}
