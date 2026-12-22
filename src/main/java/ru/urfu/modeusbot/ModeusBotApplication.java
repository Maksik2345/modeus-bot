package ru.urfu.modeusbot;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import ru.urfu.modeusbot.client.ModeusClient;

import java.time.Instant;

@SpringBootApplication
public class ModeusBotApplication {

	public static void main(String[] args) {
		SpringApplication.run(ModeusBotApplication.class, args);
	}
}
