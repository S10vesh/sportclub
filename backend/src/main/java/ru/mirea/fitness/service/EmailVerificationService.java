package ru.mirea.fitness.service;

import ru.mirea.fitness.error.ApiException;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/** Временные коды живут только в памяти запущенного приложения. */
@org.springframework.stereotype.Service
public class EmailVerificationService {
    private final EmailSender sender;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final Map<UUID, Challenge> challenges = new HashMap<>();
    private final Map<String, Instant> nextSend = new ConcurrentHashMap<>();
    private final Set<String> sending = new HashSet<>();

    @org.springframework.beans.factory.annotation.Autowired
    public EmailVerificationService(EmailSender sender) { this(sender, Clock.systemUTC()); }
    public EmailVerificationService(EmailSender sender, Clock clock) {
        this.sender = sender; this.clock = clock;
    }
    public static String normalizeEmail(String email) {
        String normalized = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (normalized.length() > 120 || !normalized.matches(
                "[a-z0-9_%+-]+(?:\\.[a-z0-9_%+-]+)*@[a-z]+(?:-[a-z]+)*(?:\\.[a-z]+(?:-[a-z]+)*)*\\.[a-z]{2,}"))
            throw ApiException.bad("Укажите email, например name@mail.ru. После @ допустимы латинские буквы, точки и дефисы, без цифр; окончание — минимум две буквы.");
        return normalized;
    }
    public long resendSeconds(String email) {
        Instant next = nextSend.get(email.strip().toLowerCase(Locale.ROOT));
        if (next == null) return 0;
        return Math.max(0, (Duration.between(clock.instant(), next).toMillis() + 999) / 1000);
    }
    public UUID send(String email) {
        String address = normalizeEmail(email);
        synchronized (this) {
            if (sending.contains(address) || resendSeconds(address) > 0)
                throw ApiException.bad("Повторно отправить код можно через минуту после предыдущей отправки.");
            Instant cutoff = clock.instant().minusSeconds(600);
            nextSend.entrySet().removeIf(e -> e.getValue().isBefore(cutoff));
            challenges.values().removeIf(c -> !clock.instant().isBefore(c.expires));
            if (nextSend.size() >= 10000 || challenges.size() >= 10000) throw ApiException.bad("Слишком много запросов. Повторите позже.");
            sending.add(address);
            nextSend.put(address, clock.instant().plusSeconds(60));
        }
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        try {
            sender.sendCode(address, code);
            synchronized (this) {
                Instant now = clock.instant();
                challenges.values().removeIf(c -> c.email.equals(address) || !now.isBefore(c.expires));
                UUID ticket = UUID.randomUUID();
                challenges.put(ticket, new Challenge(address, hash(ticket + ":" + code), now.plusSeconds(600)));
                nextSend.put(address, now.plusSeconds(60));
                return ticket;
            }
        } catch (RuntimeException e) {
            nextSend.remove(address);
            throw e;
        } finally {
            synchronized (this) { sending.remove(address); }
        }
    }
    /** Проверка и сохранение выполняются вместе; неудачная запись в БД не расходует код. */
    public synchronized <T> T verifyAndSave(UUID ticket, String email, String code, Supplier<T> save) {
        String address = normalizeEmail(email);
        Challenge challenge = challenges.get(ticket);
        if (challenge == null || !challenge.email.equals(address))
            throw ApiException.bad("Сначала отправьте код на указанный email.");
        if (!clock.instant().isBefore(challenge.expires)) {
            challenges.remove(ticket);
            throw ApiException.bad("Срок действия кода истёк. Отправьте новый код.");
        }
        if (challenge.attempts >= 5)
            throw ApiException.bad("Исчерпаны 5 попыток. Отправьте новый код.");
        if (code == null || !code.matches("[0-9]{6}")
                || !MessageDigest.isEqual(challenge.hash, hash(ticket + ":" + code))) {
            challenge.attempts++;
            throw ApiException.bad(challenge.attempts >= 5
                    ? "Код неправильный. Исчерпаны 5 попыток. Отправьте новый код."
                    : "Код неправильный. Введите 6 цифр из письма.");
        }
        T result = save.get();
        challenges.remove(ticket);
        return result;
    }
    public synchronized void discard(UUID ticket) { challenges.remove(ticket); }
    private byte[] hash(String code) {
        try { return MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8)); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static class Challenge {
        final String email;
        final byte[] hash;
        final Instant expires;
        int attempts;
        Challenge(String email, byte[] hash, Instant expires) {
            this.email = email; this.hash = hash; this.expires = expires;
        }
    }
}
