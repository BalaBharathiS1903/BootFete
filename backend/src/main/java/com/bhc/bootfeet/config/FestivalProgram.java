package com.bhc.bootfeet.config;

import com.bhc.bootfeet.entity.EventType;
import com.bhc.bootfeet.entity.RoundType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public record FestivalProgram(LocalDate date, LocalTime lunchStart, LocalTime lunchEnd, List<Seed> events) {
    public record Slot(RoundType type, LocalTime start, LocalTime end, String venueName) {}
    public record Seed(String title, String nickname, String desc, String color, EventType type,
                       int minTeam, int maxTeam, List<Slot> rounds) {}

    public static final FestivalProgram DAY;
    static {
        try (var input = new ClassPathResource("festival.json").getInputStream()) {
            DAY = new ObjectMapper().findAndRegisterModules().readValue(input, FestivalProgram.class);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot read festival program", ex);
        }
    }

    public String lunchBreak() {
        var format = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
        return lunchStart.format(format) + " – " + lunchEnd.format(format);
    }
}
