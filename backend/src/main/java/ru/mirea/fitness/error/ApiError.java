package ru.mirea.fitness.error;
import java.time.Instant;
import java.util.Map;
public record ApiError(Instant timestamp, int status, String message, String path, String correlationId, Map<String,String> fields) {}
