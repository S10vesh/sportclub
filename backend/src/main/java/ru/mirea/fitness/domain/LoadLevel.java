package ru.mirea.fitness.domain;
/** Training load derived exclusively from duration; shared by UI, filtering and analytics. */
public enum LoadLevel {
    NORMAL, INTENSE, HIGH;
    public static LoadLevel of(int minutes) { return minutes <= 60 ? NORMAL : minutes <= 90 ? INTENSE : HIGH; }
}
