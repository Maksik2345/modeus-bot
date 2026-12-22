package ru.urfu.modeusbot;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.chat.Chat;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import ru.urfu.modeusbot.bot.ModeusBot;
import ru.urfu.modeusbot.bot.ScheduleFormatter;
import ru.urfu.modeusbot.client.ModeusClient;
import ru.urfu.modeusbot.config.ScheduleConfig;
import ru.urfu.modeusbot.service.ScheduleService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.util.concurrent.atomic.AtomicReference;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ScheduleFlowTest {
    private static final long OWNER_ID = 123L;
    private static final String SEARCH_PATH = "/schedule-calendar-v2/api/calendar/events/search";
    private final TelegramClient telegram = mock(TelegramClient.class);
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private HttpServer server;
    private ModeusBot bot;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        String url = "http://127.0.0.1:" + server.getAddress().getPort();
        ModeusClient client = new ModeusClient(url, "unused", "test-person");
        Clock clock = new ScheduleConfig().scheduleClock();
        bot = new ModeusBot(telegram, OWNER_ID, new ScheduleService(client, clock), new ScheduleFormatter(clock));
    }

    @AfterEach
    void tearDown() {
        if (bot != null) {
            bot.close();
        }
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void requestsPersonalScheduleAndReturnsSortedLocalTimes() throws TelegramApiException {
        String reply = askForSchedule(200, """
                {"_embedded":{"events":[
                  {"name":"Физика","start":"2026-12-22T07:00Z","end":"2026-12-22T08:30Z"},
                  {"name":"Java","start":"2026-12-22T05:00Z","end":"2026-12-22T06:30Z"}
                ]}}
                """);

        JsonMapper mapper = JsonMapper.builder().build();
        JsonNode request = mapper.readTree(requestBody.get());
        assertEquals(mapper.readTree("""
                {
                  "attendeePersonId":["test-person"],
                  "timeMin":"2026-12-21T19:00:00Z",
                  "timeMax":"2026-12-22T19:00:00Z",
                  "size":500
                }
                """), request);
        assertTrue(reply.contains("10:00–11:30 — Java\n12:00–13:30 — Физика"), reply);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            200 | {"_embedded":{"events":[]}} | Занятий нет
            200 | {"error":"unavailable"} | неполные данные
            200 | {"_embedded":{"events":[null]}} | неполные данные
            200 | {"_embedded":{"events":[{"name":"Java","start":"2026-12-22T05:00Z"}]}} | неполные данные
            200 | { | Попробуй позже
            401 | {} | авторизоваться
            403 | {} | авторизоваться
            503 | {} | Попробуй позже
            """)
    void distinguishesEmptyDaysFromApiFailures(int status, String body, String expected) throws TelegramApiException {
        String reply = askForSchedule(status, body);

        assertTrue(reply.contains(expected), reply);
    }

    private String askForSchedule(int status, String body) throws TelegramApiException {
        server.createContext(SEARCH_PATH, exchange -> {
            try (exchange) {
                if (!"POST".equals(exchange.getRequestMethod())
                        || !"tz=Asia/Yekaterinburg".equals(exchange.getRequestURI().getQuery())) {
                    exchange.sendResponseHeaders(400, -1);
                    return;
                }
                requestBody.set(new String(exchange.getRequestBody().readAllBytes(), UTF_8));
                byte[] bytes = body.getBytes(UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        server.start();

        Update update = new Update();
        update.setMessage(Message.builder()
                .from(new User(OWNER_ID, "Student", false))
                .chat(new Chat(OWNER_ID, "private"))
                .text("/date 22.12.2026")
                .build());
        bot.consume(update);

        ArgumentCaptor<SendMessage> sent = ArgumentCaptor.forClass(SendMessage.class);
        verify(telegram).execute(sent.capture());
        return sent.getValue().getText();
    }
}
