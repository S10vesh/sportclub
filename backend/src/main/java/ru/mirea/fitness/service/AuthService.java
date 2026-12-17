package ru.mirea.fitness.service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.fitness.domain.*;
import ru.mirea.fitness.dto.Api;
import ru.mirea.fitness.error.ApiException;
import ru.mirea.fitness.repository.*;
import ru.mirea.fitness.security.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
@Service
public class AuthService {
    private final UserRepository users; private final RefreshRepository sessions; private final PasswordEncoder passwords;
    private final JwtTokens jwt; private final AuditService audit; private final LoginLimiter limiter;
    private final long refreshSeconds; private final String dummy;
    public AuthService(UserRepository users,RefreshRepository sessions,PasswordEncoder passwords,JwtTokens jwt,
            AuditService audit,LoginLimiter limiter,@Value("${app.jwt.refresh-days}") long days) {
        this.users=users;this.sessions=sessions;this.passwords=passwords;this.jwt=jwt;this.audit=audit;this.limiter=limiter;
        if(days<1 || days>90) throw new IllegalArgumentException("Refresh lifetime must be 1..90 days");
        refreshSeconds=days*86400;dummy=passwords.encode(UUID.randomUUID().toString());
    }
    @Transactional(noRollbackFor=ApiException.class)
    public Api.Tokens login(Api.Login request,String ip) {
        limiter.check(ip);
        String email=request.email().trim().toLowerCase(Locale.ROOT);
        UserAccount u=users.lockByEmail(email).orElse(null);
        boolean match=passwords.matches(request.password(),u==null?dummy:u.passwordHash);
        if(u==null || !u.active || !match || (u.lockedUntil!=null && u.lockedUntil.isAfter(Instant.now()))) {
            if(u!=null && u.active && (u.lockedUntil==null || !u.lockedUntil.isAfter(Instant.now()))) {
                if(u.lockedUntil!=null) { u.failedAttempts=0;u.lockedUntil=null; }
                u.failedAttempts++;
                if(u.failedAttempts>=5) u.lockedUntil=Instant.now().plusSeconds(900);
            }
            audit.recordAs(email,"LOGIN_FAILED","USER",u==null?null:u.id,"Неудачная попытка входа");
            throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED,"Неверные данные, учетная запись отключена или временно заблокирована");
        }
        u.failedAttempts=0;u.lockedUntil=null;
        audit.recordAs(u.email,"LOGIN","USER",u.id,"Успешный вход");
        return issue(u);
    }
    private Api.Tokens issue(UserAccount u) {
        byte[] bytes=new byte[48];new SecureRandom().nextBytes(bytes);
        String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshSession s=new RefreshSession();s.user=u;s.authVersion=u.authVersion;s.tokenHash=hash(token);s.expiresAt=Instant.now().plusSeconds(refreshSeconds);sessions.save(s);
        users.flush();
        return new Api.Tokens(jwt.issue(u),token,jwt.accessSeconds,Api.user(u));
    }
    @Transactional public Api.Tokens refresh(String token) {
        if(token==null || token.length()>200) throw ApiException.unauthorized();
        RefreshSession s=sessions.lockByHash(hash(token)).orElseThrow(ApiException::unauthorized);
        if(s.revoked || s.expiresAt.isBefore(Instant.now()) || !s.user.active || s.authVersion!=s.user.authVersion) throw ApiException.unauthorized();
        s.revoked=true;
        return issue(s.user);
    }
    @Transactional public void logout(String token) {
        if(token!=null && token.length()<=200) sessions.lockByHash(hash(token)).ifPresent(s->{
            s.revoked=true;audit.recordAs(s.user.email,"LOGOUT","USER",s.user.id,"Выход и отзыв refresh-сессии");
        });
    }
    @Transactional public void changePassword(Api.PasswordChange request) {
        UserAccount u=users.lockById(CurrentUser.get().id).orElseThrow(ApiException::unauthorized);
        if(!passwords.matches(request.currentPassword(),u.passwordHash)) throw ApiException.bad("Текущий пароль неверен");
        Passwords.validate(request.newPassword());
        if(passwords.matches(request.newPassword(),u.passwordHash)) throw ApiException.bad("Новый пароль должен отличаться от текущего");
        u.passwordHash=passwords.encode(request.newPassword());u.mustChangePassword=false;u.authVersion++;
        sessions.revokeAll(u.id);audit.record("PASSWORD_CHANGE","USER",u.id,"Пароль изменен, все сессии отозваны");
    }
    public long refreshSeconds() { return refreshSeconds; }
    private static String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch(NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
