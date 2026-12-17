package ru.mirea.fitness.filter;
import jakarta.validation.constraints.*;
import ru.mirea.fitness.domain.*;
import java.util.UUID;
public record BookingQuery(@Size(max=120) String q, UUID memberId, BookingStatus status, Boolean personal,
        LoadLevel loadLevel, @Size(max=40) String tag, Boolean archived,
        @Min(30) @Max(240) Integer duration, Comparison durationOp,
        @Min(30) @Max(240) Integer minDuration, @Min(30) @Max(240) Integer maxDuration) {
    public enum Comparison { EQ, NE, LT, LTE, GT, GTE }
}
