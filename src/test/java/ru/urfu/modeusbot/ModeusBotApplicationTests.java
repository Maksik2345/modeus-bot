package ru.urfu.modeusbot;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;

@SpringBootTest(properties = {
        "modeus.token=test-token",
        "modeus.person-id=test-person",
        "telegram.token=123:test-token",
        "telegram.owner-id=123"
})
class ModeusBotApplicationTests {
    @MockitoBean
    private TelegramBotsLongPollingApplication telegramApplication;

    @Test
    void contextLoads() {
    }

}
