package ru.urfu.modeusbot.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.OffsetDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Lesson(
        String name,
        String typeId,
        String formatId,
        OffsetDateTime start,
        OffsetDateTime end
) {}
