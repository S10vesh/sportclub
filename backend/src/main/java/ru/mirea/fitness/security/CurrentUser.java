package ru.mirea.fitness.security;
import org.springframework.security.core.context.SecurityContextHolder;
import ru.mirea.fitness.domain.UserAccount;
import ru.mirea.fitness.error.ApiException;
public final class CurrentUser {
    private CurrentUser() {}
    public static UserAccount get() {
        var a=SecurityContextHolder.getContext().getAuthentication();
        if(a==null || !(a.getPrincipal() instanceof UserAccount u)) throw ApiException.unauthorized();
        return u;
    }
}
