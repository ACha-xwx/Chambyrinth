package com.chambyrinth;

import java.time.LocalDate;

/** Stable daily challenge identity based on the computer's local calendar date. */
final class DailyChallenge {
    private static final long SALT = 0x4348414D4252594CL;

    private DailyChallenge() {}

    static LocalDate today() {
        return LocalDate.now();
    }

    static long seed(LocalDate date) {
        long value = date.toEpochDay() ^ SALT;
        value ^= value >>> 30;
        value *= 0xbf58476d1ce4e5b9L;
        value ^= value >>> 27;
        value *= 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }

    static String label(LocalDate date) {
        return "每日挑战 · " + date;
    }
}
