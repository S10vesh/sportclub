package ru.mirea.project.model;
public record BookingStatistics(long total, long planned, long confirmed, long completed,
                                long cancelled, long totalMinutes, double averageMinutes) { }
