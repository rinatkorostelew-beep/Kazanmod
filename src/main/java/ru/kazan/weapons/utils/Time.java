package ru.kazan.weapons.utils;

/** Монотонное время в миллисекундах (не зависит от смены системных часов). */
public final class Time {
    private Time() {}

    public static long nowMs() {
        return System.nanoTime() / 1_000_000L;
    }
}
