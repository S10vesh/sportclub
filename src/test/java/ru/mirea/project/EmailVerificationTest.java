package ru.mirea.project;

import org.junit.jupiter.api.Test;
import ru.mirea.project.exception.BusinessException;
import ru.mirea.project.service.EmailVerificationService;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class EmailVerificationTest {
    private static final String EMAIL = "client@mail.ru";
    private final MutableClock clock = new MutableClock();
    private final List<String> codes = new ArrayList<>();
    private final EmailVerificationService service = new EmailVerificationService((email, code) -> {
        assertEquals(EMAIL, email); codes.add(code);
    }, clock);

    @Test void requiresCodeAndConsumesItOnlyOnce() {
        AtomicInteger saves = new AtomicInteger();
        assertThrows(BusinessException.class, () -> service.verifyAndSave(null, EMAIL, "123456", saves::incrementAndGet));
        UUID ticket = service.send(" CLIENT@MAIL.RU ");
        String code = codes.getFirst(); assertTrue(code.matches("[0-9]{6}"));
        assertThrows(BusinessException.class, () -> service.verifyAndSave(ticket, "other@mail.ru", code, saves::incrementAndGet));
        assertEquals(0, saves.get());
        assertEquals(1, service.verifyAndSave(ticket, EMAIL, code, saves::incrementAndGet));
        assertThrows(BusinessException.class, () -> service.verifyAndSave(ticket, EMAIL, code, saves::incrementAndGet));
        assertEquals(1, saves.get());
    }
    @Test void resendWaitsFullMinuteAndInvalidatesPreviousTicket() {
        UUID old = service.send(EMAIL);
        assertEquals(60, service.resendSeconds(EMAIL));
        clock.advance(59);
        assertEquals(1, service.resendSeconds(EMAIL));
        assertThrows(BusinessException.class, () -> service.send(EMAIL));
        clock.advance(1);
        UUID fresh = service.send(EMAIL);
        assertEquals(2, codes.size());
        assertThrows(BusinessException.class, () -> service.verifyAndSave(old, EMAIL, codes.getFirst(), () -> true));
        assertTrue(service.verifyAndSave(fresh, EMAIL, codes.getLast(), () -> true));
    }
    @Test void expiresAfterTenMinutes() {
        UUID ticket = service.send(EMAIL); clock.advance(600);
        assertThrows(BusinessException.class, () -> service.verifyAndSave(ticket, EMAIL, codes.getFirst(), () -> true));
    }
    @Test void blocksAfterFiveWrongAttempts() {
        UUID ticket = service.send(EMAIL);
        String wrong = codes.getFirst().equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++)
            assertThrows(BusinessException.class, () -> service.verifyAndSave(ticket, EMAIL, wrong, () -> true));
        assertThrows(BusinessException.class, () -> service.verifyAndSave(ticket, EMAIL, codes.getFirst(), () -> true));
    }
    @Test void databaseFailureAllowsRetryAndClosingInvalidatesTicket() {
        UUID ticket = service.send(EMAIL);
        assertThrows(IllegalStateException.class, () -> service.verifyAndSave(ticket, EMAIL, codes.getFirst(), () -> {
            throw new IllegalStateException("Database unavailable");
        }));
        assertTrue(service.verifyAndSave(ticket, EMAIL, codes.getFirst(), () -> true));
        clock.advance(60);
        UUID cancelled = service.send(EMAIL); service.discard(cancelled);
        assertThrows(BusinessException.class, () -> service.verifyAndSave(cancelled, EMAIL, codes.getLast(), () -> true));
        assertThrows(BusinessException.class, () -> service.send(EMAIL));
    }
    @Test void failedDeliveryAllowsRetryAndCannotConfirm() {
        AtomicInteger attempts = new AtomicInteger();
        EmailVerificationService flaky = new EmailVerificationService((email, code) -> {
            if (attempts.incrementAndGet() == 1) throw new BusinessException("SMTP unavailable");
            codes.add(code);
        }, clock);
        assertThrows(BusinessException.class, () -> flaky.send(EMAIL));
        assertEquals(0, flaky.resendSeconds(EMAIL));
        UUID ticket = flaky.send(EMAIL);
        assertTrue(flaky.verifyAndSave(ticket, EMAIL, codes.getFirst(), () -> true));
    }
    private static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");
        void advance(long seconds) { now = now.plusSeconds(seconds); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
