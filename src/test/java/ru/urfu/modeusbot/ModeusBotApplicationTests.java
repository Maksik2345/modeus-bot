package ru.urfu.modeusbot;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "modeus.token=test-token",
        "modeus.person-id=test-person"
})
class ModeusBotApplicationTests {
    @Test
    void contextLoads() {
    }

}
