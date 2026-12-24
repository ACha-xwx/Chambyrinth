package com.chambyrinth;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class DailyChallengeTest {
    @Test void sameLocalDateAlwaysUsesTheSameSeed() {
        var date = LocalDate.of(2026, 12, 24);
        assertEquals(DailyChallenge.seed(date), DailyChallenge.seed(date));
        assertNotEquals(DailyChallenge.seed(date), DailyChallenge.seed(date.plusDays(1)));
        assertTrue(DailyChallenge.label(date).contains(date.toString()));
    }
}
