package ru.mirea.fitness.security;
import java.nio.charset.StandardCharsets;
import ru.mirea.fitness.error.ApiException;
public final class Passwords {
    private Passwords() {}
    public static void validate(String p) {
        if(p==null || p.length()<12 || p.getBytes(StandardCharsets.UTF_8).length>72 ||
           !p.matches("(?s).*[a-z].*") || !p.matches("(?s).*[A-Z].*") || !p.matches("(?s).*\\d.*") ||
           !p.matches("(?s).*[^a-zA-Z0-9].*"))
            throw ApiException.bad("Пароль: от 12 символов, до 72 байт UTF-8, строчная и прописная латинские буквы, цифра и спецсимвол");
    }
}
